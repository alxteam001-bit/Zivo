package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.*
import com.example.ui.screens.account.*
import com.example.ui.screens.admin.AdminScreen
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.screens.auth.OtpVerifyScreen
import com.example.ui.screens.auth.SignupScreen
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.deposit.DepositScreen
import com.example.ui.screens.plans.PlansScreen
import com.example.ui.screens.records.RecordFilter
import com.example.ui.screens.records.RecordsScreen
import com.example.ui.screens.withdrawal.WithdrawalScreen
import com.example.ui.theme.*
import com.example.viewmodel.ZivoViewModel
import kotlinx.coroutines.launch

object ZivoRoutes {
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val OTP_VERIFY = "otp_verify"
    const val TAB_DASHBOARD = "dashboard"
    const val TAB_PLANS = "plans"
    const val TAB_REFERRALS = "referrals"
    const val TAB_ACCOUNT = "account"
    const val DEPOSIT = "deposit"
    const val WITHDRAW = "withdraw"
    const val RECORDS = "records"
    const val SECURITY = "security"
    const val SECURITY_PASSWORD = "security_password"
    const val SECURITY_PIN = "security_pin"
    const val SECURITY_TOTP = "security_totp"
    const val DEVICES = "devices"
    const val ADMIN = "admin"
}

@Composable
fun ZivoAppRoot(viewModel: ZivoViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val showCopied: (String) -> Unit = { msg ->
        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
    }
    var recordsInitialFilter by remember { mutableStateOf(RecordFilter.ALL) }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        val msg = uiState.errorMessage ?: uiState.successMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    if (uiState.isBootstrapping) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZivoLogoMark(88)
                Spacer(Modifier.height(16.dp))
                Text("zivo", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(18.dp))
                CircularProgressIndicator(color = AccentViolet)
            }
        }
    } else if (!uiState.isAuthenticated) {
        val authNav = rememberNavController()
        LaunchedEffect(uiState.pendingOtpEmail) {
            if (!uiState.pendingOtpEmail.isNullOrBlank()) {
                authNav.navigate(ZivoRoutes.OTP_VERIFY) { launchSingleTop = true }
            }
        }
        LaunchedEffect(uiState.referralCodeFromLink) {
            if (!uiState.referralCodeFromLink.isNullOrBlank()) {
                authNav.navigate(ZivoRoutes.SIGNUP) { launchSingleTop = true }
            }
        }
        NavHost(navController = authNav, startDestination = ZivoRoutes.LOGIN) {
            composable(ZivoRoutes.LOGIN) {
                LoginScreen(
                    initialEmail = uiState.savedEmail,
                    initialRememberMe = uiState.rememberMe,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    successMessage = uiState.successMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onLogin = viewModel::login,
                    onNavigateToSignup = { authNav.navigate(ZivoRoutes.SIGNUP) }
                )
            }
            composable(ZivoRoutes.SIGNUP) {
                SignupScreen(
                    initialReferralCode = uiState.referralCodeFromLink,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onSignup = viewModel::signUp,
                    onNavigateToLogin = { authNav.popBackStack() }
                )
            }
            composable(ZivoRoutes.OTP_VERIFY) {
                OtpVerifyScreen(
                    email = uiState.pendingOtpEmail.orEmpty(),
                    cooldownSeconds = uiState.otpResendCooldownSeconds,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    successMessage = uiState.successMessage,
                    onDismissMessage = viewModel::clearMessages,
                    onVerifyOtp = viewModel::verifyOtp,
                    onResendOtp = viewModel::resendOtp,
                    onBack = {
                        viewModel.clearPendingOtp()
                        authNav.popBackStack()
                    }
                )
            }
        }
    } else if (uiState.isAdmin) {
        // Strict Role Segregation: Admin accounts land strictly in Admin Navigation (no user wallet/PIN/deposit/withdraw routes)
        val adminNav = rememberNavController()
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(navController = adminNav, startDestination = ZivoRoutes.ADMIN) {
                    composable(ZivoRoutes.ADMIN) {
                        AdminScreen(
                            uiState = uiState,
                            onLoadAdmin = viewModel::loadAdminData,
                            onReviewWithdrawal = viewModel::reviewWithdrawal,
                            onSavePlan = viewModel::saveAdminPlan,
                            onSaveSettings = viewModel::updateAdminSettings,
                            onOpenPassword = { adminNav.navigate(ZivoRoutes.SECURITY_PASSWORD) },
                            onOpenTotp = { adminNav.navigate(ZivoRoutes.SECURITY_TOTP) },
                            onOpenDevices = { adminNav.navigate(ZivoRoutes.DEVICES) },
                            onLogout = viewModel::logout
                        )
                    }
                    composable(ZivoRoutes.SECURITY_PASSWORD) {
                        SecurityPasswordScreen(
                            uiState = uiState,
                            onBack = { adminNav.popBackStack() },
                            onVerifyTotpAction = viewModel::verifyTotpForSensitiveAction,
                            onChangePassword = viewModel::changePassword
                        )
                    }
                    composable(ZivoRoutes.SECURITY_TOTP) {
                        SecurityTotpScreen(
                            uiState = uiState,
                            onBack = { adminNav.popBackStack() },
                            onLoadSecurity = viewModel::loadSecurityDetails,
                            onEnrollTotp = viewModel::enrollTotp,
                            onVerifyTotp = viewModel::verifyTotp,
                            onVerifyTotpAction = viewModel::verifyTotpForSensitiveAction,
                            onRemoveMfaFactor = viewModel::removeMfaFactor,
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.DEVICES) {
                        DevicesScreen(
                            uiState = uiState,
                            onBack = { adminNav.popBackStack() },
                            onLoadDevices = viewModel::loadSecurityDetails,
                            onRevokeSession = viewModel::revokeDeviceSession,
                            onLocalLogout = viewModel::logout
                        )
                    }
                }
            }
        }
    } else {
        // Regular User Navigation: Dashboard, Plans, Referrals, My Account
        val mainNav = rememberNavController()
        val backStackEntry by mainNav.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val tabRoutes = setOf(
            ZivoRoutes.TAB_DASHBOARD,
            ZivoRoutes.TAB_PLANS,
            ZivoRoutes.TAB_REFERRALS,
            ZivoRoutes.TAB_ACCOUNT
        )

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (currentRoute in tabRoutes) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 8.dp
                    ) {
                        val tabs = listOf(
                            Triple(ZivoRoutes.TAB_DASHBOARD, "Dashboard", Icons.Filled.Home to Icons.Outlined.Home),
                            Triple(ZivoRoutes.TAB_PLANS, "Plans", Icons.Filled.WorkspacePremium to Icons.Outlined.WorkspacePremium),
                            Triple(ZivoRoutes.TAB_REFERRALS, "Referrals", Icons.Filled.CardGiftcard to Icons.Outlined.CardGiftcard),
                            Triple(ZivoRoutes.TAB_ACCOUNT, "My Account", Icons.Filled.Person to Icons.Outlined.Person)
                        )
                        tabs.forEach { (route, label, icons) ->
                            val selected = currentRoute == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    mainNav.navigate(route) {
                                        popUpTo(mainNav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = AccentViolet,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_$route")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(navController = mainNav, startDestination = ZivoRoutes.TAB_DASHBOARD) {
                    composable(ZivoRoutes.TAB_DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshDashboardData() },
                            onToggleBalance = viewModel::toggleBalanceVisibility,
                            onNavigateDeposit = { mainNav.navigate(ZivoRoutes.DEPOSIT) },
                            onNavigateWithdraw = { mainNav.navigate(ZivoRoutes.WITHDRAW) },
                            onNavigatePlans = { mainNav.navigate(ZivoRoutes.TAB_PLANS) },
                            onNavigateRecords = {
                                recordsInitialFilter = RecordFilter.ALL
                                mainNav.navigate(ZivoRoutes.RECORDS)
                            },
                            onNavigateAccount = {
                                mainNav.navigate(ZivoRoutes.TAB_ACCOUNT) {
                                    popUpTo(mainNav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onMarkNotificationsRead = viewModel::markNotificationsRead
                        )
                    }
                    composable(ZivoRoutes.TAB_PLANS) {
                        PlansScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshDashboardData() },
                            onPurchasePlan = viewModel::purchasePlan
                        )
                    }
                    composable(ZivoRoutes.TAB_REFERRALS) {
                        InviteScreen(
                            uiState = uiState,
                            onBack = null,
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.TAB_ACCOUNT) {
                        AccountHubScreen(
                            uiState = uiState,
                            onCopyMessage = showCopied,
                            onRefreshAvatar = viewModel::refreshAvatarSignedUrl,
                            onSelectPresetAvatar = viewModel::selectAvatarPreset,
                            onToggleBalance = viewModel::toggleBalanceVisibility,
                            onOpenDeposit = { mainNav.navigate(ZivoRoutes.DEPOSIT) },
                            onOpenWithdraw = { mainNav.navigate(ZivoRoutes.WITHDRAW) },
                            onUpdateProfile = viewModel::updateProfile,
                            onOpenRecords = {
                                recordsInitialFilter = RecordFilter.ALL
                                mainNav.navigate(ZivoRoutes.RECORDS)
                            },
                            onOpenInvite = {
                                mainNav.navigate(ZivoRoutes.TAB_REFERRALS) {
                                    popUpTo(mainNav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSecurity = { mainNav.navigate(ZivoRoutes.SECURITY) },
                            onOpenDevices = { mainNav.navigate(ZivoRoutes.DEVICES) },
                            onLogout = viewModel::logout
                        )
                    }
                    composable(ZivoRoutes.DEPOSIT) {
                        DepositScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onOpenDepositHistory = {
                                recordsInitialFilter = RecordFilter.DEPOSITS
                                mainNav.navigate(ZivoRoutes.RECORDS)
                            },
                            onBeginDeposit = viewModel::beginDeposit,
                            onCheckStatusNow = viewModel::checkPendingDepositOnResume,
                            onClearActiveDeposit = viewModel::clearActiveDeposit,
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.WITHDRAW) {
                        WithdrawalScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onOpenWithdrawalHistory = {
                                recordsInitialFilter = RecordFilter.WITHDRAWALS
                                mainNav.navigate(ZivoRoutes.RECORDS)
                            },
                            onSaveWallet = viewModel::savePayoutWallet,
                            onSubmitWithdrawal = viewModel::submitWithdrawal
                        )
                    }
                    composable(ZivoRoutes.RECORDS) {
                        RecordsScreen(
                            uiState = uiState,
                            initialFilter = recordsInitialFilter,
                            onBack = { mainNav.popBackStack() },
                            onRefresh = { viewModel.refreshDashboardData() },
                            onShowMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.SECURITY) {
                        SecurityHubScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadSecurity = viewModel::loadSecurityDetails,
                            onOpenPasswordScreen = { mainNav.navigate(ZivoRoutes.SECURITY_PASSWORD) },
                            onOpenPinScreen = { mainNav.navigate(ZivoRoutes.SECURITY_PIN) },
                            onOpenTotpScreen = { mainNav.navigate(ZivoRoutes.SECURITY_TOTP) }
                        )
                    }
                    composable(ZivoRoutes.SECURITY_PASSWORD) {
                        SecurityPasswordScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onVerifyTotpAction = viewModel::verifyTotpForSensitiveAction,
                            onChangePassword = viewModel::changePassword
                        )
                    }
                    composable(ZivoRoutes.SECURITY_PIN) {
                        SecurityPinScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onVerifyTotpAction = viewModel::verifyTotpForSensitiveAction,
                            onResetPin = viewModel::resetWithdrawalPin
                        )
                    }
                    composable(ZivoRoutes.SECURITY_TOTP) {
                        SecurityTotpScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadSecurity = viewModel::loadSecurityDetails,
                            onEnrollTotp = viewModel::enrollTotp,
                            onVerifyTotp = viewModel::verifyTotp,
                            onVerifyTotpAction = viewModel::verifyTotpForSensitiveAction,
                            onRemoveMfaFactor = viewModel::removeMfaFactor,
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.DEVICES) {
                        DevicesScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadDevices = viewModel::loadSecurityDetails,
                            onRevokeSession = viewModel::revokeDeviceSession,
                            onLocalLogout = viewModel::logout
                        )
                    }
                }
            }
        }

        if (uiState.needsPinSetup) {
            FirstTimePinSetupDialog(
                isLoading = uiState.isLoading,
                errorMessage = uiState.errorMessage,
                onSetPin = viewModel::completeFirstTimePinSetup
            )
        }

        if (uiState.showPinCelebration) {
            PinCelebrationOverlay(onContinue = viewModel::dismissPinCelebration)
        }
    }

    UpdateModal(
        updateState = uiState.updateState,
        downloadState = uiState.apkDownloadState,
        dismissed = uiState.updateDismissed,
        onStartDownload = viewModel::startApkUpdateDownload,
        onCancelDownload = viewModel::cancelApkUpdateDownload,
        onDismiss = viewModel::dismissOptionalUpdate
    )
}
