package com.example

import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateState
import com.example.services.UpdateService
import com.example.utils.AvatarHelper
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.utils.PasswordStrength
import com.example.utils.PasswordStrengthLevel
import org.junit.Assert.*
import org.junit.Test

class ZivoUtilsTest {

    @Test
    fun paisaToPkrFormattingAndParsing_isExact() {
        assertEquals("Rs 1,250.00", CurrencyUtils.formatPkr(125000L))
        assertEquals("Rs 500", CurrencyUtils.formatPkr(50000L, showDecimals = false))
        assertEquals(150000L, CurrencyUtils.pkrInputToPaisa("1500"))
        assertEquals(12345L, CurrencyUtils.pkrInputToPaisa("123.45"))
        assertEquals(100L, CurrencyUtils.pkrInputToPaisa("1"))
        assertNull(CurrencyUtils.pkrInputToPaisa("0"))
        assertNull(CurrencyUtils.pkrInputToPaisa("-50"))
        assertNull(CurrencyUtils.pkrInputToPaisa("abc"))
    }

    @Test
    fun signup10DigitVsPayoutWallet11Digit_areStrictlySeparated() {
        // Signup: +92 country code + 10 local digits starting with 3
        assertTrue(DateFormatter.isValidSignupLocal10("3001234567"))
        assertFalse(DateFormatter.isValidSignupLocal10("03001234567"))
        assertFalse(DateFormatter.isValidSignupLocal10("4001234567"))
        assertFalse(DateFormatter.isValidSignupLocal10("300123456"))

        // Payout wallets: 11 digits starting with 03
        assertTrue(DateFormatter.isValidPakistanMobile11("03001234567"))
        assertFalse(DateFormatter.isValidPakistanMobile11("3001234567"))
        assertFalse(DateFormatter.isValidPakistanMobile11("04001234567"))

        assertEquals("3001234567", DateFormatter.normalizePhoneLocal10("03001234567"))
        assertEquals("3001234567", DateFormatter.normalizePhoneLocal10("3001234567"))
        assertEquals("3001234567", DateFormatter.normalizePhoneLocal10("923001234567"))
    }

    @Test
    fun maskingAndDisplayIdFormatting_worksCorrectly() {
        assertEquals("35202-1234567-1", DateFormatter.formatCnic("3520212345671"))
        assertEquals("35202-•••••••-1", DateFormatter.maskCnic("3520212345671"))
        assertEquals("03•• •••4567", DateFormatter.maskPhoneNumber("03001234567"))
        assertEquals("20261127-00001-00099", DateFormatter.formatDisplayIdGrouped("202611270000100099"))
    }

    @Test
    fun passwordStrengthEvaluator_handlesAllLevels() {
        assertEquals(PasswordStrengthLevel.EMPTY, PasswordStrength.evaluate(""))
        assertEquals(PasswordStrengthLevel.WEAK, PasswordStrength.evaluate("12345"))
        assertEquals(PasswordStrengthLevel.WEAK, PasswordStrength.evaluate("abcdef"))
        assertEquals(PasswordStrengthLevel.FAIR, PasswordStrength.evaluate("Abcdef12"))
        assertEquals(PasswordStrengthLevel.STRONG, PasswordStrength.evaluate("ZivoSecure#2026"))
    }

    @Test
    fun updateService_detectsUpdatesAndRejectsUntrustedUrls() {
        val mandatorySettings = AppSettings(
            appMinVersion = "2.0.0",
            appLatestVersion = "2.1.0",
            apkDownloadUrl = "https://github.com/org/repo/releases/download/v2.1.0/zivo.apk"
        )
        assertTrue(UpdateService.checkForUpdate(mandatorySettings, "1.0.0") is AppUpdateState.Mandatory)

        val optionalSettings = AppSettings(
            appMinVersion = "1.0.0",
            appLatestVersion = "1.2.0",
            apkDownloadUrl = "https://zivo.us.ci/zivo.apk"
        )
        assertTrue(UpdateService.checkForUpdate(optionalSettings, "1.0.0") is AppUpdateState.Optional)
        assertTrue(UpdateService.checkForUpdate(optionalSettings, "1.2.0") is AppUpdateState.None)

        assertTrue(UpdateService.isTrustedUpdateUrl("https://github.com/org/repo/releases/latest/download/app.apk"))
        assertTrue(UpdateService.isTrustedUpdateUrl("https://objects.githubusercontent.com/abc/zivo.apk"))
        assertTrue(UpdateService.isTrustedUpdateUrl("https://zivo.us.ci/downloads/zivo.apk"))
        assertFalse(UpdateService.isTrustedUpdateUrl("http://zivo.us.ci/zivo.apk"))
        assertFalse(UpdateService.isTrustedUpdateUrl("https://evil.example.com/zivo.apk"))
        assertFalse(UpdateService.isTrustedUpdateUrl("http://127.0.0.1/zivo.apk"))
    }

    @Test
    fun avatarPathNormalization_worksCorrectly() {
        assertNull(AvatarHelper.normalizeObjectPath(null))
        assertNull(AvatarHelper.normalizeObjectPath("preset:crown"))
        assertEquals("uid-1/avatar.jpg", AvatarHelper.normalizeObjectPath("zivi-avatars/uid-1/avatar.jpg"))
        assertEquals("uid-1/avatar.jpg", AvatarHelper.normalizeObjectPath("/uid-1/avatar.jpg"))
    }
}
