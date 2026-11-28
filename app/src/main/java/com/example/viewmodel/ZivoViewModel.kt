package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.ZivoRepository
import com.example.services.ApkUpdateDownloader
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
import java.util.UUID

class ZivoViewModel(
    private val appContext: Context,
    private val repo: ZivoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZivoUiState())
    val uiState: StateFlow<ZivoUiState> = _uiState.asStateFlow()

    private var depositPollJob: Job? = null
    private var backgroundSyncJob: Job? = null
    private var otpCooldownJob: Job? = null
    private var apkDownloadJob: Job? = null

    private var depositInFlight = false
    private var withdrawalInFlight = false
    private var planPurchaseInFlight = false
    private var isForegrounded = true

    private val knownDepositStatuses = mutableMapOf<String, String>()
    private val knownWithdrawalStatuses = mutableMapOf<String, String>()
    private val knownCommissionIds = mutableSetOf<String>()
    private var baselineInitialized = false

    private val terminalDepositStatuses = setOf(
        "approved", "successful", "completed", "rejected", "canceled", "cancelled", "failed", "expired"
    )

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
                recoverPendingDeposit()
                startForegroundPolling()
            }
            _uiState.update { it.copy(isBootstrapping = false) }
        }
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()

        val refParam = uri.getQueryParameter("ref")?.trim()
        if (!refParam.isNullOrBlank() && (host == "zivo.us.ci" || host.endsWith(".zivo.us.ci"))) {
            val ownId = _uiState.value.profile.displayId
            if (ownId.isNotBlank() && ownId == refParam) {
                _uiState.update { it.copy(errorMessage = "Self-referral is not permitted.") }
            } else {
                _uiState.update { it.copy(referralCodeFromLink = refParam) }
            }
        }

        if (scheme == "zivo" && host == "deposit-return") {
            checkPendingDepositOnResume()
        }
    }

    fun onAppResumed() {
        isForegrounded = true
        if (_uiState.value.isAuthenticated) {
            viewModelScope.launch {
                val active = repo.verifySessionStillActive()
                if (!active) {
                    handleForcedSignOut("Your session expired or was revoked. Please sign in again.")
                    return@launch
                }
                checkPendingDepositOnResume()
                startForegroundPolling()
            }
        }
    }

    fun onAppPaused() {
        isForegrounded = false
        depositPollJob?.cancel()
        backgroundSyncJob?.cancel()
    }

    // region Updates & APK Downloader

    fun checkAppUpdates() {
        viewModelScope.launch {
            try {
                var settings = repo.fetchAppSettings()
                if (settings.githubReleasesRepo.isNotBlank()) {
                    val gh = repo.fetchLatestGitHubRelease(settings.githubReleasesRepo)
                    if (gh != null) {
                        val shouldPreferGh = settings.apkDownloadUrl.isBlank() ||
                            UpdateService.compareSemVer(gh.appLatestVersion, settings.appLatestVersion) > 0
                        if (shouldPreferGh) {
                            settings = settings.copy(
                                appLatestVersion = gh.appLatestVersion,
                                apkDownloadUrl = gh.apkDownloadUrl,
                                releaseNotes = gh.releaseNotes.ifBlank { settings.releaseNotes }
                            )
                        }
                    }
                }
                val installed = UpdateService.getInstalledAppVersion(appContext)
                val update = UpdateService.checkForUpdate(settings, installed)
                _uiState.update { it.copy(appSettings = settings, updateState = update) }
            } catch (_: Exception) {
            }
        }
    }

    fun startApkUpdateDownload() {
        val state = _uiState.value.updateState
        val (url, sha256, certSha256) = when (state) {
            is AppUpdateState.Mandatory -> Triple(state.downloadUrl, state.expectedSha256, state.expectedCertSha256)
            is AppUpdateState.Optional -> Triple(state.downloadUrl, state.expectedSha256, state.expectedCertSha256)
            AppUpdateState.None -> return
        }
        apkDownloadJob?.cancel()
        apkDownloadJob = viewModelScope.launch {
            ApkUpdateDownloader.downloadAndVerifyApk(
                context = appContext,
                downloadUrl = url,
                expectedSha256 = sha256,
                expectedCertSha256 = certSha256
            ).collect { dlState ->
                _uiState.update { it.copy(apkDownloadState = dlState) }
            }
        }
    }

    fun cancelApkUpdateDownload() {
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState.Idle) }
    }

    fun dismissOptionalUpdate() {
        cancelApkUpdateDownload()
        _uiState.update { it.copy(updateDismissed = true) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun toggleBalanceVisibility() {
        _uiState.update { it.copy(balanceVisible = !it.balanceVisible) }
    }

    // endregion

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
                recoverPendingDeposit()
                startForegroundPolling()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Login failed") }
            }
        }
    }

    fun signUp(
        fullName: String,
        phoneLocal10Input: String,
        email: String,
        password: String,
        referralCode: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val phone10 = DateFormatter.normalizePhoneLocal10(phoneLocal10Input)
                val cleanRef = referralCode?.trim()?.takeIf { it.isNotBlank() }
                val session = repo.signUp(fullName.trim(), phone10, email.trim(), password, cleanRef)
                if (session != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            userEmail = session.email,
                            currentSessionId = session.sessionId,
                            referralCodeFromLink = null
                        )
                    }
                    refreshDashboardData(checkPinGate = true)
                    startForegroundPolling()
                } else {
                    startOtpCooldown(60)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingOtpEmail = email.trim(),
                            referralCodeFromLink = null,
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
                otpCooldownJob?.cancel()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pendingOtpEmail = null,
                        otpResendCooldownSeconds = 0,
                        isAuthenticated = true,
                        userEmail = session.email,
                        currentSessionId = session.sessionId
                    )
                }
                refreshDashboardData(checkPinGate = true)
                startForegroundPolling()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Invalid or expired OTP") }
            }
        }
    }

    fun resendOtp() {
        val email = _uiState.value.pendingOtpEmail ?: return
        if (_uiState.value.otpResendCooldownSeconds > 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.resendOtp(email)
                startOtpCooldown(60)
                _uiState.update { it.copy(isLoading = false, successMessage = "New 6-digit OTP sent to $email") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not resend OTP") }
            }
        }
    }

    private fun startOtpCooldown(seconds: Int) {
        otpCooldownJob?.cancel()
        otpCooldownJob = viewModelScope.launch {
            for (rem in seconds downTo 0) {
                _uiState.update { it.copy(otpResendCooldownSeconds = rem) }
                if (rem > 0) delay(1_000L)
            }
        }
    }

    fun clearPendingOtp() {
        otpCooldownJob?.cancel()
        _uiState.update { it.copy(pendingOtpEmail = null, otpResendCooldownSeconds = 0) }
    }

    fun logout() {
        viewModelScope.launch {
            handleForcedSignOut(null)
        }
    }

    private suspend fun handleForcedSignOut(reason: String?) {
        depositPollJob?.cancel()
        backgroundSyncJob?.cancel()
        otpCooldownJob?.cancel()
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
            rememberMe = remember,
            errorMessage = reason
        )
        checkAppUpdates()
    }

    // endregion

    // region Data Loading, Role Segregation & Notifications

    fun refreshDashboardData(checkPinGate: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(dashboardErrorMessage = null) }
            try {
                val isAdmin = runCatching { repo.checkIsAdmin() }.getOrDefault(false)
                val profile = repo.fetchProfile()
                val avatarUrl = repo.resolveAvatarUrl(profile.avatarKey)
                val settings = runCatching { repo.fetchAppSettings() }.getOrDefault(_uiState.value.appSettings)
                val mfaFactors = runCatching { repo.getMfaFactors() }.getOrDefault(_uiState.value.mfaFactors)

                if (isAdmin) {
                    _uiState.update {
                        it.copy(
                            isAdmin = true,
                            needsPinSetup = false,
                            profile = profile,
                            avatarUrl = avatarUrl,
                            appSettings = settings,
                            mfaFactors = mfaFactors
                        )
                    }
                    loadAdminData()
                    return@launch
                }

                val walletRaw = repo.fetchWalletSnapshot()
                val plans = runCatching { repo.fetchPlans() }.getOrDefault(_uiState.value.plans)
                val purchases = runCatching { repo.fetchMyPlanPurchases() }.getOrDefault(_uiState.value.planPurchases)
                val deposits = runCatching { repo.fetchDeposits() }.getOrDefault(_uiState.value.deposits)
                val withdrawals = runCatching { repo.fetchWithdrawals() }.getOrDefault(_uiState.value.withdrawals)
                val commissions = runCatching { repo.fetchReferralCommissions() }.getOrDefault(_uiState.value.commissions)
                val wallets = runCatching { repo.fetchPayoutWallets() }.getOrDefault(_uiState.value.payoutWallets)
                val pinLock = runCatching { repo.fetchPinLockStatus() }.getOrDefault(_uiState.value.pinLockStatus)
                val referralRaw = runCatching { repo.fetchReferralSummary() }.getOrDefault(_uiState.value.referralSummary)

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
                        isAdmin = false,
                        profile = profile,
                        avatarUrl = avatarUrl,
                        walletSnapshot = wallet,
                        appSettings = settings,
                        updateState = UpdateService.checkForUpdate(settings, installedVersion),
                        plans = plans,
                        planPurchases = purchases,
                        deposits = deposits,
                        withdrawals = withdrawals,
                        commissions = commissions,
                        payoutWallets = wallets,
                        pinLockStatus = pinLock,
                        referralSummary = referralSummary,
                        mfaFactors = mfaFactors,
                        needsPinSetup = if (checkPinGate) !pinLock.hasPin else it.needsPinSetup
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(dashboardErrorMessage = e.message ?: "Failed to sync data") }
            }
        }
    }

    private fun startForegroundPolling() {
        if (!isForegrounded || _uiState.value.isAdmin) return
        backgroundSyncJob?.cancel()
        backgroundSyncJob = viewModelScope.launch {
            while (isActive && isForegrounded) {
                delay(25_000L)
                if (!_uiState.value.isAuthenticated || !isForegrounded || _uiState.value.isAdmin) break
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

    private suspend fun detectAndNotifyChanges(
        deposits: List<DepositRecord>,
        withdrawals: List<WithdrawalRecord>,
        commissions: List<ReferralCommission>
    ) {
        val persistedIds = repo.prefs.getNotifiedEventIds()
        if (!baselineInitialized) {
            deposits.forEach { knownDepositStatuses[it.id] = it.status }
            withdrawals.forEach { knownWithdrawalStatuses[it.id] = it.status }
            commissions.forEach { knownCommissionIds.add(it.id) }
            baselineInitialized = true
            return
        }

        val newItems = mutableListOf<ZivoNotificationItem>()
        val newEventKeys = mutableSetOf<String>()

        deposits.forEach { d ->
            val prev = knownDepositStatuses[d.id]
            val eventKey = "dep-${d.id}-${d.status}"
            val st = d.status.lowercase()
            if (prev != null && prev != d.status && (st == "approved" || st == "successful" || st == "completed") && eventKey !in persistedIds) {
                newEventKeys.add(eventKey)
                val msg = "Deposit of ${CurrencyUtils.formatPkr(d.amountPaisa)} has been credited to your wallet."
                ZivoNotificationHelper.showLocalActivityAlert(
                    appContext,
                    d.id.hashCode(),
                    "Deposit Credited",
                    "Your deposit status is approved. Open zivo to view your wallet."
                )
                newItems.add(
                    ZivoNotificationItem(
                        id = eventKey,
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
            val eventKey = "wd-${w.id}-${w.status}"
            val st = w.status.lowercase()
            if (prev != null && prev != w.status && (st == "approved" || st == "rejected") && eventKey !in persistedIds) {
                newEventKeys.add(eventKey)
                val approved = st == "approved"
                val title = if (approved) "Withdrawal Approved" else "Withdrawal Rejected"
                val msg = if (approved) {
                    "Your withdrawal of ${CurrencyUtils.formatPkr(w.amountPaisa)} was approved."
                } else {
                    "Withdrawal of ${CurrencyUtils.formatPkr(w.amountPaisa)} was rejected & refunded. ${w.notes.orEmpty()}"
                }
                ZivoNotificationHelper.showLocalActivityAlert(
                    appContext,
                    w.id.hashCode(),
                    title,
                    "A withdrawal status changed. Open zivo to review details."
                )
                newItems.add(
                    ZivoNotificationItem(
                        id = eventKey,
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
            val eventKey = "com-${c.id}"
            if (!knownCommissionIds.contains(c.id) && eventKey !in persistedIds) {
                knownCommissionIds.add(c.id)
                newEventKeys.add(eventKey)
                val msg = "You earned ${CurrencyUtils.formatPkr(c.amountPaisa)} referral commission!"
                ZivoNotificationHelper.showLocalActivityAlert(
                    appContext,
                    c.id.hashCode(),
                    "Referral Commission Earned",
                    "You received a new referral bonus. Open zivo to view details."
                )
                newItems.add(
                    ZivoNotificationItem(
                        id = eventKey,
                        title = "Commission Earned",
                        message = msg,
                        timestamp = DateFormatter.formatKarachiDateTime(c.createdAt),
                        isPositive = true
                    )
                )
            }
        }

        if (newEventKeys.isNotEmpty()) {
            repo.prefs.addNotifiedEventIds(newEventKeys)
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

    // region PIN & Security (with TOTP assurance)

    fun completeFirstTimePinSetup(pin: String) {
        if (_uiState.value.isAdmin) return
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

    fun verifyTotpForSensitiveAction(code: String, onVerified: () -> Unit) {
        val factorId = _uiState.value.verifiedTotpFactorId
        if (factorId == null) {
            onVerified()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.verifyTotp(factorId, code)
                _uiState.update { it.copy(isLoading = false) }
                onVerified()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Invalid 2FA code") }
            }
        }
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

    // region Deposit (Bounded Backoff + Recovery), Withdrawal, Plans, Profile

    fun beginDeposit(amountPaisa: Long) {
        if (depositInFlight) return
        depositInFlight = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val idemKey = UUID.randomUUID().toString()
                val order = repo.beginDeposit(amountPaisa, method = "qr", idempotencyKey = idemKey)
                if (order.depositId.isNotBlank()) {
                    repo.prefs.savePendingDepositId(order.depositId)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeDepositOrder = order,
                        activeDepositStatus = "pending"
                    )
                }
                startBoundedDepositPolling(order.depositId)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Unable to create deposit order") }
            } finally {
                depositInFlight = false
            }
        }
    }

    private suspend fun recoverPendingDeposit() {
        val savedId = repo.prefs.getPendingDepositId() ?: return
        val rec = runCatching { repo.fetchDepositById(savedId) }.getOrNull() ?: return
        val status = rec.status.lowercase()
        if (status in terminalDepositStatuses) {
            repo.prefs.savePendingDepositId(null)
            _uiState.update {
                it.copy(
                    activeDepositOrder = BeginDepositResult(
                        depositId = rec.id,
                        displayId = rec.displayId,
                        cryptoezeOrderId = rec.cryptoezeOrderId,
                        amountPaisa = rec.amountPaisa
                    ),
                    activeDepositStatus = rec.status
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    activeDepositOrder = BeginDepositResult(
                        depositId = rec.id,
                        displayId = rec.displayId,
                        cryptoezeOrderId = rec.cryptoezeOrderId,
                        amountPaisa = rec.amountPaisa
                    ),
                    activeDepositStatus = rec.status
                )
            }
            startBoundedDepositPolling(rec.id)
        }
    }

    fun checkPendingDepositOnResume() {
        val depositId = _uiState.value.activeDepositOrder?.depositId ?: return
        viewModelScope.launch {
            val rec = runCatching { repo.fetchDepositById(depositId) }.getOrNull() ?: return@launch
            _uiState.update { it.copy(activeDepositStatus = rec.status) }
            if (rec.status.lowercase() in terminalDepositStatuses) {
                repo.prefs.savePendingDepositId(null)
                depositPollJob?.cancel()
                refreshDashboardData()
            } else {
                startBoundedDepositPolling(depositId)
            }
        }
    }

    private fun startBoundedDepositPolling(depositId: String) {
        if (depositId.isBlank() || !isForegrounded) return
        depositPollJob?.cancel()
        val backoffScheduleMs = listOf(5_000L, 5_000L, 8_000L, 12_000L, 18_000L, 25_000L, 25_000L, 25_000L, 25_000L, 25_000L)
        depositPollJob = viewModelScope.launch {
            for (waitMs in backoffScheduleMs) {
                delay(waitMs)
                if (!isForegrounded || !_uiState.value.isAuthenticated) break
                val rec = runCatching { repo.fetchDepositById(depositId) }.getOrNull()
                if (rec != null) {
                    _uiState.update { it.copy(activeDepositStatus = rec.status) }
                    if (rec.status.lowercase() in terminalDepositStatuses) {
                        repo.prefs.savePendingDepositId(null)
                        refreshDashboardData()
                        return@launch
                    }
                }
            }
        }
    }

    fun clearActiveDeposit() {
        depositPollJob?.cancel()
        viewModelScope.launch {
            repo.prefs.savePendingDepositId(null)
        }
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
        if (withdrawalInFlight) return
        withdrawalInFlight = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val idemKey = UUID.randomUUID().toString()
                repo.requestWithdrawal(amountPaisa, walletId, pin, idempotencyKey = idemKey)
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
            } finally {
                withdrawalInFlight = false
            }
        }
    }

    fun purchasePlan(plan: VipPlan) {
        if (planPurchaseInFlight) return
        planPurchaseInFlight = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val idemKey = UUID.randomUUID().toString()
                repo.purchasePlan(plan.id, idempotencyKey = idemKey)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "${plan.name} activated!"
                    )
                }
                refreshDashboardData()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Purchase failed") }
            } finally {
                planPurchaseInFlight = false
            }
        }
    }

    fun updateProfile(
        fullName: String,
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
                    fullName = fullName,
                    phoneLocal = DateFormatter.normalizePhoneLocal10(phoneInput),
                    whatsapp = whatsapp,
                    telegram = telegram,
                    facebook = facebook,
                    dateOfBirth = dob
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

    // endregion

    // region Admin Actions

    fun loadAdminData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val overview = repo.fetchAdminOverview()
                val earnings = repo.fetchAdminEarnings(14)
                val pendingWithdrawals = repo.fetchAdminPendingWithdrawals()
                val deposits = runCatching { repo.fetchAdminDeposits() }.getOrDefault(emptyList())
                val users = runCatching { repo.fetchAdminUsers() }.getOrDefault(emptyList())
                val plans = runCatching { repo.fetchAdminPlans() }.getOrDefault(emptyList())
                val settings = repo.fetchAppSettings()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        adminOverview = overview,
                        adminEarnings = earnings,
                        adminPendingWithdrawals = pendingWithdrawals,
                        adminDeposits = deposits,
                        adminUsers = users,
                        adminPlans = plans,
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
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Action failed") }
            }
        }
    }

    fun saveAdminPlan(
        existingId: String?,
        name: String,
        pricePaisa: Long,
        commissionPercent: Double,
        isActive: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repo.saveAdminPlan(existingId, name, pricePaisa, commissionPercent, isActive)
                val plans = repo.fetchAdminPlans()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        adminPlans = plans,
                        successMessage = if (existingId == null) "VIP plan created" else "VIP plan updated"
                    )
                }
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to save plan") }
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
