package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.example.data.local.SessionPreferences
import com.example.data.model.*
import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseException
import com.example.utils.DateFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

class ZivoRepository(
    private val context: Context,
    private val client: SupabaseClient,
    val prefs: SessionPreferences
) {
    init {
        client.onSessionUpdated = { updated ->
            if (updated != null) {
                prefs.saveSession(updated, prefs.getRememberMe())
            }
        }
    }

    fun currentSession(): AuthSession? = client.currentSession

    suspend fun restoreSession(): AuthSession? {
        val saved = prefs.loadSession()
        client.currentSession = saved
        return saved
    }

    // region Auth & Device Tracking

    suspend fun signUp(
        fullName: String,
        phoneLocal10: String,
        email: String,
        password: String,
        referralCode: String?
    ): AuthSession? {
        val session = client.signUp(email, password, fullName, phoneLocal10, referralCode)
        if (session != null) {
            client.currentSession = session
            prefs.saveSession(session, rememberMe = true)
            recordDeviceLogin(session)
        }
        return session
    }

    suspend fun verifyOtp(email: String, otp: String): AuthSession {
        val session = client.verifySignupOtp(email, otp)
        client.currentSession = session
        prefs.saveSession(session, rememberMe = true)
        recordDeviceLogin(session)
        return session
    }

    suspend fun resendOtp(email: String) {
        client.resendSignupOtp(email)
    }

    suspend fun login(email: String, password: String, rememberMe: Boolean): AuthSession {
        val session = client.signInWithPassword(email, password)
        client.currentSession = session
        prefs.saveSession(session, rememberMe)
        recordDeviceLogin(session)
        return session
    }

    suspend fun logout() {
        client.signOut()
        prefs.clearSession()
    }

    private suspend fun recordDeviceLogin(session: AuthSession) {
        try {
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
            val payload = JSONObject().apply {
                put("user_id", session.userId)
                put("device_info", deviceName)
                put("session_id", session.sessionId ?: "android-${System.currentTimeMillis()}")
                put("is_active", true)
            }
            client.insert("device_logins", payload)
        } catch (_: Exception) {
        }
    }

    // endregion

    // region Profile & Avatars

    suspend fun fetchProfile(): UserProfile {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val arr = client.select("profiles", "id=eq.$uid&select=*")
        if (arr.length() == 0) {
            return UserProfile(id = uid)
        }
        return parseProfile(arr.getJSONObject(0))
    }

    suspend fun resolveAvatarUrl(avatarKey: String?, forceRefresh: Boolean = false): String? {
        return com.example.utils.AvatarHelper.getSignedAvatarUrl(
            client = client,
            avatarKey = avatarKey,
            forceRefresh = forceRefresh
        )
    }

    suspend fun updateProfile(
        phoneLocal: String,
        whatsapp: String?,
        telegram: String?,
        facebook: String?,
        dateOfBirth: String?
    ): UserProfile {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val payload = JSONObject().apply {
            put("phone_local", phoneLocal)
            put("whatsapp", whatsapp?.ifBlank { JSONObject.NULL } ?: JSONObject.NULL)
            put("telegram", telegram?.ifBlank { JSONObject.NULL } ?: JSONObject.NULL)
            put("facebook", facebook?.ifBlank { JSONObject.NULL } ?: JSONObject.NULL)
            put("date_of_birth", dateOfBirth?.ifBlank { JSONObject.NULL } ?: JSONObject.NULL)
        }
        val arr = client.update("profiles", "id=eq.$uid", payload)
        return if (arr.length() > 0) parseProfile(arr.getJSONObject(0)) else fetchProfile()
    }

    suspend fun setAvatarPreset(presetKey: String): UserProfile {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val payload = JSONObject().apply { put("avatar_key", presetKey) }
        val arr = client.update("profiles", "id=eq.$uid", payload)
        com.example.utils.AvatarHelper.invalidate()
        return if (arr.length() > 0) parseProfile(arr.getJSONObject(0)) else fetchProfile()
    }

    suspend fun uploadAvatarFromUri(uri: Uri): Pair<UserProfile, String?> {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val jpegBytes = compressAvatarToJpeg(uri)

        val objectPath = "$uid/avatar_${System.currentTimeMillis()}.jpg"
        val uploadedKey = client.uploadAvatar(objectPath, jpegBytes, "image/jpeg")
        com.example.utils.AvatarHelper.invalidate(uploadedKey)
        val payload = JSONObject().apply { put("avatar_key", uploadedKey) }
        val arr = client.update("profiles", "id=eq.$uid", payload)
        val profile = if (arr.length() > 0) parseProfile(arr.getJSONObject(0)) else fetchProfile()
        val signed = resolveAvatarUrl(uploadedKey, forceRefresh = true)
        return profile to signed
    }

    private fun compressAvatarToJpeg(uri: Uri): ByteArray {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArrayOutputStream()
            input.copyTo(buf)
            buf.toByteArray()
        } ?: throw SupabaseException("Unable to read selected image")

        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return rawBytes

        val maxDim = 512
        val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 86, out)
        if (target !== decoded) target.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    // endregion

    // region Wallet & Snapshot

    suspend fun fetchWalletSnapshot(): WalletSnapshot {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val rpcRes = try {
            client.rpc("wallet_snapshot")
        } catch (_: Exception) {
            null
        }
        val obj = unwrapJsonObject(rpcRes)
        var snapshot = if (obj != null) {
            WalletSnapshot(
                balancePaisa = obj.optLong("balance_paisa", obj.optLong("balance", 0L)),
                currency = obj.optString("currency", "PKR").ifBlank { "PKR" },
                activePlanName = obj.optString("active_plan_name")
                    .ifBlank { obj.optString("plan_name") }
                    .ifBlank { obj.optJSONObject("active_plan")?.optString("name").orEmpty() }
                    .ifBlank { null },
                activePlanId = obj.optString("active_plan_id")
                    .ifBlank { obj.optString("plan_id") }
                    .ifBlank { obj.optJSONObject("active_plan")?.optString("id").orEmpty() }
                    .ifBlank { null },
                todayEarningsPaisa = obj.optLong(
                    "today_earnings_paisa",
                    obj.optLong("today_profit_paisa", obj.optLong("daily_earnings_paisa", 0L))
                ),
                totalCommissionPaisa = obj.optLong(
                    "total_commission_paisa",
                    obj.optLong("referral_commission_paisa", obj.optLong("total_referral_paisa", 0L))
                )
            )
        } else {
            val arr = client.select("wallet_accounts", "user_id=eq.$uid&select=*")
            val balance = if (arr.length() > 0) arr.getJSONObject(0).optLong("balance_paisa", 0L) else 0L
            WalletSnapshot(balancePaisa = balance)
        }

        // Hydrate active plan from plan_purchases if RPC omitted it
        if (snapshot.activePlanName == null) {
            val purchases = runCatching {
                client.select("plan_purchases", "user_id=eq.$uid&order=created_at.desc&limit=1&select=plan_id,plans(name)")
            }.getOrNull()
            if (purchases != null && purchases.length() > 0) {
                val p = purchases.getJSONObject(0)
                val pId = p.optString("plan_id").takeIf { it.isNotBlank() && it != "null" }
                val pName = p.optJSONObject("plans")?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }
                if (pName != null) {
                    snapshot = snapshot.copy(activePlanId = pId, activePlanName = pName)
                }
            }
        }
        return snapshot
    }

    // endregion

    // region PIN & Security

    suspend fun hasWithdrawalPin(): Boolean {
        val res = client.rpc("has_withdrawal_pin")
        return unwrapBoolean(res)
    }

    suspend fun fetchPinLockStatus(): PinLockStatus {
        val hasPin = try {
            hasWithdrawalPin()
        } catch (_: Exception) {
            false
        }
        val uid = client.currentSession?.userId ?: return PinLockStatus(hasPin = hasPin)
        return try {
            val arr = client.select("withdrawal_pins", "user_id=eq.$uid&select=failed_attempts,locked_until")
            if (arr.length() > 0) {
                val o = arr.getJSONObject(0)
                PinLockStatus(
                    hasPin = hasPin,
                    failedAttempts = o.optInt("failed_attempts", 0),
                    lockedUntil = o.optString("locked_until").takeIf { it.isNotBlank() && it != "null" }
                )
            } else {
                PinLockStatus(hasPin = hasPin)
            }
        } catch (_: Exception) {
            PinLockStatus(hasPin = hasPin)
        }
    }

    suspend fun setWithdrawalPin(pin: String) {
        client.rpc("set_withdrawal_pin", JSONObject().apply { put("p_pin", pin) })
    }

    suspend fun checkWithdrawalPin(pin: String): Boolean {
        val res = client.rpc("check_withdrawal_pin", JSONObject().apply { put("p_pin", pin) })
        return unwrapBoolean(res)
    }

    suspend fun changePassword(newPassword: String) {
        client.updatePassword(newPassword)
    }

    suspend fun getMfaFactors(): List<MfaFactor> {
        val arr = client.getMfaFactors()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            MfaFactor(
                id = o.optString("id"),
                friendlyName = o.optString("friendly_name", "Authenticator"),
                factorType = o.optString("factor_type", "totp"),
                status = o.optString("status", "unverified")
            )
        }
    }

    suspend fun enrollTotp(): MfaEnrollResult {
        val obj = client.enrollTotp()
        val totp = obj.optJSONObject("totp") ?: JSONObject()
        return MfaEnrollResult(
            factorId = obj.optString("id"),
            secret = totp.optString("secret"),
            uri = totp.optString("uri")
        )
    }

    suspend fun verifyTotp(factorId: String, code: String) {
        client.verifyTotpFactor(factorId, code)
    }

    suspend fun removeMfaFactor(factorId: String) {
        client.unenrollFactor(factorId)
    }

    suspend fun fetchDevices(): List<DeviceLogin> {
        val uid = client.currentSession?.userId ?: return emptyList()
        val arr = client.select("device_logins", "user_id=eq.$uid&order=last_active.desc&select=*")
        return List(arr.length()) { i -> parseDeviceLogin(arr.getJSONObject(i)) }
    }

    suspend fun revokeDeviceSession(sessionId: String) {
        client.rpc("revoke_auth_session", JSONObject().apply { put("p_session_id", sessionId) })
    }

    // endregion

    // region Deposits & Withdrawals & Payout Wallets

    suspend fun beginDeposit(amountPaisa: Long, method: String = "cryptoeze"): BeginDepositResult {
        val payload = JSONObject().apply {
            put("p_amount_paisa", amountPaisa)
            put("p_method", method)
        }
        val res = client.rpc("begin_deposit", payload)
        val obj = unwrapJsonObject(res) ?: JSONObject()
        return BeginDepositResult(
            depositId = obj.optString("deposit_id").ifBlank { obj.optString("id") },
            displayId = obj.optString("display_id"),
            cryptoezeOrderId = obj.optString("cryptoeze_order_id").takeIf { it.isNotBlank() && it != "null" },
            paymentUrl = obj.optString("payment_url")
                .ifBlank { obj.optString("checkout_url") }
                .ifBlank { obj.optString("redirect_url") }
                .ifBlank { obj.optString("cryptoeze_url") }
                .ifBlank { obj.optString("url") }
                .takeIf { it.isNotBlank() && it != "null" },
            amountPaisa = obj.optLong("amount_paisa", amountPaisa)
        )
    }

    suspend fun fetchDeposits(): List<DepositRecord> {
        val uid = client.currentSession?.userId ?: return emptyList()
        val arr = client.select("deposits", "user_id=eq.$uid&order=created_at.desc&select=*")
        return List(arr.length()) { i -> parseDeposit(arr.getJSONObject(i)) }
    }

    suspend fun fetchDepositById(depositId: String): DepositRecord? {
        val arr = client.select("deposits", "id=eq.$depositId&select=*")
        return if (arr.length() > 0) parseDeposit(arr.getJSONObject(0)) else null
    }

    suspend fun fetchPayoutWallets(): List<PayoutWallet> {
        val uid = client.currentSession?.userId ?: return emptyList()
        val arr = client.select("payout_wallets", "user_id=eq.$uid&select=*")
        return List(arr.length()) { i -> parsePayoutWallet(arr.getJSONObject(i)) }
    }

    suspend fun savePayoutWallet(
        existingId: String?,
        provider: String,
        accountName: String,
        accountNumber: String,
        cnic: String
    ): PayoutWallet {
        val uid = client.currentSession?.userId ?: throw SupabaseException("Not signed in", 401)
        val payload = JSONObject().apply {
            put("user_id", uid)
            put("provider", provider.lowercase(Locale.US))
            put("account_name", accountName.trim())
            put("account_number", accountNumber.filter(Char::isDigit))
            put("cnic", cnic.filter(Char::isDigit))
            put("is_active", true)
        }
        val arr = if (existingId.isNullOrBlank()) {
            client.insert("payout_wallets", payload)
        } else {
            client.update("payout_wallets", "id=eq.$existingId&user_id=eq.$uid", payload)
        }
        if (arr.length() == 0) throw SupabaseException("Unable to save payout wallet")
        return parsePayoutWallet(arr.getJSONObject(0))
    }

    suspend fun requestWithdrawal(amountPaisa: Long, walletId: String, pin: String) {
        val payload = JSONObject().apply {
            put("p_amount_paisa", amountPaisa)
            put("p_wallet_id", walletId)
            put("p_pin", pin)
        }
        client.rpc("request_withdrawal", payload)
    }

    suspend fun fetchWithdrawals(): List<WithdrawalRecord> {
        val uid = client.currentSession?.userId ?: return emptyList()
        val arr = client.select("withdrawals", "user_id=eq.$uid&order=created_at.desc&select=*")
        return List(arr.length()) { i -> parseWithdrawal(arr.getJSONObject(i)) }
    }

    // endregion

    // region Plans & Referrals

    suspend fun fetchPlans(): List<VipPlan> {
        val arr = client.select("plans", "is_active=eq.true&order=price_paisa.asc&select=*")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            VipPlan(
                id = o.optString("id"),
                name = o.optString("name"),
                pricePaisa = o.optLong("price_paisa", 0L),
                commissionPercent = o.optDouble("commission_percent", 0.0),
                isActive = o.optBoolean("is_active", true),
                validityDays = o.optInt("validity_days", o.optInt("duration_days", 0)).takeIf { it > 0 },
                dailyRatePaisa = o.optLong(
                    "daily_rate_paisa",
                    o.optLong("daily_profit_paisa", o.optLong("daily_return_paisa", 0L))
                ).takeIf { it > 0 },
                description = o.optString("description").takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }

    suspend fun purchasePlan(planId: String) {
        client.rpc("purchase_plan", JSONObject().apply { put("p_plan_id", planId) })
    }

    suspend fun fetchReferralCommissions(): List<ReferralCommission> {
        val uid = client.currentSession?.userId ?: return emptyList()
        val arr = client.select("referral_commissions", "referrer_id=eq.$uid&order=created_at.desc&select=*")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ReferralCommission(
                id = o.optString("id"),
                referrerId = o.optString("referrer_id"),
                refereeId = o.optString("referee_id"),
                planPurchaseId = o.optString("plan_purchase_id").takeIf { it.isNotBlank() && it != "null" },
                amountPaisa = o.optLong("amount_paisa", 0L),
                createdAt = o.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }

    suspend fun fetchReferralSummary(): ReferralSummary {
        val res = client.rpc("referral_summary")
        val obj = unwrapJsonObject(res) ?: return ReferralSummary()
        val treeArr = obj.optJSONArray("referrals")
            ?: obj.optJSONArray("tree")
            ?: obj.optJSONArray("items")
            ?: JSONArray()
        val nodes = List(treeArr.length()) { i ->
            val n = treeArr.getJSONObject(i)
            ReferralNode(
                id = n.optString("id").ifBlank { n.optString("referee_id") },
                fullName = n.optString("full_name", "zivo Member"),
                displayId = n.optString("display_id"),
                level = n.optInt("level", 1),
                earnedPaisa = n.optLong("earned_paisa", n.optLong("commission_paisa", 0L)),
                joinedAt = n.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
            )
        }
        return ReferralSummary(
            referredCount = obj.optInt("referred_count", obj.optInt("total_referred", nodes.size)),
            totalEarnedPaisa = obj.optLong("total_earned_paisa", obj.optLong("total_commission_paisa", 0L)),
            referrals = nodes
        )
    }

    // endregion

    // region App Settings

    suspend fun fetchAppSettings(): AppSettings {
        val arr = client.select("app_settings", "select=*")
        if (arr.length() == 0) return AppSettings()

        val first = arr.getJSONObject(0)
        val keyCol = listOf("key", "setting_key", "name").firstOrNull { first.has(it) }
        val valCol = listOf("value", "setting_value").firstOrNull { first.has(it) }

        return if (keyCol != null && valCol != null) {
            val map = mutableMapOf<String, String>()
            for (i in 0 until arr.length()) {
                val row = arr.getJSONObject(i)
                val k = row.optString(keyCol).trim()
                val rawVal = row.opt(valCol)
                val v = when (rawVal) {
                    null, JSONObject.NULL -> ""
                    is JSONObject -> rawVal.optString("value", rawVal.toString())
                    else -> rawVal.toString().trim().trim('"')
                }
                if (k.isNotBlank() && v != "null") map[k] = v
            }
            AppSettings(
                minDepositPaisa = map["min_deposit_paisa"]?.toDoubleOrNull()?.toLong() ?: 50000L,
                maxDepositPaisa = map["max_deposit_paisa"]?.toDoubleOrNull()?.toLong() ?: 10000000L,
                minWithdrawalPaisa = map["min_withdrawal_paisa"]?.toDoubleOrNull()?.toLong() ?: 50000L,
                maxWithdrawalPaisa = map["max_withdrawal_paisa"]?.toDoubleOrNull()?.toLong() ?: 5000000L,
                depositsEnabled = map["deposits_enabled"]?.toBooleanStrictOrNull() ?: true,
                withdrawalsEnabled = map["withdrawals_enabled"]?.toBooleanStrictOrNull() ?: true,
                appLatestVersion = map["app_latest_version"] ?: "1.0.0",
                appMinVersion = map["app_min_version"] ?: "1.0.0",
                apkDownloadUrl = map["apk_download_url"] ?: "",
                releaseNotes = map["release_notes"] ?: ""
            )
        } else {
            AppSettings(
                minDepositPaisa = first.optLong("min_deposit_paisa", 50000L),
                maxDepositPaisa = first.optLong("max_deposit_paisa", 10000000L),
                minWithdrawalPaisa = first.optLong("min_withdrawal_paisa", 50000L),
                maxWithdrawalPaisa = first.optLong("max_withdrawal_paisa", 5000000L),
                depositsEnabled = first.optBoolean("deposits_enabled", true),
                withdrawalsEnabled = first.optBoolean("withdrawals_enabled", true),
                appLatestVersion = first.optString("app_latest_version", "1.0.0"),
                appMinVersion = first.optString("app_min_version", "1.0.0"),
                apkDownloadUrl = first.optString("apk_download_url", ""),
                releaseNotes = first.optString("release_notes", "")
            )
        }
    }

    // endregion

    // region Admin Panel

    suspend fun checkIsAdmin(): Boolean {
        val uid = client.currentSession?.userId ?: return false
        return try {
            val res = client.rpc(
                "has_role",
                JSONObject().apply {
                    put("p_user_id", uid)
                    put("p_role", "admin")
                }
            )
            unwrapBoolean(res)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchAdminOverview(): AdminOverview {
        val res = client.rpc("admin_overview")
        val obj = unwrapJsonObject(res) ?: return AdminOverview()
        return AdminOverview(
            totalUsers = obj.optInt("total_users", 0),
            totalDepositsPaisa = obj.optLong("total_deposits_paisa", 0L),
            totalWithdrawalsPaisa = obj.optLong("total_withdrawals_paisa", 0L),
            pendingDepositsCount = obj.optInt("pending_deposits_count", obj.optInt("pending_deposits", 0)),
            pendingWithdrawalsCount = obj.optInt("pending_withdrawals_count", obj.optInt("pending_withdrawals", 0)),
            systemBalancePaisa = obj.optLong("system_balance_paisa", 0L)
        )
    }

    suspend fun fetchAdminEarnings(days: Int = 14): List<AdminEarningPoint> {
        val res = client.rpc("admin_earnings", JSONObject().apply { put("p_days", days) })
        val arr = when (res) {
            is JSONArray -> res
            is JSONObject -> res.optJSONArray("days") ?: res.optJSONArray("items") ?: JSONArray()
            else -> JSONArray()
        }
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val direct = o.optLong("direct_sales_paisa", o.optLong("direct_paisa", 0L))
            val referral = o.optLong("referral_split_paisa", o.optLong("referral_paisa", 0L))
            val total = o.optLong("total_paisa", direct + referral)
            AdminEarningPoint(
                date = o.optString("date", o.optString("day", "")),
                directSalesPaisa = direct,
                referralSplitPaisa = referral,
                totalPaisa = total
            )
        }
    }

    suspend fun fetchAdminPendingWithdrawals(): List<WithdrawalRecord> {
        val arr = client.select(
            "withdrawals",
            "status=eq.pending&order=created_at.asc&select=*,profiles(full_name,display_id),payout_wallets(provider,account_name,account_number,cnic)"
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val prof = o.optJSONObject("profiles")
            val wallet = o.optJSONObject("payout_wallets")
            parseWithdrawal(o).copy(
                userFullName = prof?.optString("full_name")?.takeIf { it.isNotBlank() },
                userDisplayId = prof?.optString("display_id")?.takeIf { it.isNotBlank() },
                walletProvider = wallet?.optString("provider")?.takeIf { it.isNotBlank() },
                walletAccountName = wallet?.optString("account_name")?.takeIf { it.isNotBlank() },
                walletAccountNumber = wallet?.optString("account_number")?.takeIf { it.isNotBlank() },
                walletCnic = wallet?.optString("cnic")?.takeIf { it.isNotBlank() }
            )
        }
    }

    suspend fun adminReviewWithdrawal(withdrawalId: String, decision: String, notes: String?) {
        val payload = JSONObject().apply {
            put("p_withdrawal_id", withdrawalId)
            put("p_decision", decision)
            if (!notes.isNullOrBlank()) put("p_notes", notes.trim())
        }
        client.rpc("admin_review_withdrawal", payload)
    }

    suspend fun updateAppSettingsAdmin(updated: AppSettings) {
        val existing = client.select("app_settings", "select=*")
        if (existing.length() > 0 && (existing.getJSONObject(0).has("key") || existing.getJSONObject(0).has("setting_key"))) {
            val keyCol = if (existing.getJSONObject(0).has("key")) "key" else "setting_key"
            val valCol = if (existing.getJSONObject(0).has("value")) "value" else "setting_value"
            val entries = mapOf(
                "deposits_enabled" to updated.depositsEnabled.toString(),
                "withdrawals_enabled" to updated.withdrawalsEnabled.toString(),
                "min_deposit_paisa" to updated.minDepositPaisa.toString(),
                "max_deposit_paisa" to updated.maxDepositPaisa.toString(),
                "min_withdrawal_paisa" to updated.minWithdrawalPaisa.toString(),
                "max_withdrawal_paisa" to updated.maxWithdrawalPaisa.toString()
            )
            entries.forEach { (k, v) ->
                client.upsert("app_settings", JSONObject().apply {
                    put(keyCol, k)
                    put(valCol, v)
                }, onConflict = keyCol)
            }
        } else {
            val payload = JSONObject().apply {
                put("deposits_enabled", updated.depositsEnabled)
                put("withdrawals_enabled", updated.withdrawalsEnabled)
                put("min_deposit_paisa", updated.minDepositPaisa)
                put("max_deposit_paisa", updated.maxDepositPaisa)
                put("min_withdrawal_paisa", updated.minWithdrawalPaisa)
                put("max_withdrawal_paisa", updated.maxWithdrawalPaisa)
            }
            if (existing.length() > 0) {
                val id = existing.getJSONObject(0).optString("id")
                if (id.isNotBlank()) {
                    client.update("app_settings", "id=eq.$id", payload)
                    return
                }
            }
            client.insert("app_settings", payload)
        }
    }

    // endregion

    // region JSON Helpers

    private fun unwrapJsonObject(value: Any?): JSONObject? = when (value) {
        is JSONObject -> value
        is JSONArray -> if (value.length() > 0) value.optJSONObject(0) else null
        else -> null
    }

    private fun unwrapBoolean(value: Any?): Boolean = when (value) {
        is Boolean -> value
        is String -> value.toBooleanStrictOrNull() ?: false
        is JSONObject -> value.optBoolean("result", value.optBoolean("valid", value.optBoolean("has_pin", false)))
        is JSONArray -> if (value.length() > 0) unwrapBoolean(value.get(0)) else false
        else -> false
    }

    private fun parseProfile(o: JSONObject) = UserProfile(
        id = o.optString("id"),
        fullName = o.optString("full_name"),
        phoneLocal = o.optString("phone_local"),
        displayId = o.optString("display_id"),
        avatarKey = o.optString("avatar_key").takeIf { it.isNotBlank() && it != "null" },
        dateOfBirth = o.optString("date_of_birth").takeIf { it.isNotBlank() && it != "null" },
        whatsapp = o.optString("whatsapp").takeIf { it.isNotBlank() && it != "null" },
        telegram = o.optString("telegram").takeIf { it.isNotBlank() && it != "null" },
        facebook = o.optString("facebook").takeIf { it.isNotBlank() && it != "null" },
        createdAt = o.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
    )

    private fun parseDeposit(o: JSONObject) = DepositRecord(
        id = o.optString("id"),
        displayId = o.optString("display_id"),
        userId = o.optString("user_id"),
        amountPaisa = o.optLong("amount_paisa", 0L),
        paymentMethod = o.optString("payment_method", "cryptoeze"),
        status = o.optString("status", "pending"),
        cryptoezeOrderId = o.optString("cryptoeze_order_id").takeIf { it.isNotBlank() && it != "null" },
        gatewayReference = o.optString("gateway_reference").takeIf { it.isNotBlank() && it != "null" },
        createdAt = o.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
    )

    private fun parseWithdrawal(o: JSONObject) = WithdrawalRecord(
        id = o.optString("id"),
        displayId = o.optString("display_id"),
        userId = o.optString("user_id"),
        amountPaisa = o.optLong("amount_paisa", 0L),
        payoutWalletId = o.optString("payout_wallet_id"),
        status = o.optString("status", "pending"),
        notes = o.optString("notes").takeIf { it.isNotBlank() && it != "null" },
        createdAt = o.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
    )

    private fun parsePayoutWallet(o: JSONObject) = PayoutWallet(
        id = o.optString("id"),
        userId = o.optString("user_id"),
        provider = o.optString("provider", "easypaisa"),
        accountName = o.optString("account_name"),
        accountNumber = o.optString("account_number"),
        cnic = o.optString("cnic"),
        isActive = o.optBoolean("is_active", true)
    )

    private fun parseDeviceLogin(o: JSONObject) = DeviceLogin(
        id = o.optString("id"),
        userId = o.optString("user_id"),
        ipAddress = o.optString("ip_address").takeIf { it != "null" }.orEmpty(),
        locationCity = o.optString("location_city").takeIf { it != "null" }.orEmpty(),
        locationCountry = o.optString("location_country").takeIf { it != "null" }.orEmpty(),
        deviceInfo = o.optString("device_info").takeIf { it != "null" }.orEmpty(),
        sessionId = o.optString("session_id"),
        lastActive = o.optString("last_active").takeIf { it.isNotBlank() && it != "null" },
        isActive = o.optBoolean("is_active", true)
    )

    // endregion
}
