package com.example.viewmodel

import com.example.data.model.*

data class ZivoUiState(
    val isBootstrapping: Boolean = true,
    val isAuthenticated: Boolean = false,
    val userEmail: String = "",
    val currentSessionId: String? = null,
    val savedEmail: String = "",
    val rememberMe: Boolean = true,
    val pendingOtpEmail: String? = null,
    val otpResendCooldownSeconds: Int = 0,
    val referralCodeFromLink: String? = null,
    val needsPinSetup: Boolean = false,
    val showPinCelebration: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val dashboardErrorMessage: String? = null,
    val profile: UserProfile = UserProfile(),
    val avatarUrl: String? = null,
    val walletSnapshot: WalletSnapshot = WalletSnapshot(),
    val balanceVisible: Boolean = true,
    val appSettings: AppSettings = AppSettings(),
    val updateState: AppUpdateState = AppUpdateState.None,
    val updateDismissed: Boolean = false,
    val apkDownloadState: ApkDownloadState = ApkDownloadState.Idle,
    val plans: List<VipPlan> = emptyList(),
    val planPurchases: List<PlanPurchase> = emptyList(),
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
    val adminUsers: List<AdminUserSummary> = emptyList(),
    val adminPendingWithdrawals: List<WithdrawalRecord> = emptyList(),
    val adminDeposits: List<DepositRecord> = emptyList(),
    val adminPlans: List<VipPlan> = emptyList(),
    val notifications: List<ZivoNotificationItem> = emptyList(),
    val unreadNotifications: Int = 0
) {
    val hasVerifiedTotp: Boolean
        get() = mfaFactors.any { it.status == "verified" && it.factorType.equals("totp", ignoreCase = true) }

    val verifiedTotpFactorId: String?
        get() = mfaFactors.firstOrNull { it.status == "verified" && it.factorType.equals("totp", ignoreCase = true) }?.id
}
