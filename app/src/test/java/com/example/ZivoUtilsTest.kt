package com.example

import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateState
import com.example.services.UpdateService
import com.example.utils.AvatarHelper
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import org.junit.Assert.*
import org.junit.Test

class ZivoUtilsTest {

    @Test
    fun paisaToPkrFormatting_worksCorrectly() {
        assertEquals("Rs 1,250.00", CurrencyUtils.formatPkr(125000L))
        assertEquals("Rs 500", CurrencyUtils.formatPkr(50000L, showDecimals = false))
        assertEquals(150000L, CurrencyUtils.pkrInputToPaisa("1500"))
        assertNull(CurrencyUtils.pkrInputToPaisa("-50"))
    }

    @Test
    fun pakistanPhoneAndCnicFormatting_worksCorrectly() {
        assertTrue(DateFormatter.isValidPakistanMobile11("03001234567"))
        assertFalse(DateFormatter.isValidPakistanMobile11("04001234567"))
        assertEquals("3001234567", DateFormatter.normalizePhoneLocal10("03001234567"))
        assertEquals("35202-1234567-1", DateFormatter.formatCnic("3520212345671"))
        assertEquals("20261127-00001-00099", DateFormatter.formatDisplayIdGrouped("202611270000100099"))
    }

    @Test
    fun updateService_detectsMandatoryAndOptionalUpdates() {
        val mandatorySettings = AppSettings(
            appMinVersion = "2.0.0",
            appLatestVersion = "2.1.0",
            apkDownloadUrl = "https://zivo.us.ci/zivo.apk"
        )
        assertTrue(UpdateService.checkForUpdate(mandatorySettings, "1.0.0") is AppUpdateState.Mandatory)

        val optionalSettings = AppSettings(
            appMinVersion = "1.0.0",
            appLatestVersion = "1.2.0",
            apkDownloadUrl = "https://zivo.us.ci/zivo.apk"
        )
        assertTrue(UpdateService.checkForUpdate(optionalSettings, "1.0.0") is AppUpdateState.Optional)

        assertTrue(UpdateService.checkForUpdate(optionalSettings, "1.2.0") is AppUpdateState.None)
    }

    @Test
    fun avatarPathNormalization_worksCorrectly() {
        assertNull(AvatarHelper.normalizeObjectPath(null))
        assertNull(AvatarHelper.normalizeObjectPath("preset:crown"))
        assertEquals("uid-1/avatar.jpg", AvatarHelper.normalizeObjectPath("zivi-avatars/uid-1/avatar.jpg"))
        assertEquals("uid-1/avatar.jpg", AvatarHelper.normalizeObjectPath("/uid-1/avatar.jpg"))
    }
}
