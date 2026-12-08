package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.TaskEntity
import com.example.data.model.AdminRole
import com.example.data.model.ThemeMode
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PrimaryTab
import com.example.ui.viewmodel.SubScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val app = application as EarnIraqApplication
        setContent {
            val vm: MainViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        MainViewModel(
                            repo = app.repository,
                            adminRepo = app.adminRepository,
                            sessionManager = app.sessionManager,
                            networkMonitor = app.networkMonitor,
                            deviceFingerprintHash = app.deviceFingerprintHash
                        )
                    }
                }
            )
            EarnIraqRoot(vm = vm, activity = this)
        }
    }
}

@Composable
private fun EarnIraqRoot(vm: MainViewModel, activity: ComponentActivity) {
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    LaunchedEffect(useDark) {
        activity.enableEdgeToEdge(
            statusBarStyle = if (useDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (useDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        )
    }

    EarnIraqAppTheme(themeMode = themeMode) {
        val isBootstrapping by vm.isBootstrapping.collectAsStateWithLifecycle()
        val activeUserId by vm.activeUserId.collectAsStateWithLifecycle()
        val session by vm.sessionData.collectAsStateWithLifecycle()
        val adminData by vm.adminData.collectAsStateWithLifecycle()
        val settings by vm.settings.collectAsStateWithLifecycle()
        val activeAdminCount by vm.activeAdminCount.collectAsStateWithLifecycle()
        val isAdminUnlocked by vm.isAdminUnlocked.collectAsStateWithLifecycle()
        val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
        val subScreen by vm.subScreen.collectAsStateWithLifecycle()
        val isBusy by vm.isBusy.collectAsStateWithLifecycle()
        val isOnline by vm.isOnline.collectAsStateWithLifecycle()
        val feedback by vm.feedback.collectAsStateWithLifecycle()
        val verifyCode by vm.lastIssuedVerificationCode.collectAsStateWithLifecycle()

        var showSplash by remember { mutableStateOf(true) }
        var pendingTaskForTasksTab by remember { mutableStateOf<TaskEntity?>(null) }
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(Unit) {
            delay(850L)
            showSplash = false
        }

        LaunchedEffect(feedback) {
            feedback?.let { banner ->
                snackbarHostState.showSnackbar(
                    message = banner.message,
                    duration = SnackbarDuration.Short
                )
                vm.clearFeedback()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isBootstrapping || showSplash) {
                SplashScreenView()
            } else if (activeUserId.isNullOrBlank()) {
                AuthScreen(
                    isBusy = isBusy,
                    onLogin = vm::login,
                    onRegister = vm::register,
                    onLookupQuestion = vm::lookupSecurityQuestion,
                    onResetPassword = vm::resetPassword,
                    onToggleTheme = vm::cycleThemeMode
                )
            } else {
                // Handle back button when on non-home tab
                BackHandler(enabled = selectedTab != PrimaryTab.HOME && subScreen == SubScreen.None) {
                    vm.selectTab(PrimaryTab.HOME)
                }

                // Sub-screens take full screen with explicit BackHandler inside each
                when (subScreen) {
                    SubScreen.Notifications -> {
                        NotificationsScreen(
                            notifications = session.notifications,
                            fcmConfigured = settings.fcmConfigured,
                            onMarkRead = vm::markNotificationRead,
                            onMarkAllRead = vm::markAllNotificationsRead,
                            onBack = { vm.openSubScreen(SubScreen.None) }
                        )
                    }

                    SubScreen.Referrals -> {
                        ReferralsScreen(
                            referralCode = session.user?.referralCode.orEmpty(),
                            referrals = session.referrals,
                            settings = settings,
                            onCopied = { vm.showMessage(it) },
                            onBack = { vm.openSubScreen(SubScreen.None) }
                        )
                    }

                    SubScreen.Transparency -> {
                        TransparencyScreen(
                            settings = settings,
                            onBack = { vm.openSubScreen(SubScreen.None) }
                        )
                    }

                    SubScreen.AdminPanel -> {
                        val adminEntity = session.adminEntity
                        if (adminEntity != null && isAdminUnlocked) {
                            AdminScreen(
                                currentAdminId = activeUserId.orEmpty(),
                                adminRole = AdminRole.fromRaw(adminEntity.role),
                                data = adminData,
                                settings = settings,
                                isBusy = isBusy,
                                onRefreshReport = vm::refreshAdminReport,
                                onUpdateUserStatus = vm::adminUpdateUserStatus,
                                onToggleVerified = vm::adminToggleVerified,
                                onGrantOrRevokeAdmin = vm::adminGrantOrRevoke,
                                onAdjustPoints = vm::adminAdjustPoints,
                                onSaveTask = vm::adminSaveTask,
                                onDeleteTask = vm::adminDeleteTask,
                                onReviewCompletion = vm::adminReviewCompletion,
                                onSaveReward = vm::adminSaveReward,
                                onDeleteReward = vm::adminDeleteReward,
                                onUpdateRedemption = vm::adminUpdateRedemption,
                                onModerateReferral = vm::adminModerateReferral,
                                onSendNotification = vm::adminSendNotification,
                                onUpdateSetting = vm::adminUpdateSetting,
                                onLockAdmin = vm::lockAdmin,
                                onBack = { vm.openSubScreen(SubScreen.None) }
                            )
                        } else {
                            LaunchedEffect(Unit) { vm.openSubScreen(SubScreen.None) }
                        }
                    }

                    SubScreen.None -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 680.dp
                            Scaffold(
                                contentWindowInsets = WindowInsets.safeDrawing,
                                containerColor = MaterialTheme.colorScheme.background,
                                bottomBar = {
                                    if (!useRail) {
                                        EarnIraqBottomBar(
                                            selected = selectedTab,
                                            onSelect = vm::selectTab
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useRail) {
                                        EarnIraqNavRail(
                                            selected = selectedTab,
                                            onSelect = vm::selectTab
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AnimatedVisibility(
                                            visible = !isOnline,
                                            enter = fadeIn(),
                                            exit = fadeOut()
                                        ) {
                                            Surface(
                                                color = EarnIraqTheme.extended.warningContainer,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(Icons.Filled.WifiOff, null, tint = EarnIraqTheme.extended.warning, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = stringResource(R.string.offline_banner),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .widthIn(max = 760.dp)
                                        ) {
                                            when (selectedTab) {
                                                PrimaryTab.HOME -> HomeScreen(
                                                    data = session,
                                                    settings = settings,
                                                    isBusy = isBusy,
                                                    onClaimDailyBonus = vm::claimDailyBonus,
                                                    onOpenWallet = { vm.selectTab(PrimaryTab.WALLET) },
                                                    onOpenRedeem = { vm.selectTab(PrimaryTab.REDEEM) },
                                                    onOpenTasks = { vm.selectTab(PrimaryTab.TASKS) },
                                                    onOpenNotifications = { vm.openSubScreen(SubScreen.Notifications) },
                                                    onOpenReferrals = { vm.openSubScreen(SubScreen.Referrals) },
                                                    onOpenProfile = { vm.selectTab(PrimaryTab.PROFILE) },
                                                    onToggleTheme = vm::cycleThemeMode,
                                                    onSelectTask = { task ->
                                                        pendingTaskForTasksTab = task
                                                        vm.selectTab(PrimaryTab.TASKS)
                                                    }
                                                )

                                                PrimaryTab.TASKS -> TasksScreen(
                                                    tasks = session.tasks,
                                                    completions = session.completions,
                                                    settings = settings,
                                                    isBusy = isBusy,
                                                    initialSelectedTask = pendingTaskForTasksTab,
                                                    onConsumeInitialTask = { pendingTaskForTasksTab = null },
                                                    onSubmitTask = vm::submitTask,
                                                    onOpenReferrals = { vm.openSubScreen(SubScreen.Referrals) }
                                                )

                                                PrimaryTab.WALLET -> WalletScreen(
                                                    wallet = session.wallet,
                                                    transactions = session.transactions,
                                                    redemptions = session.redemptions,
                                                    settings = settings,
                                                    onOpenRedeem = { vm.selectTab(PrimaryTab.REDEEM) }
                                                )

                                                PrimaryTab.REDEEM -> RedeemScreen(
                                                    availablePoints = session.wallet?.availablePoints ?: 0L,
                                                    defaultPhone = session.user?.phoneNumber,
                                                    rewards = session.rewards,
                                                    recentRedemptions = session.redemptions,
                                                    settings = settings,
                                                    isBusy = isBusy,
                                                    onSubmitRedemption = vm::submitRedemption
                                                )

                                                PrimaryTab.PROFILE -> ProfileScreen(
                                                    user = session.user,
                                                    adminEntity = session.adminEntity,
                                                    activeAdminCount = activeAdminCount,
                                                    isAdminUnlocked = isAdminUnlocked,
                                                    lastVerificationCode = verifyCode,
                                                    themeMode = themeMode,
                                                    isBusy = isBusy,
                                                    onSetThemeMode = vm::setThemeMode,
                                                    onUpdateProfile = vm::updateProfile,
                                                    onChangePassword = vm::changePassword,
                                                    onRequestVerifyCode = vm::requestVerificationCode,
                                                    onVerifyAccount = vm::verifyAccount,
                                                    onOpenReferrals = { vm.openSubScreen(SubScreen.Referrals) },
                                                    onOpenNotifications = { vm.openSubScreen(SubScreen.Notifications) },
                                                    onOpenTransparency = { vm.openSubScreen(SubScreen.Transparency) },
                                                    onClaimInitialAdmin = vm::claimInitialAdmin,
                                                    onUnlockAdmin = vm::unlockAdmin,
                                                    onOpenAdminPanel = { vm.openSubScreen(SubScreen.AdminPanel) },
                                                    onLogout = vm::logout
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Snackbar respecting navigation bar safe area
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (activeUserId != null && subScreen == SubScreen.None) 84.dp else 16.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                val isErr = feedback?.isError == true
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (isErr) DangerRed else NavyElevated,
                    contentColor = Color.White
                )
            }
        }
    }
}

@Composable
private fun SplashScreenView() {
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (started) 1f else 0.82f, tween(550), label = "splash_scale")
    val alpha by animateFloatAsState(if (started) 1f else 0f, tween(550), label = "splash_alpha")

    LaunchedEffect(Unit) { started = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(NavyVoid, NavyDeep, Color(0xFF261257)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
        ) {
            Image(
                painter = painterResource(R.drawable.img_app_icon_fg_1796730653442),
                contentDescription = stringResource(R.string.cd_app_logo),
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(28.dp)),
                contentScale = ContentScale.Crop
            )
            Text(
                text = "Earn Iraq",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = GoldBright
            )
            Text(
                text = "اربح رصيدك بموثوقية وشفافية",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
private fun EarnIraqBottomBar(selected: PrimaryTab, onSelect: (PrimaryTab) -> Unit) {
    val ext = EarnIraqTheme.extended
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        PrimaryTab.entries.forEach { tab ->
            val isSel = selected == tab
            NavigationBarItem(
                selected = isSel,
                onClick = { onSelect(tab) },
                icon = { Icon(tabIcon(tab, isSel), contentDescription = tab.labelAr) },
                label = { Text(tab.labelAr, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ext.goldBright,
                    selectedTextColor = ext.goldBright,
                    indicatorColor = ext.goldContainer
                ),
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun EarnIraqNavRail(selected: PrimaryTab, onSelect: (PrimaryTab) -> Unit) {
    val ext = EarnIraqTheme.extended
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Spacer(Modifier.height(12.dp))
        PrimaryTab.entries.forEach { tab ->
            val isSel = selected == tab
            NavigationRailItem(
                selected = isSel,
                onClick = { onSelect(tab) },
                icon = { Icon(tabIcon(tab, isSel), contentDescription = tab.labelAr) },
                label = { Text(tab.labelAr, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ext.goldBright,
                    selectedTextColor = ext.goldBright,
                    indicatorColor = ext.goldContainer
                ),
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
            )
        }
    }
}

private fun tabIcon(tab: PrimaryTab, selected: Boolean) = when (tab) {
    PrimaryTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    PrimaryTab.TASKS -> if (selected) Icons.Filled.TaskAlt else Icons.Outlined.TaskAlt
    PrimaryTab.WALLET -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    PrimaryTab.REDEEM -> if (selected) Icons.Filled.SimCard else Icons.Outlined.SimCard
    PrimaryTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
