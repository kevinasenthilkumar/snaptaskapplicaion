package com.example.snaptask

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.example.snaptask.ui.components.formatFileSize
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnaptaskTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import com.example.snaptask.ui.auth.CreateAccountScreen
import com.example.snaptask.ui.auth.ForgotPasswordScreen
import com.example.snaptask.ui.auth.LoginScreen
import com.example.snaptask.ui.auth.MyProfileScreen
import com.example.snaptask.ui.auth.ProfileSetupScreen
import com.example.snaptask.ui.auth.SplashScreen
import com.example.snaptask.ui.auth.VerifyEmailScreen
import com.example.snaptask.ui.cleanup.CleanupInProgressScreen
import com.example.snaptask.ui.cleanup.CleanupReviewScreen
import com.example.snaptask.ui.cleanup.CleanupSuccessScreen
import com.example.snaptask.ui.cleanup.DeleteConfirmationScreen
import com.example.snaptask.ui.components.BottomTab
import com.example.snaptask.ui.detail.DatedDetailScreen
import com.example.snaptask.ui.detail.NonDatedDetailScreen
import com.example.snaptask.ui.home.HomeDashboardScreen
import com.example.snaptask.ui.howdated.HowDatedScreen
import com.example.snaptask.ui.library.DatedScreenshotsScreen
import com.example.snaptask.ui.library.NonDatedScreenshotsScreen
import com.example.snaptask.ui.nondated.NonDatedScreen
import com.example.snaptask.ui.notifications.NotificationsScreen
import com.example.snaptask.ui.onboarding.OnboardingScreen
import com.example.snaptask.ui.permission.GalleryPermissionScreen
import com.example.snaptask.ui.recentlydeleted.RecentlyDeletedScreen
import com.example.snaptask.ui.recovery.AccessRecoveryScreen
import com.example.snaptask.ui.reminders.RemindersScreen
import com.example.snaptask.ui.scanning.ScreenshotScanningScreen
import com.example.snaptask.ui.settings.AutomationSettingsScreen
import com.example.snaptask.ui.settings.ChangePasswordScreen
import com.example.snaptask.ui.settings.CleanupRulesScreen
import com.example.snaptask.ui.settings.PermissionsPrivacyScreen
import com.example.snaptask.ui.settings.SettingsScreen
import com.example.snaptask.ui.welcome.WelcomeScreen
import com.example.snaptask.ui.game.*
import com.example.snaptask.viewmodel.AuthViewModel
import com.example.snaptask.viewmodel.ForgotPasswordStep
import com.example.snaptask.viewmodel.DatedItemsViewModel
import com.example.snaptask.viewmodel.HomeViewModel
import com.example.snaptask.viewmodel.NonDatedItemsViewModel
import com.example.snaptask.viewmodel.ScreenshotViewModel
import com.example.snaptask.viewmodel.GameViewModel
import com.example.snaptask.viewmodel.CombinedGameViewModel

// ─────────────────────────────────────────────────────────────────────────────
// Navigation destinations
// ─────────────────────────────────────────────────────────────────────────────
private enum class Screen {
    // ── Auth & onboarding ───────────────────────────────────────────────────
    Splash,
    Welcome,
    Login,
    ForgotPassword,
    CreateAccount,
    VerifyEmailOtp,
    ProfileSetup,
    // ── Existing onboarding (new-user only, runs after ProfileSetup) ────────
    Onboarding,
    HowDated,
    NonDated,
    GalleryPermission,
    AccessRecovery,
    ScreenshotScanning,
    // ── Main app (authenticated) ────────────────────────────────────────────
    HomeDashboard,
    DatedScreenshots,
    NonDatedScreenshots,
    DatedDetail,
    NonDatedDetail,
    Reminders,
    Notifications,
    CleanupReview,
    DeleteConfirmation,
    CleanupInProgress,
    CleanupSuccess,
    RecentlyDeleted,
    Settings,
    AutomationSettings,
    CleanupRules,
    PermissionsPrivacy,
    MyProfile,
    ChangePassword,
    // ── Gamification / Game Zone ────────────────────────────────────────────
    CombinedGame,
    GameStreakHistory,
}

