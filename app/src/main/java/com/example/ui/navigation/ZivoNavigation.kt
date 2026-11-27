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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.*
import com.example.ui.screens.account.AccountHubScreen
import com.example.ui.screens.account.DevicesScreen
import com.example.ui.screens.account.InviteScreen
import com.example.ui.screens.account.SecurityScreen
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
    const val TAB_RECORDS = "records"
    const val TAB_ACCOUNT = "account"
    const val DEPOSIT = "deposit"
    const val WITHDRAW = "withdraw"
    const val INVITE = "invite"
    const val SECURITY = "security"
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
                .background(DeepSpaceNavy),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZivoLogoMark(88)
                Spacer(Modifier.height(16.dp))
                Text("zivo", style = MaterialTheme.typography.displayLarge, color = TextPrimary)
                Spacer(Modifier.height(18.dp))
                CircularProgressIndicator(color = AccentVioletLight)
            }
        }
    } else if (!uiState.isAuthenticated) {
        val authNav = rememberNavController()
        LaunchedEffect(uiState.pendingOtpEmail) {
            if (!uiState.pendingOtpEmail.isNullOrBlank()) {
                authNav.navigate(ZivoRoutes.OTP_VERIFY) { launchSingleTop = true }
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
    } else {
        val mainNav = rememberNavController()
        val backStackEntry by mainNav.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val tabRoutes = setOf(
            ZivoRoutes.TAB_DASHBOARD,
            ZivoRoutes.TAB_PLANS,
            ZivoRoutes.TAB_RECORDS,
            ZivoRoutes.TAB_ACCOUNT
        )

        Scaffold(
            containerColor = DeepSpaceNavy,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (currentRoute in tabRoutes) {
                    NavigationBar(
                        containerColor = DarkCardNavy,
                        contentColor = TextPrimary,
                        tonalElevation = 8.dp
                    ) {
                        val tabs = listOf(
                            Triple(ZivoRoutes.TAB_DASHBOARD, "Home", Icons.Filled.Home to Icons.Outlined.Home),
                            Triple(ZivoRoutes.TAB_PLANS, "Plans", Icons.Filled.WorkspacePremium to Icons.Outlined.WorkspacePremium),
                            Triple(ZivoRoutes.TAB_RECORDS, "Records", Icons.Filled.ReceiptLong to Icons.Outlined.ReceiptLong),
                            Triple(ZivoRoutes.TAB_ACCOUNT, "Account", Icons.Filled.Person to Icons.Outlined.Person)
                        )
                        tabs.forEach { (route, label, icons) ->
                            val selected = currentRoute == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (route == ZivoRoutes.TAB_RECORDS) {
                                        recordsInitialFilter = RecordFilter.ALL
                                    }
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
                                    selectedIconColor = TextPrimary,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = AccentViolet,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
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
                                mainNav.navigate(ZivoRoutes.TAB_RECORDS)
                            },
                            onNavigateAccount = {
                                mainNav.navigate(ZivoRoutes.TAB_ACCOUNT) {
                                    popUpTo(mainNav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateAdmin = { mainNav.navigate(ZivoRoutes.ADMIN) },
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
                    composable(ZivoRoutes.TAB_RECORDS) {
                        RecordsScreen(
                            uiState = uiState,
                            initialFilter = recordsInitialFilter,
                            onRefresh = { viewModel.refreshDashboardData() },
                            onShowMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.TAB_ACCOUNT) {
                        AccountHubScreen(
                            uiState = uiState,
                            onCopyMessage = showCopied,
                            onRefreshAvatar = viewModel::refreshAvatarSignedUrl,
                            onSelectPresetAvatar = viewModel::selectAvatarPreset,
                            onUploadAvatar = viewModel::uploadAvatar,
                            onUpdateProfile = viewModel::updateProfile,
                            onOpenInvite = { mainNav.navigate(ZivoRoutes.INVITE) },
                            onOpenSecurity = { mainNav.navigate(ZivoRoutes.SECURITY) },
                            onOpenDevices = { mainNav.navigate(ZivoRoutes.DEVICES) },
                            onOpenAdmin = { mainNav.navigate(ZivoRoutes.ADMIN) },
                            onLogout = viewModel::logout
                        )
                    }
                    composable(ZivoRoutes.DEPOSIT) {
                        DepositScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onBeginDeposit = viewModel::beginDeposit,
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
                                mainNav.navigate(ZivoRoutes.TAB_RECORDS)
                            },
                            onSaveWallet = viewModel::savePayoutWallet,
                            onSubmitWithdrawal = viewModel::submitWithdrawal
                        )
                    }
                    composable(ZivoRoutes.INVITE) {
                        InviteScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.SECURITY) {
                        SecurityScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadSecurity = viewModel::loadSecurityDetails,
                            onChangePassword = viewModel::changePassword,
                            onResetPin = viewModel::resetWithdrawalPin,
                            onEnrollTotp = viewModel::enrollTotp,
                            onVerifyTotp = viewModel::verifyTotp,
                            onRemoveMfaFactor = viewModel::removeMfaFactor,
                            onCopyMessage = showCopied
                        )
                    }
                    composable(ZivoRoutes.DEVICES) {
                        DevicesScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadDevices = viewModel::loadSecurityDetails,
                            onRevokeSession = viewModel::revokeDeviceSession
                        )
                    }
                    composable(ZivoRoutes.ADMIN) {
                        AdminScreen(
                            uiState = uiState,
                            onBack = { mainNav.popBackStack() },
                            onLoadAdmin = viewModel::loadAdminData,
                            onReviewWithdrawal = viewModel::reviewWithdrawal,
                            onSaveSettings = viewModel::updateAdminSettings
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
        dismissed = uiState.updateDismissed,
        onDismiss = viewModel::dismissOptionalUpdate
    )
}
