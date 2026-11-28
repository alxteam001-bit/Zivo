package com.example.data.model

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val sessionId: String? = null
)

data class UserProfile(
    val id: String = "",
    val fullName: String = "",
    val phoneLocal: String = "",
    val displayId: String = "",
    val avatarKey: String? = null,
    val dateOfBirth: String? = null,
    val whatsapp: String? = null,
    val telegram: String? = null,
    val facebook: String? = null,
    val createdAt: String? = null
)

data class WalletSnapshot(
    val balancePaisa: Long = 0L,
    val currency: String = "PKR",
    val activePlanName: String? = null,
    val activePlanId: String? = null,
    val todayEarningsPaisa: Long = 0L,
    val totalCommissionPaisa: Long = 0L
)

data class DepositRecord(
    val id: String = "",
    val displayId: String = "",
    val userId: String = "",
    val amountPaisa: Long = 0L,
    val paymentMethod: String = "qr",
    val status: String = "pending",
    val cryptoezeOrderId: String? = null,
    val gatewayReference: String? = null,
    val createdAt: String? = null
)

data class WithdrawalRecord(
    val id: String = "",
    val displayId: String = "",
    val userId: String = "",
    val amountPaisa: Long = 0L,
    val payoutWalletId: String = "",
    val status: String = "pending",
    val notes: String? = null,
    val createdAt: String? = null,
    // Optional hydrated fields for Admin review
    val userFullName: String? = null,
    val userDisplayId: String? = null,
    val walletProvider: String? = null,
    val walletAccountName: String? = null,
    val walletAccountNumber: String? = null,
    val walletCnic: String? = null
)

data class PayoutWallet(
    val id: String = "",
    val userId: String = "",
    val provider: String = "easypaisa", // easypaisa | jazzcash | upaisa
    val accountName: String = "",
    val accountNumber: String = "",
    val cnic: String = "",
    val isActive: Boolean = true
)

data class VipPlan(
    val id: String = "",
    val name: String = "",
    val pricePaisa: Long = 0L,
    val commissionPercent: Double = 0.0,
    val isActive: Boolean = true,
    val validityDays: Int? = null,
    val dailyRatePaisa: Long? = null,
    val description: String? = null
)

data class PlanPurchase(
    val id: String = "",
    val userId: String = "",
    val planId: String = "",
    val planName: String = "",
    val amountPaisa: Long = 0L,
    val createdAt: String? = null
)

data class ReferralCommission(
    val id: String = "",
    val referrerId: String = "",
    val refereeId: String = "",
    val refereeDisplayId: String = "",
    val planPurchaseId: String? = null,
    val amountPaisa: Long = 0L,
    val createdAt: String? = null
)

data class ReferralNode(
    val id: String = "",
    val fullName: String = "",
    val displayId: String = "",
    val level: Int = 1,
    val earnedPaisa: Long = 0L,
    val purchasedPlanName: String? = null,
    val depositSummaryPaisa: Long = 0L,
    val joinedAt: String? = null
)

data class ReferralSummary(
    val referredCount: Int = 0,
    val totalEarnedPaisa: Long = 0L,
    val referrals: List<ReferralNode> = emptyList()
)

data class DeviceLogin(
    val id: String = "",
    val userId: String = "",
    val ipAddress: String = "",
    val locationCity: String = "",
    val locationCountry: String = "",
    val deviceInfo: String = "",
    val sessionId: String = "",
    val createdAt: String? = null,
    val lastActive: String? = null,
    val isActive: Boolean = true
)

data class AppSettings(
    val minDepositPaisa: Long = 50000L,
    val maxDepositPaisa: Long = 10000000L,
    val minWithdrawalPaisa: Long = 50000L,
    val maxWithdrawalPaisa: Long = 5000000L,
    val depositsEnabled: Boolean = true,
    val withdrawalsEnabled: Boolean = true,
    val appLatestVersion: String = "1.0.0",
    val appMinVersion: String = "1.0.0",
    val apkDownloadUrl: String = "",
    val releaseNotes: String = "",
    val githubReleasesRepo: String = "",
    val expectedApkSha256: String = "",
    val expectedCertSha256: String = ""
)

data class PinLockStatus(
    val hasPin: Boolean = false,
    val failedAttempts: Int = 0,
    val lockedUntil: String? = null
)

data class BeginDepositResult(
    val depositId: String = "",
    val displayId: String = "",
    val cryptoezeOrderId: String? = null,
    val paymentUrl: String? = null,
    val amountPaisa: Long = 0L
)

data class AdminOverview(
    val totalUsers: Int = 0,
    val totalDepositsPaisa: Long = 0L,
    val totalWithdrawalsPaisa: Long = 0L,
    val pendingDepositsCount: Int = 0,
    val pendingWithdrawalsCount: Int = 0,
    val systemBalancePaisa: Long = 0L
)

data class AdminEarningPoint(
    val date: String = "",
    val directSalesPaisa: Long = 0L,
    val referralSplitPaisa: Long = 0L,
    val totalPaisa: Long = 0L
)

data class AdminUserSummary(
    val id: String = "",
    val displayId: String = "",
    val fullName: String = "",
    val phoneLocal: String = "",
    val createdAt: String? = null,
    val balancePaisa: Long = 0L,
    val activePlanName: String? = null,
    val purchasedPlansCount: Int = 0,
    val referralCount: Int = 0,
    val commissionEarnedPaisa: Long = 0L,
    val totalDepositsPaisa: Long = 0L,
    val totalWithdrawalsPaisa: Long = 0L
)

data class MfaFactor(
    val id: String,
    val friendlyName: String,
    val factorType: String,
    val status: String
)

data class MfaEnrollResult(
    val factorId: String,
    val secret: String,
    val uri: String
)

sealed class RecordItem {
    abstract val id: String
    abstract val displayId: String
    abstract val amountPaisa: Long
    abstract val createdAt: String?

    data class Deposit(val record: DepositRecord) : RecordItem() {
        override val id: String get() = record.id
        override val displayId: String get() = record.displayId
        override val amountPaisa: Long get() = record.amountPaisa
        override val createdAt: String? get() = record.createdAt
    }

    data class Withdrawal(val record: WithdrawalRecord) : RecordItem() {
        override val id: String get() = record.id
        override val displayId: String get() = record.displayId
        override val amountPaisa: Long get() = record.amountPaisa
        override val createdAt: String? get() = record.createdAt
    }

    data class Commission(val record: ReferralCommission) : RecordItem() {
        override val id: String get() = record.id
        override val displayId: String get() = record.refereeDisplayId
        override val amountPaisa: Long get() = record.amountPaisa
        override val createdAt: String? get() = record.createdAt
    }
}

data class ZivoNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val timestamp: String,
    val isPositive: Boolean = true
)

sealed class AppUpdateState {
    data object None : AppUpdateState()
    data class Optional(
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val expectedSha256: String = "",
        val expectedCertSha256: String = ""
    ) : AppUpdateState()

    data class Mandatory(
        val minVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val expectedSha256: String = "",
        val expectedCertSha256: String = ""
    ) : AppUpdateState()
}

sealed class ApkDownloadState {
    data object Idle : ApkDownloadState()
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : ApkDownloadState()
    data object Verifying : ApkDownloadState()
    data class ReadyToInstall(val filePath: String) : ApkDownloadState()
    data class Failed(val reason: String) : ApkDownloadState()
}
