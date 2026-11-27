package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.ZivoRepository
import com.example.services.UpdateService
import com.example.services.ZivoNotificationHelper
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ZivoUiState(
    val isBootstrapping: Boolean = true,
    val isAuthenticated: Boolean = false,
    val userEmail: String = "",
    val currentSessionId: String? = null,
    val savedEmail: String = "",
    val rememberMe: Boolean = true,
    val pendingOtpEmail: String? = null,
    val needsPinSetup: Boolean = false,
    val showPinCelebration: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val profile: UserProfile = UserProfile(),
    val avatarUrl: String? = null,
    val walletSnapshot: WalletSnapshot = WalletSnapshot(),
    val balanceVisible: Boolean = true,
    val appSettings: AppSettings = AppSettings(),
    val updateState: AppUpdateState = AppUpdateState.None,
    val updateDismissed: Boolean = false,
    val plans: List<VipPlan> = emptyList(),
    val deposits: List<DepositRecord> = emptyList(),
    val withdrawals: List<WithdrawalRecord> = emptyList(),
    val commissions: List<ReferralCommission> = emptyList(),
    val payoutWallets: List<PayoutWallet> = emptyList(),
    val pinLockStatus: PinLockStatus = PinLockStatus(),
    val referralSummary: ReferralSummary = ReferralSummary(),
    val devices: List<DeviceLogin> = emptyList(),
    val mfaFactors: List<MfaFactor> = emptyList(),
    val mfaEnrollResult: MfaEnrollResult? = null,
    val activeDepositOrder: BeginDepositResult? = null,
    val activeDepositStatus: String? = null,
    val isAdmin: Boolean = false,
    val adminOverview: AdminOverview = AdminOverview(),
    val adminEarnings: List<AdminEarningPoint> = emptyList(),
    val adminPendingWithdrawals: List<WithdrawalRecord> = emptyList(),
    val notifications: List<ZivoNotificationItem> = emptyList(),
    val unreadNotifications: Int = 0
)