// ─────────────────────────────────────────────────────────────────────────────
// Root composable
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun SnapTaskApp() {
    val context = LocalContext.current
    val app = context.applicationContext as SnapTaskApplication
    val scope = rememberCoroutineScope()

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(app.container.authRepository),
    )
    val authState by authViewModel.uiState.collectAsState()

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(
            app.container.screenshotRepository,
            app.container.datedItemRepository,
            app.container.notificationRepository,
        )
    )

    val datedViewModel: DatedItemsViewModel = viewModel(
        factory = DatedItemsViewModel.Factory(app.container.datedItemRepository)
    )
    val datedState by datedViewModel.uiState.collectAsState()

    val nonDatedViewModel: NonDatedItemsViewModel = viewModel(
        factory = NonDatedItemsViewModel.Factory(app.container.nonDatedItemRepository)
    )
    val nonDatedState by nonDatedViewModel.uiState.collectAsState()
    val homeState by homeViewModel.uiState.collectAsState()

    val screenshotViewModel: ScreenshotViewModel = viewModel(
        factory = ScreenshotViewModel.Factory(
            app.container.screenshotRepository,
            app.container.ocrProcessor,
        )
    )
    val scanState by screenshotViewModel.uiState.collectAsState()
    val allScreenshots by screenshotViewModel.allScreenshots.collectAsState()
    val trashedScreenshots by screenshotViewModel.trashedScreenshots.collectAsState()
    val totalCount by screenshotViewModel.totalCount.collectAsState()

    val gameViewModel: GameViewModel = viewModel(
        factory = GameViewModel.Factory(app.container.gameRepository)
    )
    val gameStreak by gameViewModel.streak.collectAsState()
    val streakDays by gameViewModel.streakDays.collectAsState()

    val combinedGameViewModel: CombinedGameViewModel = viewModel(
        factory = CombinedGameViewModel.Factory(
            app.container.gameRepository,
            app.container.mediaCleaner
        )
    )
    val combinedGameState by combinedGameViewModel.state.collectAsState()

    val combinedGameDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            combinedGameViewModel.onDeletionConfirmed()
        } else {
            combinedGameViewModel.onDeletionCancelled()
        }
    }

    var screen by rememberSaveable { mutableStateOf(Screen.Splash) }
    var pendingDeleteIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var pendingDeleteUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingDeleteCategoryName by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSizeFormatted by remember { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedScreenshotId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isIntroFromSettings by rememberSaveable { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            if (pendingDeleteIds.isNotEmpty()) {
                coroutineScope.launch {
                    app.container.mediaCleaner.onTrashConfirmed(pendingDeleteIds)
                    pendingDeleteIds = emptyList()
                    pendingDeleteUris = emptyList()
                    pendingDeleteCategoryName = null
                    screenshotViewModel.refresh()
                }
            }
        } else {
            pendingDeleteIds = emptyList()
            pendingDeleteUris = emptyList()
            pendingDeleteCategoryName = null
        }
    }

    val permanentDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            if (pendingDeleteIds.isNotEmpty()) {
                val ids = pendingDeleteIds
                val uris = pendingDeleteUris
                coroutineScope.launch {
                    app.container.mediaCleaner.onPermanentDeleteConfirmed(uris, ids)
                    pendingDeleteIds = emptyList()
                    pendingDeleteUris = emptyList()
                    pendingDeleteCategoryName = null
                    screenshotViewModel.refresh()
                }
            }
        } else {
            pendingDeleteIds = emptyList()
            pendingDeleteUris = emptyList()
            pendingDeleteCategoryName = null
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            if (pendingDeleteIds.isNotEmpty()) {
                val ids = pendingDeleteIds
                coroutineScope.launch {
                    app.container.mediaCleaner.onRestoreConfirmed(ids)
                    pendingDeleteIds = emptyList()
                    pendingDeleteUris = emptyList()
                    screenshotViewModel.refresh()
                }
            }
        } else {
            pendingDeleteIds = emptyList()
            pendingDeleteUris = emptyList()
        }
    }

    fun requestDeleteScreenshot(id: Long) {
        val target = allScreenshots.firstOrNull { it.id == id } ?: return
        pendingDeleteCategoryName = null
        pendingDeleteIds = listOf(id)
        pendingDeleteUris = try { listOf(Uri.parse(target.contentUri)) } catch (_: Exception) { emptyList() }
        pendingDeleteSizeFormatted = formatFileSize(target.size)
        screen = Screen.DeleteConfirmation
    }

    fun requestDeleteCategory(categoryName: String) {
        val targets = allScreenshots.filter { it.category.equals(categoryName, ignoreCase = true) }
        if (targets.isEmpty()) return
        pendingDeleteCategoryName = categoryName
        pendingDeleteIds = targets.map { it.id }
        pendingDeleteUris = targets.mapNotNull {
            try { Uri.parse(it.contentUri) } catch (_: Exception) { null }
        }
        pendingDeleteSizeFormatted = formatFileSize(targets.sumOf { it.size })
        screen = Screen.DeleteConfirmation
    }

    fun hasPhotoPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        val partial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        } else false
        return granted || partial
    }

    fun onStartScanFlow() {
        if (hasPhotoPermission()) {
            screenshotViewModel.startScanning()
            screen = Screen.ScreenshotScanning
        } else {
            screen = Screen.GalleryPermission
        }
    }

    // ── Session resolved from Splash ─────────────────────────────────────────
    LaunchedEffect(authState.isLoggedIn) {
        if (screen == Screen.Splash) {
            screen = if (authState.isLoggedIn) Screen.HomeDashboard else Screen.Splash
        }
    }

    fun handleBottomTab(tab: BottomTab) {
        screen = when (tab) {
            BottomTab.Home -> Screen.HomeDashboard
            BottomTab.Library -> {
                selectedCategory = "All"
                Screen.DatedScreenshots
            }
            BottomTab.Settings -> Screen.Settings
        }
    }

    fun logout() {
        authViewModel.logout()
        screen = Screen.Welcome
    }

    // ── Screen routing ────────────────────────────────────────────────────────
    SnaptaskTheme {
        Surface(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            color = SnapTaskColors.Background,
        ) {
            when (screen) {

        Screen.Splash -> SplashScreen(
            onAuthenticated = { screen = Screen.HomeDashboard },
            onUnauthenticated = {
                screen = if (authState.isLoggedIn) Screen.HomeDashboard else Screen.Welcome
            },
        )

        Screen.Welcome -> {
            WelcomeScreen(
                onGetStarted = {
                    if (!authState.hasSeenIntro) {
                        isIntroFromSettings = false
                        screen = Screen.Onboarding
                    } else {
                        screen = Screen.CreateAccount
                    }
                },
                onLogin = { screen = Screen.Login },
            )
        }

        Screen.Login -> {
            BackHandler {
                authViewModel.clearError()
                authViewModel.clearLoginSuccessBanner()
                screen = Screen.Welcome
            }
            LoginScreen(
                onBack = {
                    authViewModel.clearError()
                    authViewModel.clearLoginSuccessBanner()
                    screen = Screen.Welcome
                },
                onLoginSuccess = { screen = Screen.HomeDashboard },
                onNavigateToCreateAccount = {
                    authViewModel.clearError()
                    authViewModel.clearLoginSuccessBanner()
                    screen = Screen.CreateAccount
                },
                onForgotPassword = {
                    authViewModel.resetForgotPasswordFlow()
                    authViewModel.clearLoginSuccessBanner()
                    screen = Screen.ForgotPassword
                },
                onVerifyPendingEmail = if (authState.pendingVerificationEmail != null) {
                    {
                        authViewModel.clearError()
                        screen = Screen.VerifyEmailOtp
                    }
                } else null,
                isLoading = authState.isLoading,
                errorMessage = authState.error,
                successMessage = authState.loginSuccessBanner,
                onLogin = { email, password ->
                    authViewModel.login(email, password)
                },
            )
            LaunchedEffect(authState.isLoggedIn) {
                if (authState.isLoggedIn) screen = Screen.HomeDashboard
            }
        }

        Screen.ForgotPassword -> {
            BackHandler {
                authViewModel.resetForgotPasswordFlow()
                screen = Screen.Login
            }
            ForgotPasswordScreen(
                step = authState.forgotStep,
                registeredEmail = authState.forgotEmail,
                isLoading = authState.isLoading,
                errorMessage = authState.error,
                infoMessage = authState.infoMessage,
                onBack = {
                    authViewModel.resetForgotPasswordFlow()
                    screen = Screen.Login
                },
                onSendOtp = { email -> authViewModel.requestForgotPasswordOtp(email) },
                onVerifyOtp = { otp -> authViewModel.verifyForgotPasswordOtp(otp) },
                onResendOtp = { authViewModel.resendForgotPasswordOtp() },
                onResetPassword = { newPwd, confirmPwd ->
                    authViewModel.resetForgotPassword(newPwd, confirmPwd)
                },
                onBackToLogin = {
                    authViewModel.resetForgotPasswordFlow()
                    screen = Screen.Login
                },
            )
            LaunchedEffect(authState.forgotStep) {
                if (authState.forgotStep == ForgotPasswordStep.Completed) {
                    kotlinx.coroutines.delay(1600)
                    authViewModel.resetForgotPasswordFlow()
                    screen = Screen.Login
                }
            }
        }

        Screen.CreateAccount -> {
            BackHandler {
                authViewModel.clearError()
                screen = Screen.Welcome
            }
            CreateAccountScreen(
                onBack = {
                    authViewModel.clearError()
                    screen = Screen.Welcome
                },
                onAccountCreated = { screen = Screen.VerifyEmailOtp },
                onNavigateToLogin = {
                    authViewModel.clearError()
                    screen = Screen.Login
                },
                isLoading = authState.isLoading,
                errorMessage = authState.error,
                onRegister = { name, email, password ->
                    authViewModel.register(name, email, password)
                },
            )
            LaunchedEffect(authState.pendingVerificationEmail) {
                if (!authState.pendingVerificationEmail.isNullOrBlank()) {
                    screen = Screen.VerifyEmailOtp
                }
            }
            LaunchedEffect(authState.isLoggedIn) {
                if (authState.isLoggedIn) screen = Screen.ProfileSetup
            }
        }

        Screen.VerifyEmailOtp -> {
            val pendingEmail = authState.pendingVerificationEmail ?: ""
            BackHandler {
                authViewModel.clearPendingVerification()
                screen = Screen.CreateAccount
            }
            VerifyEmailScreen(
                email = pendingEmail,
                isLoading = authState.isLoading,
                errorMessage = authState.error,
                infoMessage = authState.infoMessage,
                onBack = {
                    authViewModel.clearPendingVerification()
                    screen = Screen.CreateAccount
                },
                onVerifyOtp = { otp -> authViewModel.verifyRegistrationOtp(otp) },
                onResendOtp = { authViewModel.resendRegistrationOtp() },
            )
            LaunchedEffect(authState.isLoggedIn) {
                if (authState.isLoggedIn) screen = Screen.ProfileSetup
            }
        }

        Screen.ProfileSetup -> {
            BackHandler { /* blocked */ }
            ProfileSetupScreen(
                onBack = { /* blocked */ },
                onProfileSaved = {
                    authViewModel.setOnboardingDone()
                    screen = Screen.HomeDashboard
                },
                onSkip = {
                    authViewModel.setOnboardingDone()
                    screen = Screen.HomeDashboard
                },
            )
        }

        Screen.Onboarding -> {
            BackHandler {
                if (isIntroFromSettings) screen = Screen.Settings
                else screen = Screen.Welcome
            }
            OnboardingScreen(
                onBack = {
                    if (isIntroFromSettings) screen = Screen.Settings
                    else screen = Screen.Welcome
                },
                onHowItWorks = { screen = Screen.HowDated },
            )
        }

        Screen.HowDated -> {
            BackHandler { screen = Screen.Onboarding }
            HowDatedScreen(
                onBack = { screen = Screen.Onboarding },
                onNext = { screen = Screen.NonDated },
            )
        }

        Screen.NonDated -> {
            BackHandler { screen = Screen.HowDated }
            NonDatedScreen(
                onBack = { screen = Screen.HowDated },
                onChooseAccess = {
                    authViewModel.setIntroSeen()
                    if (isIntroFromSettings) {
                        screen = Screen.Settings
                    } else {
                        screen = Screen.CreateAccount
                    }
                },
            )
        }

        Screen.GalleryPermission -> {
            BackHandler { screen = Screen.HomeDashboard }
            GalleryPermissionScreen(
                onBack = { screen = Screen.HomeDashboard },
                onAllow = {
                    screenshotViewModel.startScanning()
                    screen = Screen.ScreenshotScanning
                },
                onDontAllow = { screen = Screen.AccessRecovery },
            )
        }

        Screen.AccessRecovery -> {
            BackHandler { screen = Screen.HomeDashboard }
            AccessRecoveryScreen(
                onBack = { screen = Screen.HomeDashboard },
                onChooseScreenshots = { onStartScanFlow() },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
            )
        }

        Screen.ScreenshotScanning -> {
            BackHandler { screen = Screen.HomeDashboard }
            ScreenshotScanningScreen(
                onBack = { screen = Screen.HomeDashboard },
                onCancelScan = { screen = Screen.HomeDashboard },
                scanUiState = scanState,
                onStartScan = { screenshotViewModel.startScanning() },
                onScanComplete = {
                    datedViewModel.loadItems()
                    nonDatedViewModel.loadItems()
                    homeViewModel.loadDashboard()
                    screen = Screen.HomeDashboard
                },
            )
        }

        Screen.HomeDashboard -> {
            BackHandler { /* Home is root, exits app cleanly */ }
            HomeDashboardScreen(
                totalCount = totalCount,
                screenshots = allScreenshots,
                streakCount = gameStreak.currentStreak,
                onStartScan = ::onStartScanFlow,
                onOpenCategory = { cat ->
                    selectedCategory = cat
                    screen = Screen.DatedScreenshots
                },
                onDeleteCategory = ::requestDeleteCategory,
                onSelectScreenshot = { id ->
                    selectedScreenshotId = id
                    val item = allScreenshots.find { it.id == id }
                    screen = if (item?.eventDate != null) Screen.DatedDetail else Screen.NonDatedDetail
                },
                onStartGame = {
                    combinedGameViewModel.startCombinedSession {
                        screen = Screen.CombinedGame
                    }
                },
                onOpenStreakCalendar = {
                    gameViewModel.refreshStreak()
                    screen = Screen.GameStreakHistory
                },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.DatedScreenshots -> {
            BackHandler { screen = Screen.HomeDashboard }
            DatedScreenshotsScreen(
                items = allScreenshots,
                initialCategory = selectedCategory,
                onBack = { screen = Screen.HomeDashboard },
                onOpenNonDatedTab = {},
                onSelectRecord = { id ->
                    selectedScreenshotId = id
                    val item = allScreenshots.find { it.id == id }
                    screen = if (item?.eventDate != null) Screen.DatedDetail else Screen.NonDatedDetail
                },
                onDeleteRecord = ::requestDeleteScreenshot,
                onDeleteCategory = ::requestDeleteCategory,
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.NonDatedScreenshots -> {
            BackHandler { screen = Screen.DatedScreenshots }
            NonDatedScreenshotsScreen(
                items = nonDatedState.items,
                onBack = { screen = Screen.DatedScreenshots },
                onOpenDatedTab = { screen = Screen.DatedScreenshots },
                onSelectRecord = { id ->
                    selectedScreenshotId = id
                    screen = Screen.NonDatedDetail
                },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.DatedDetail -> {
            BackHandler { screen = Screen.DatedScreenshots }
            val selectedScreenshot = allScreenshots.find { it.id == selectedScreenshotId }
            DatedDetailScreen(
                screenshot = selectedScreenshot,
                onBack = { screen = Screen.DatedScreenshots },
                onKeepThis = { screen = Screen.DatedScreenshots },
                onDelete = ::requestDeleteScreenshot,
                onCategoryChange = { id, cat -> screenshotViewModel.correctCategory(id, cat) },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.NonDatedDetail -> {
            BackHandler { screen = Screen.DatedScreenshots }
            val selectedScreenshot = allScreenshots.find { it.id == selectedScreenshotId }
            NonDatedDetailScreen(
                screenshot = selectedScreenshot,
                onBack = { screen = Screen.DatedScreenshots },
                onKeepThis = { screen = Screen.DatedScreenshots },
                onDelete = ::requestDeleteScreenshot,
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.Reminders -> {
            BackHandler { screen = Screen.HomeDashboard }
            RemindersScreen(
                onBack = { screen = Screen.HomeDashboard },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.Notifications -> {
            BackHandler { screen = Screen.HomeDashboard }
            NotificationsScreen(
                onBack = { screen = Screen.HomeDashboard },
                onReviewScreenshots = { screen = Screen.CleanupReview },
                onManagePreferences = { screen = Screen.Settings },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.CleanupReview -> {
            BackHandler { screen = Screen.HomeDashboard }
            CleanupReviewScreen(
                screenshots = allScreenshots,
                onBack = { screen = Screen.HomeDashboard },
                onDeleteConfirmed = { ids ->
                    val targets = allScreenshots.filter { it.id in ids }
                    pendingDeleteIds = ids
                    pendingDeleteUris = targets.mapNotNull {
                        try { Uri.parse(it.contentUri) } catch (_: Exception) { null }
                    }
                    pendingDeleteCategoryName = null
                    pendingDeleteSizeFormatted = formatFileSize(targets.sumOf { it.size })
                    screen = Screen.DeleteConfirmation
                },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.DeleteConfirmation -> {
            BackHandler {
                pendingDeleteIds = emptyList()
                pendingDeleteUris = emptyList()
                pendingDeleteCategoryName = null
                screen = Screen.HomeDashboard
            }
            DeleteConfirmationScreen(
                count = pendingDeleteIds.size,
                categoryName = pendingDeleteCategoryName,
                sizeFormatted = pendingDeleteSizeFormatted,
                onConfirmDelete = {
                    val ids = pendingDeleteIds
                    val uris = if (pendingDeleteUris.isNotEmpty()) {
                        pendingDeleteUris
                    } else {
                        allScreenshots.filter { it.id in ids }.mapNotNull {
                            try { Uri.parse(it.contentUri) } catch (_: Exception) { null }
                        }
                    }
                    pendingDeleteUris = uris

                    val launched = app.container.mediaCleaner.requestTrash(uris, trashLauncher)
                    if (!launched) {
                        coroutineScope.launch {
                            app.container.mediaCleaner.onTrashConfirmed(ids)
                            pendingDeleteIds = emptyList()
                            pendingDeleteUris = emptyList()
                            pendingDeleteCategoryName = null
                            screenshotViewModel.refresh()
                        }
                    }
                    screen = Screen.HomeDashboard
                },
                onCancel = {
                    pendingDeleteIds = emptyList()
                    pendingDeleteUris = emptyList()
                    pendingDeleteCategoryName = null
                    screen = Screen.HomeDashboard
                },
            )
        }

        Screen.CleanupInProgress -> {
            BackHandler { screen = Screen.CleanupReview }
            CleanupInProgressScreen(
                onBack = { screen = Screen.CleanupSuccess },
            )
        }

        Screen.CleanupSuccess -> {
            BackHandler { screen = Screen.HomeDashboard }
            CleanupSuccessScreen(
                onBackToHome = { screen = Screen.HomeDashboard },
                onViewRecentlyDeleted = { screen = Screen.RecentlyDeleted },
            )
        }

        Screen.RecentlyDeleted -> {
            BackHandler { screen = Screen.Settings }
            val trashedItems = trashedScreenshots
            RecentlyDeletedScreen(
                trashedItems = trashedItems,
                onBack = { screen = Screen.Settings },
                onRestoreAll = {
                    val ids = trashedItems.map { it.id }
                    if (ids.isNotEmpty()) {
                        val uris = trashedItems.mapNotNull {
                            try { Uri.parse(it.contentUri) } catch (_: Exception) { null }
                        }
                        pendingDeleteIds = ids
                        pendingDeleteUris = uris
                        val launched = app.container.mediaCleaner.requestRestore(uris, restoreLauncher)
                        if (!launched) {
                            coroutineScope.launch {
                                app.container.mediaCleaner.onRestoreConfirmed(ids)
                                pendingDeleteIds = emptyList()
                                pendingDeleteUris = emptyList()
                                screenshotViewModel.refresh()
                            }
                        }
                    }
                    screen = Screen.Settings
                },
                onDeleteForever = {
                    val ids = trashedItems.map { it.id }
                    if (ids.isNotEmpty()) {
                        val uris = trashedItems.mapNotNull {
                            try { Uri.parse(it.contentUri) } catch (_: Exception) { null }
                        }
                        pendingDeleteIds = ids
                        pendingDeleteUris = uris
                        val launched = app.container.mediaCleaner.requestPermanentDelete(uris, permanentDeleteLauncher)
                        if (!launched) {
                            coroutineScope.launch {
                                app.container.mediaCleaner.onPermanentDeleteConfirmed(uris, ids)
                                pendingDeleteIds = emptyList()
                                pendingDeleteUris = emptyList()
                                screenshotViewModel.refresh()
                            }
                        }
                    }
                    screen = Screen.Settings
                },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.Settings -> {
            BackHandler { screen = Screen.HomeDashboard }
            SettingsScreen(
                onBack = { screen = Screen.HomeDashboard },
                onOpenAutomation = { screen = Screen.AutomationSettings },
                onOpenRules = { screen = Screen.CleanupRules },
                onOpenRecentlyDeleted = { screen = Screen.RecentlyDeleted },
                onOpenPermissions = { screen = Screen.PermissionsPrivacy },
                onOpenHowItWorks = {
                    isIntroFromSettings = true
                    screen = Screen.Onboarding
                },
                onTabSelected = ::handleBottomTab,
                onOpenProfile = { screen = Screen.MyProfile },
                onOpenChangePassword = {
                    authViewModel.clearChangePasswordState()
                    screen = Screen.ChangePassword
                },
                onLogout = ::logout,
            )
        }

        Screen.AutomationSettings -> {
            BackHandler { screen = Screen.Settings }
            AutomationSettingsScreen(
                onBack = { screen = Screen.Settings },
                onSavePreference = { screen = Screen.Settings },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.CleanupRules -> {
            BackHandler { screen = Screen.Settings }
            CleanupRulesScreen(
                onBack = { screen = Screen.Settings },
                onDone = { screen = Screen.Settings },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.PermissionsPrivacy -> {
            BackHandler { screen = Screen.Settings }
            PermissionsPrivacyScreen(
                onBack = { screen = Screen.Settings },
                onOpenPrivacyPolicy = { screen = Screen.Settings },
                onTabSelected = ::handleBottomTab,
            )
        }

        Screen.MyProfile -> {
            BackHandler { screen = Screen.Settings }
            MyProfileScreen(
                onBack = { screen = Screen.Settings },
                onLogout = ::logout,
                userName = authState.userName ?: "",
                userEmail = authState.userEmail ?: "",
            )
        }

        Screen.ChangePassword -> {
            BackHandler {
                authViewModel.clearChangePasswordState()
                screen = Screen.Settings
            }
            ChangePasswordScreen(
                isLoading = authState.isLoading,
                errorMessage = authState.error,
                successMessage = authState.changePasswordSuccess,
                onBack = {
                    authViewModel.clearChangePasswordState()
                    screen = Screen.Settings
                },
                onChangePassword = { currentPwd, newPwd, confirmPwd ->
                    authViewModel.changePassword(currentPwd, newPwd, confirmPwd)
                },
            )
        }

        // ── Gamification / Combined Game ─────────────────────────────────────
        Screen.CombinedGame -> {
            BackHandler {
                combinedGameViewModel.reset()
                screenshotViewModel.refresh()
                screen = Screen.HomeDashboard
            }
            CombinedGameScreen(
                state = combinedGameState,
                deleteLauncher = combinedGameDeleteLauncher,
                onPuzzleCompleted = { combinedGameViewModel.onPuzzleCompleted() },
                onKeep = { combinedGameViewModel.onKeep() },
                onDelete = { combinedGameViewModel.onDeleteRequested(combinedGameDeleteLauncher) },
                onBackToHome = {
                    combinedGameViewModel.reset()
                    gameViewModel.refreshStreak()
                    screenshotViewModel.refresh()
                    screen = Screen.HomeDashboard
                },
            )
        }

        Screen.GameStreakHistory -> {
            BackHandler { screen = Screen.HomeDashboard }
            GameStreakScreen(
                streak = gameStreak,
                streakDays = streakDays,
                onBack = { screen = Screen.HomeDashboard },
            )
        }
    }
        }
    }
}
