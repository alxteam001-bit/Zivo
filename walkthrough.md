# Security Summary

This document summarizes the security audit and remediation performed on the native Android (`zivo`) application in this repository.

1. **Token Storage & Session Hygiene (`SessionPreferences.kt`, `ZivoRepository.kt`)**:
   - Replaced plaintext `DataStore` auth token storage with **AndroidKeyStore AES-256-GCM** encrypted token storage (`enc_access_token`, `enc_refresh_token`).
   - Removed any password persistence (only email is remembered when "Remember Me" is enabled).
   - Validated restored sessions against `/auth/v1/user` on startup and app resume; automatically clears local state if the session is expired or revoked.
2. **Device Login Integrity (`ZivoRepository.kt`, `SupabaseClient.kt`)**:
   - Stopped forging client-side random `session_id` UUIDs in `device_logins`; `session_id` is parsed strictly from the verified JWT payload.
3. **Role Segregation & Admin Isolation (`ZivoViewModel.kt`, `ZivoNavigation.kt`)**:
   - Separated Admin and Regular User navigation graphs. Admin accounts route exclusively to `AdminScreen` and admin security routes (`SecurityPasswordScreen`, `SecurityTotpScreen`, `DevicesScreen`) and are excluded from user wallet/PIN setup flows (`needsPinSetup` gated on `!isAdmin`).
4. **Sensitive Data Minimization (`RecordsScreen.kt`, `ZivoNotificationHelper.kt`, `WithdrawalScreen.kt`)**:
   - Removed `gatewayReference`, `cryptoezeOrderId`, and raw database UUIDs (`id`, `refereeId`) from user-facing `RecordsScreen`; restricted gateway details to `AdminDepositsTab`.
   - Configured system notifications with `VISIBILITY_PRIVATE` and a generic `publicVersion` so account balances, CNICs, and wallet numbers never appear on lock screens.
   - Added a Show/Hide masked toggle on payout wallet phone numbers and CNICs, and blocked withdrawals on legacy wallets missing a valid 13-digit CNIC until edited.
5. **Network, Checkout & APK Update Hardening (`AndroidManifest.xml`, `SupabaseClient.kt`, `UpdateService.kt`, `ApkUpdateDownloader.kt`, `.github/workflows/build-apk.yml`)**:
   - Disabled `android:allowBackup` and `android:usesCleartextTraffic`; configured debug-only `BASIC` HTTP logging (`BuildConfig.DEBUG`) so tokens/bodies are never logged in release builds.
   - Replaced in-app checkout `WebView` with HTTPS-validated Chrome Custom Tab launch (`isApprovedCheckoutUrl`), `Idempotency-Key` headers on deposit/withdrawal/plan RPCs, and single-flight guards.
   - Enforced trusted HTTPS update hosts, SHA-256 checksum verification, `GET_SIGNING_CERTIFICATES` key matching, and anti-downgrade version code checks before launching user-consented `FileProvider` APK installation.
   - Updated `.github/workflows/build-apk.yml` to prefer permanent GitHub release signing secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS`), and when absent, generate a runtime masked random PKCS12 keystore (`openssl rand` + `keytool`) with explicit CI warnings and `apksigner` verification before cleaning up the keystore. Note: ephemeral keys do not preserve upgrade signatures across builds or resolve Google Play Protect warnings (which require consistent upload signing and Google Play / developer registration).
6. **TOTP Assurance (`SupabaseClient.kt`, `SecurityScreens.kt`)**:
   - Upgraded `verifyTotpFactor` to persist AAL2 tokens returned by `/auth/v1/factors/{id}/verify` and added a TOTP verification prompt before password changes, PIN resets, or disabling 2FA when a verified TOTP factor is active.

## PoC Verification

| Check | Scope | Result | Evidence |
| --- | --- | --- | --- |
| Exact PKR -> Paisa BigDecimal conversion | `CurrencyUtils.pkrInputToPaisa` | Verified via unit test | `ZivoUtilsTest.paisaToPkrFormattingAndParsing_isExact` |
| Signup 10-digit (`+92`) vs Payout 11-digit (`03`) separation | `DateFormatter.isValidSignupLocal10`, `isValidPakistanMobile11` | Verified via unit test | `ZivoUtilsTest.signup10DigitVsPayoutWallet11Digit_areStrictlySeparated` |
| Masking of payout phone/CNIC & Display ID grouping | `DateFormatter.maskCnic`, `maskPhoneNumber` | Verified via unit test | `ZivoUtilsTest.maskingAndDisplayIdFormatting_worksCorrectly` |
| Password strength scoring without forced special-char block | `PasswordStrength.evaluate` | Verified via unit test | `ZivoUtilsTest.passwordStrengthEvaluator_handlesAllLevels` |
| Trusted update host whitelist & HTTP/localhost rejection | `UpdateService.isTrustedUpdateUrl`, `checkForUpdate` | Verified via unit test | `ZivoUtilsTest.updateService_detectsUpdatesAndRejectsUntrustedUrls` |
| Android compilation & Release/Debug resource integrity | All Kotlin/Compose/Manifest/XML files | Verified via `compile_applet` | Gradle build verification after final edit |