class ZivoViewModel(
    private val appContext: Context,
    private val repo: ZivoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZivoUiState())
    val uiState: StateFlow<ZivoUiState> = _uiState.asStateFlow()

    private var depositPollJob: Job? = null
    private var backgroundSyncJob: Job? = null

    private val knownDepositStatuses = mutableMapOf<String, String>()
    private val knownWithdrawalStatuses = mutableMapOf<String, String>()
    private val knownCommissionIds = mutableSetOf<String>()
    private var baselineInitialized = false

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val savedEmail = repo.prefs.getSavedEmail()
            val remember = repo.prefs.getRememberMe()
            _uiState.update { it.copy(savedEmail = savedEmail, rememberMe = remember) }

            checkAppUpdates()

            val session = repo.restoreSession()
            if (session != null) {
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        userEmail = session.email,
                        currentSessionId = session.sessionId
                    )
                }
                refreshDashboardData(checkPinGate = true)
                startBackgroundStatusPolling()
            }
            _uiState.update { it.copy(isBootstrapping = false) }
        }
    }

    fun checkAppUpdates() {
        viewModelScope.launch {
            try {
                val settings = repo.fetchAppSettings()
                val installed = UpdateService.getInstalledAppVersion(appContext)
                val update = UpdateService.checkForUpdate(settings, installed)
                _uiState.update { it.copy(appSettings = settings, updateState = update) }
            } catch (_: Exception) {
                // Keep defaults when offline
            }
        }
    }

    fun dismissOptionalUpdate() {
        _uiState.update { it.copy(updateDismissed = true) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun toggleBalanceVisibility() {
        _uiState.update { it.copy(balanceVisible = !it.balanceVisible) }
    }

    // region Auth Actions

    fun login(email: String, password: String, rememberMe: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val session = repo.login(email, password, rememberMe)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAuthenticated = true,
                        userEmail = session.email,
                        currentSessionId = session.sessionId,
                        rememberMe = rememberMe
                    )
                }
                refreshDashboardData(checkPinGate = true)
                startBackgroundStatusPolling()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Login failed") }
            }
        }
    }

    fun signUp(
        fullName: String,
        phoneInput: String,
        email: String,
        password: String,
        referralCode: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val phone10 = DateFormatter.normalizePhoneLocal10(phoneInput)
                val session = repo.signUp(fullName.trim(), phone10, email.trim(), password, referralCode)
                if (session != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            userEmail = session.email,
                            currentSessionId = session.sessionId
                        )
                    }
                    refreshDashboardData(checkPinGate = true)
                    startBackgroundStatusPolling()
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingOtpEmail = email.trim(),
                            successMessage = "6-digit verification OTP sent to ${email.trim()}"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Signup failed") }
            }
        }
    }

    fun verifyOtp(otp: String) {
        val email = _uiState.value.pendingOtpEmail ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val session = repo.verifyOtp(email, otp)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pendingOtpEmail = null,
                        isAuthenticated = true,
                        userEmail = session.email,
                        currentSessionId = session.sessionId
                    )
                }
                refreshDashboardData(checkPinGate = true)
                startBackgroundStatusPolling()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Invalid OTP") }
            }
        }
    }

    fun resendOtp() {
        val email = _uiState.value.pendingOtpEmail ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.resendOtp(email)
                _uiState.update { it.copy(isLoading = false, successMessage = "OTP resent to $email") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not resend OTP") }
            }
        }
    }

    fun clearPendingOtp() {
        _uiState.update { it.copy(pendingOtpEmail = null) }
    }

    fun logout() {
        viewModelScope.launch {
            depositPollJob?.cancel()
            backgroundSyncJob?.cancel()
            baselineInitialized = false
            knownDepositStatuses.clear()
            knownWithdrawalStatuses.clear()
            knownCommissionIds.clear()
            repo.logout()
            val savedEmail = repo.prefs.getSavedEmail()
            val remember = repo.prefs.getRememberMe()
            _uiState.value = ZivoUiState(
                isBootstrapping = false,
                isAuthenticated = false,
                savedEmail = savedEmail,
                rememberMe = remember
            )
            checkAppUpdates()
        }
    }

    // endregion

    // region Data Loading & Sync

    fun refreshDashboardData(checkPinGate: Boolean = false) {
        viewModelScope.launch {
            try {
                val profile = runCatching { repo.fetchProfile() }.getOrDefault(_uiState.value.profile)
                val avatarUrl = repo.resolveAvatarUrl(profile.avatarKey)
                val walletRaw = runCatching { repo.fetchWalletSnapshot() }.getOrDefault(_uiState.value.walletSnapshot)
                val settings = runCatching { repo.fetchAppSettings() }.getOrDefault(_uiState.value.appSettings)
                val plans = runCatching { repo.fetchPlans() }.getOrDefault(_uiState.value.plans)
                val deposits = runCatching { repo.fetchDeposits() }.getOrDefault(_uiState.value.deposits)
                val withdrawals = runCatching { repo.fetchWithdrawals() }.getOrDefault(_uiState.value.withdrawals)
                val commissions = runCatching { repo.fetchReferralCommissions() }.getOrDefault(_uiState.value.commissions)
                val wallets = runCatching { repo.fetchPayoutWallets() }.getOrDefault(_uiState.value.payoutWallets)
                val pinLock = runCatching { repo.fetchPinLockStatus() }.getOrDefault(_uiState.value.pinLockStatus)
                val referralRaw = runCatching { repo.fetchReferralSummary() }.getOrDefault(_uiState.value.referralSummary)
                val isAdmin = runCatching { repo.checkIsAdmin() }.getOrDefault(false)

                val sumCommissions = commissions.sumOf { it.amountPaisa }
                val wallet = if (walletRaw.totalCommissionPaisa == 0L && sumCommissions > 0L) {
                    walletRaw.copy(totalCommissionPaisa = sumCommissions)
                } else walletRaw
                val referralSummary = if (referralRaw.totalEarnedPaisa == 0L && sumCommissions > 0L) {
                    referralRaw.copy(totalEarnedPaisa = sumCommissions)
                } else referralRaw

                val installedVersion = UpdateService.getInstalledAppVersion(appContext)
                detectAndNotifyChanges(deposits, withdrawals, commissions)

                _uiState.update {
                    it.copy(
                        profile = profile,
                        avatarUrl = avatarUrl,
                        walletSnapshot = wallet,
                        appSettings = settings,
                        updateState = UpdateService.checkForUpdate(settings, installedVersion),
                        plans = plans,
                        deposits = deposits,
                        withdrawals = withdrawals,
                        commissions = commissions,
                        payoutWallets = wallets,
                        pinLockStatus = pinLock,
                        referralSummary = referralSummary,
                        isAdmin = isAdmin,
                        needsPinSetup = if (checkPinGate) !pinLock.hasPin else it.needsPinSetup
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    private fun startBackgroundStatusPolling() {
        backgroundSyncJob?.cancel()
        backgroundSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(20_000L)
                if (!_uiState.value.isAuthenticated) break
                try {
                    val deposits = repo.fetchDeposits()
                    val withdrawals = repo.fetchWithdrawals()
                    val commissions = repo.fetchReferralCommissions()
                    val wallet = repo.fetchWalletSnapshot()
                    detectAndNotifyChanges(deposits, withdrawals, commissions)
                    _uiState.update {
                        it.copy(
                            deposits = deposits,
                            withdrawals = withdrawals,
                            commissions = commissions,
                            walletSnapshot = wallet
                        )
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun detectAndNotifyChanges(
        deposits: List<DepositRecord>,
        withdrawals: List<WithdrawalRecord>,
        commissions: List<ReferralCommission>
    ) {
        if (!baselineInitialized) {
            deposits.forEach { knownDepositStatuses[it.id] = it.status }
            withdrawals.forEach { knownWithdrawalStatuses[it.id] = it.status }
            commissions.forEach { knownCommissionIds.add(it.id) }
            baselineInitialized = true
            return
        }

        val newItems = mutableListOf<ZivoNotificationItem>()

        deposits.forEach { d ->
            val prev = knownDepositStatuses[d.id]
            if (prev != null && prev != d.status && d.status == "approved") {
                val msg = "Deposit of ${CurrencyUtils.formatPkr(d.amountPaisa)} has been credited to your wallet."
                ZivoNotificationHelper.showNotification(appContext, d.id.hashCode(), "Deposit Credited", msg)
                newItems.add(
                    ZivoNotificationItem(
                        id = "dep-${d.id}-${d.status}",
                        title = "Deposit Credited",
                        message = msg,
                        timestamp = DateFormatter.formatKarachiDateTime(d.createdAt),
                        isPositive = true
                    )
                )
            }
            knownDepositStatuses[d.id] = d.status
        }

        withdrawals.forEach { w ->
            val prev = knownWithdrawalStatuses[w.id]
            if (prev != null && prev != w.status && (w.status == "approved" || w.status == "rejected")) {
                val approved = w.status == "approved"
                val title = if (approved) "Withdrawal Approved" else "Withdrawal Rejected"
                val msg = if (approved) {
                    "Your withdrawal of ${CurrencyUtils.formatPkr(w.amountPaisa)} was sent to your payout wallet."
                } else {
                    "Withdrawal of ${CurrencyUtils.formatPkr(w.amountPaisa)} was rejected & refunded. ${w.notes.orEmpty()}"
                }
                ZivoNotificationHelper.showNotification(appContext, w.id.hashCode(), title, msg)
                newItems.add(
                    ZivoNotificationItem(
                        id = "wd-${w.id}-${w.status}",
                        title = title,
                        message = msg,
                        timestamp = DateFormatter.formatKarachiDateTime(w.createdAt),
                        isPositive = approved
                    )
                )
            }
            knownWithdrawalStatuses[w.id] = w.status
        }

        commissions.forEach { c ->
            if (!knownCommissionIds.contains(c.id)) {
                knownCommissionIds.add(c.id)
                val msg = "You earned ${CurrencyUtils.formatPkr(c.amountPaisa)} referral commission!"
                ZivoNotificationHelper.showNotification(appContext, c.id.hashCode(), "Referral Commission Earned", msg)
                newItems.add(
                    ZivoNotificationItem(
                        id = "com-${c.id}",
                        title = "Commission Earned",
                        message = msg,
                        timestamp = DateFormatter.formatKarachiDateTime(c.createdAt),
                        isPositive = true
                    )
                )
            }
        }

        if (newItems.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    notifications = (newItems + it.notifications).take(30),
                    unreadNotifications = it.unreadNotifications + newItems.size
                )
            }
        }
    }

    fun markNotificationsRead() {
        _uiState.update { it.copy(unreadNotifications = 0) }
    }

    // endregion

    // region PIN Setup & Security

    fun completeFirstTimePinSetup(pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.setWithdrawalPin(pin)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        needsPinSetup = false,
                        showPinCelebration = true,
                        pinLockStatus = it.pinLockStatus.copy(hasPin = true, failedAttempts = 0, lockedUntil = null),
                        successMessage = "6-digit withdrawal PIN secured!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to set PIN") }
            }
        }
    }

    fun dismissPinCelebration() {
        _uiState.update { it.copy(showPinCelebration = false) }
    }

    fun resetWithdrawalPin(oldPin: String, newPin: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val valid = repo.checkWithdrawalPin(oldPin)
                if (!valid) {
                    val lock = repo.fetchPinLockStatus()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pinLockStatus = lock,
                            errorMessage = "Incorrect current PIN. Failed attempts: ${lock.failedAttempts}/5"
                        )
                    }
                    return@launch
                }
                repo.setWithdrawalPin(newPin)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pinLockStatus = PinLockStatus(hasPin = true),
                        successMessage = "Withdrawal PIN updated successfully"
                    )
                }
                onSuccess()
            } catch (e: Exception) {
                val lock = runCatching { repo.fetchPinLockStatus() }.getOrDefault(_uiState.value.pinLockStatus)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pinLockStatus = lock,
                        errorMessage = e.message ?: "Failed to update PIN"
                    )
                }
            }
        }
    }

    fun changePassword(newPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.changePassword(newPassword)
                _uiState.update { it.copy(isLoading = false, successMessage = "Password changed successfully") }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Password change failed") }
            }
        }
    }

    fun loadSecurityDetails() {
        viewModelScope.launch {
            val factors = runCatching { repo.getMfaFactors() }.getOrDefault(emptyList())
            val devices = runCatching { repo.fetchDevices() }.getOrDefault(emptyList())
            _uiState.update { it.copy(mfaFactors = factors, devices = devices) }
        }
    }

    fun enrollTotp() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val result = repo.enrollTotp()
                _uiState.update { it.copy(isLoading = false, mfaEnrollResult = result) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "2FA enrollment failed") }
            }
        }
    }

    fun verifyTotp(code: String) {
        val factorId = _uiState.value.mfaEnrollResult?.factorId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.verifyTotp(factorId, code)
                val factors = repo.getMfaFactors()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mfaEnrollResult = null,
                        mfaFactors = factors,
                        successMessage = "Authenticator 2FA enabled"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Invalid 2FA code") }
            }
        }
    }

    fun removeMfaFactor(factorId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.removeMfaFactor(factorId)
                val factors = repo.getMfaFactors()
                _uiState.update { it.copy(isLoading = false, mfaFactors = factors, successMessage = "2FA disabled") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not disable 2FA") }
            }
        }
    }

    fun revokeDeviceSession(sessionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.revokeDeviceSession(sessionId)
                val devices = repo.fetchDevices()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        devices = devices,
                        successMessage = "Session revoked successfully"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Revoke failed") }
            }
        }
    }

    // endregion

    // region Deposit, Withdrawal, Plans, Profile

    fun beginDeposit(amountPaisa: Long, method: String = "cryptoeze") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val order = repo.beginDeposit(amountPaisa, method)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeDepositOrder = order,
                        activeDepositStatus = "pending"
                    )
                }
                startDepositPolling(order.depositId)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Unable to start deposit") }
            }
        }
    }

    private fun startDepositPolling(depositId: String) {
        if (depositId.isBlank()) return
        depositPollJob?.cancel()
        depositPollJob = viewModelScope.launch {
            repeat(60) {
                delay(5_000L)
                try {
                    val rec = repo.fetchDepositById(depositId)
                    if (rec != null) {
                        _uiState.update { it.copy(activeDepositStatus = rec.status) }
                        if (rec.status == "approved" || rec.status == "rejected") {
                            refreshDashboardData()
                            return@launch
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun clearActiveDeposit() {
        depositPollJob?.cancel()
        _uiState.update { it.copy(activeDepositOrder = null, activeDepositStatus = null) }
        refreshDashboardData()
    }

    fun savePayoutWallet(
        existingId: String?,
        provider: String,
        accountName: String,
        accountNumber: String,
        cnic: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.savePayoutWallet(existingId, provider, accountName, accountNumber, cnic)
                val wallets = repo.fetchPayoutWallets()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        payoutWallets = wallets,
                        successMessage = if (existingId == null) "Payout wallet added" else "Payout wallet updated"
                    )
                }
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to save wallet") }
            }
        }
    }

    fun submitWithdrawal(amountPaisa: Long, walletId: String, pin: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.requestWithdrawal(amountPaisa, walletId, pin)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Withdrawal of ${CurrencyUtils.formatPkr(amountPaisa)} submitted!"
                    )
                }
                refreshDashboardData()
                onSuccess()
            } catch (e: Exception) {
                val lock = runCatching { repo.fetchPinLockStatus() }.getOrDefault(_uiState.value.pinLockStatus)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pinLockStatus = lock,
                        errorMessage = e.message ?: "Withdrawal request failed"
                    )
                }
            }
        }
    }

    fun purchasePlan(plan: VipPlan) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.purchasePlan(plan.id)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "${plan.name} activated!"
                    )
                }
                refreshDashboardData()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Purchase failed") }
            }
        }
    }

    fun updateProfile(
        phoneInput: String,
        whatsapp: String?,
        telegram: String?,
        facebook: String?,
        dob: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val updated = repo.updateProfile(
                    DateFormatter.normalizePhoneLocal10(phoneInput),
                    whatsapp,
                    telegram,
                    facebook,
                    dob
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profile = updated,
                        successMessage = "Profile updated"
                    )
                }
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Profile update failed") }
            }
        }
    }

    fun selectAvatarPreset(presetKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val updated = repo.setAvatarPreset(presetKey)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profile = updated,
                        avatarUrl = null,
                        successMessage = "Avatar updated"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Avatar update failed") }
            }
        }
    }

    fun refreshAvatarSignedUrl() {
        val key = _uiState.value.profile.avatarKey ?: return
        viewModelScope.launch {
            val signed = repo.resolveAvatarUrl(key)
            if (signed != null && signed != _uiState.value.avatarUrl) {
                _uiState.update { it.copy(avatarUrl = signed) }
            }
        }
    }

    fun uploadAvatar(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val (updated, signedUrl) = repo.uploadAvatarFromUri(uri)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profile = updated,
                        avatarUrl = signedUrl,
                        successMessage = "Profile photo uploaded"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Upload failed") }
            }
        }
    }

    // endregion

    // region Admin Actions

    fun loadAdminData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val overview = repo.fetchAdminOverview()
                val earnings = repo.fetchAdminEarnings(14)
                val pendingWithdrawals = repo.fetchAdminPendingWithdrawals()
                val settings = repo.fetchAppSettings()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        adminOverview = overview,
                        adminEarnings = earnings,
                        adminPendingWithdrawals = pendingWithdrawals,
                        appSettings = settings
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load admin data") }
            }
        }
    }

    fun reviewWithdrawal(withdrawalId: String, decision: String, notes: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.adminReviewWithdrawal(withdrawalId, decision, notes)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = if (decision == "approve") "Withdrawal approved" else "Withdrawal rejected & refunded"
                    )
                }
                loadAdminData()
                refreshDashboardData()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Action failed") }
            }
        }
    }

    fun updateAdminSettings(updated: AppSettings) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.updateAppSettingsAdmin(updated)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        appSettings = updated,
                        successMessage = "Platform settings saved"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not save settings") }
            }
        }
    }

    // endregion

    class Factory(
        private val context: Context,
        private val repository: ZivoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZivoViewModel(context.applicationContext, repository) as T
        }
    }
}
