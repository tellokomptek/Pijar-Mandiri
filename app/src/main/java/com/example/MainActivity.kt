package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.DashboardModule
import com.example.ui.PijarViewModel
import com.example.ui.components.MainTab
import com.example.ui.components.PijarBottomNavBar
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotificationScreen
import com.example.ui.screens.modules.AngsuranScreen
import com.example.ui.screens.modules.KaryawanScreen
import com.example.ui.screens.modules.LaporanScreen
import com.example.ui.screens.modules.NewsScreen
import com.example.ui.screens.modules.PengambilanScreen
import com.example.ui.screens.modules.PinjamanScreen
import com.example.ui.screens.modules.SettingScreen
import com.example.ui.screens.modules.SimpananScreen
import com.example.ui.theme.PijarMandiriTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as PijarApplication).container
        setContent {
            val viewModel: PijarViewModel = viewModel(
                factory = PijarViewModel.Factory(appContainer.repository)
            )
            PijarMandiriApp(viewModel = viewModel)
        }
    }
}

@Composable
fun PijarMandiriApp(viewModel: PijarViewModel) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val karyawanList by viewModel.karyawanList.collectAsStateWithLifecycle()
    val simpananList by viewModel.simpananList.collectAsStateWithLifecycle()
    val pinjamanList by viewModel.pinjamanList.collectAsStateWithLifecycle()
    val activePinjamanList by viewModel.activePinjamanList.collectAsStateWithLifecycle()
    val angsuranList by viewModel.angsuranList.collectAsStateWithLifecycle()
    val pengambilanList by viewModel.pengambilanList.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val syncLogs by viewModel.syncLogs.collectAsStateWithLifecycle()
    val newsList by viewModel.newsList.collectAsStateWithLifecycle()
    val isRefreshingNews by viewModel.isRefreshingNews.collectAsStateWithLifecycle()
    val isRefreshingKaryawan by viewModel.isRefreshingKaryawan.collectAsStateWithLifecycle()
    val userDashboardSummary by viewModel.userDashboardSummary.collectAsStateWithLifecycle()
    val isRefreshingDashboardSummary by viewModel.isRefreshingDashboardSummary.collectAsStateWithLifecycle()
    val userSimpananDetails by viewModel.userSimpananDetails.collectAsStateWithLifecycle()
    val isRefreshingSimpanan by viewModel.isRefreshingSimpanan.collectAsStateWithLifecycle()
    val userPinjamanDetails by viewModel.userPinjamanDetails.collectAsStateWithLifecycle()
    val isRefreshingPinjaman by viewModel.isRefreshingPinjaman.collectAsStateWithLifecycle()
    val userAngsuranDetails by viewModel.userAngsuranDetails.collectAsStateWithLifecycle()
    val isRefreshingAngsuran by viewModel.isRefreshingAngsuran.collectAsStateWithLifecycle()
    val userPengambilanDetails by viewModel.userPengambilanDetails.collectAsStateWithLifecycle()
    val isRefreshingPengambilan by viewModel.isRefreshingPengambilan.collectAsStateWithLifecycle()
    val periodeKspList by viewModel.periodeKspList.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isRefreshingUserProfile by viewModel.isRefreshingUserProfile.collectAsStateWithLifecycle()
    val simpananPokok by viewModel.simpananPokokTotal.collectAsStateWithLifecycle()
    val simpananWajib by viewModel.simpananWajibTotal.collectAsStateWithLifecycle()
    val simpananSukarela by viewModel.simpananSukarelaTotal.collectAsStateWithLifecycle()
    val isLoggingIn by viewModel.isLoggingIn.collectAsStateWithLifecycle()
    val isTestingConnection by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val connectionTestStatus by viewModel.connectionTestStatus.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var activeModule by rememberSaveable { mutableStateOf<DashboardModule?>(null) }
    var selectedNewsId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(
                message = it.message,
                duration = SnackbarDuration.Short
            )
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(session) {
        if (session == null) {
            activeModule = null
            selectedNewsId = null
            selectedTab = MainTab.HOME
        }
    }

    LaunchedEffect(session?.username, session?.authMode, settings.activeHost, settings.activePort) {
        if (session?.authMode == "ONLINE" && settings.isServerConfigured) {
            viewModel.refreshNews(showFeedbackMessage = false)
        }
    }

    LaunchedEffect(activeModule, session?.userId, session?.authMode, settings.activeHost, settings.activePort) {
        if (session?.authMode == "ONLINE" && settings.isServerConfigured) {
            if (activeModule == DashboardModule.KARYAWAN) {
                viewModel.refreshKaryawan(showFeedbackMessage = false)
            } else if (activeModule == DashboardModule.SIMPANAN && !session?.userId.isNullOrBlank()) {
                viewModel.refreshUserSimpananDetails(showFeedbackMessage = false)
            } else if (activeModule == DashboardModule.PINJAMAN && !session?.userId.isNullOrBlank()) {
                viewModel.refreshUserPinjamanDetails(showFeedbackMessage = false)
            } else if (activeModule == DashboardModule.ANGSURAN && !session?.userId.isNullOrBlank()) {
                viewModel.refreshUserAngsuranDetails(showFeedbackMessage = false)
            } else if (activeModule == DashboardModule.PENGAMBILAN && !session?.userId.isNullOrBlank()) {
                viewModel.refreshUserPengambilanDetails(showFeedbackMessage = false)
            }
        }
    }

    LaunchedEffect(session?.userId, session?.authMode, selectedTab, settings.activeHost, settings.activePort) {
        if (session?.authMode == "ONLINE" &&
            !session?.userId.isNullOrBlank() &&
            settings.isServerConfigured &&
            (selectedTab == MainTab.DASHBOARD || userDashboardSummary == null)
        ) {
            viewModel.refreshUserDashboardSummary(showFeedbackMessage = false)
        }
        if (session?.authMode == "ONLINE" &&
            !session?.userId.isNullOrBlank() &&
            settings.isServerConfigured &&
            (selectedTab == MainTab.ACCOUNT || userProfile == null)
        ) {
            viewModel.refreshUserProfile(showFeedbackMessage = false)
        }
    }

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (settings.themeMode) {
        com.example.data.local.ThemeMode.DARK -> true
        com.example.data.local.ThemeMode.LIGHT -> false
        com.example.data.local.ThemeMode.SYSTEM -> systemDark
    }

    PijarMandiriTheme(darkTheme = useDarkTheme) {
        if (session == null) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (feedback?.isError == true) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseSurface
                            },
                            contentColor = if (feedback?.isError == true) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseOnSurface
                            }
                        )
                    }
                }
            ) { _ ->
                LoginScreen(
                    settings = settings,
                    isDarkTheme = useDarkTheme,
                    isLoggingIn = isLoggingIn,
                    isTestingConnection = isTestingConnection,
                    connectionTestStatus = connectionTestStatus,
                    onClearConnectionStatus = viewModel::clearConnectionTestStatus,
                    onToggleThemeMode = viewModel::setThemeMode,
                    onLogin = viewModel::loginOnline,
                    onEnterOffline = viewModel::enterOfflineMode,
                    onSaveConnection = { form -> viewModel.saveConnectionSettings(form, resyncAfterSave = true) },
                    onTestConnection = viewModel::testConnection
                )
            }
        } else {
            val currentNews = remember(selectedNewsId, newsList) {
                selectedNewsId?.let { id -> newsList.firstOrNull { it.id == id } }
            }
            val currentModule = activeModule
            if (currentNews != null) {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    NewsScreen(
                        news = currentNews,
                        onBack = { selectedNewsId = null }
                    )
                }
            } else if (currentModule != null) {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    when (currentModule) {
                        DashboardModule.KARYAWAN -> KaryawanScreen(
                            karyawanList = karyawanList,
                            isLoading = isRefreshingKaryawan,
                            onRefresh = { viewModel.refreshKaryawan(showFeedbackMessage = true) },
                            onLoadFoto = viewModel::loadKaryawanFoto,
                            onBack = { activeModule = null }
                        )
                        DashboardModule.SIMPANAN -> SimpananScreen(
                            simpananDetails = userSimpananDetails,
                            periodeList = periodeKspList,
                            isLoading = isRefreshingSimpanan,
                            onRefresh = { viewModel.refreshUserSimpananDetails(showFeedbackMessage = true) },
                            onBack = { activeModule = null }
                        )
                        DashboardModule.PINJAMAN -> PinjamanScreen(
                            pinjamanDetails = userPinjamanDetails,
                            periodeList = periodeKspList,
                            isLoading = isRefreshingPinjaman,
                            onRefresh = { viewModel.refreshUserPinjamanDetails(showFeedbackMessage = true) },
                            onBack = { activeModule = null }
                        )
                        DashboardModule.ANGSURAN -> AngsuranScreen(
                            angsuranDetails = userAngsuranDetails,
                            periodeList = periodeKspList,
                            isLoading = isRefreshingAngsuran,
                            onRefresh = { viewModel.refreshUserAngsuranDetails(showFeedbackMessage = true) },
                            onBack = { activeModule = null }
                        )
                        DashboardModule.PENGAMBILAN -> PengambilanScreen(
                            pengambilanDetails = userPengambilanDetails,
                            periodeList = periodeKspList,
                            isLoading = isRefreshingPengambilan,
                            onRefresh = { viewModel.refreshUserPengambilanDetails(showFeedbackMessage = true) },
                            onBack = { activeModule = null }
                        )
                        DashboardModule.LAPORAN -> LaporanScreen(
                            summary = summary,
                            simpananPokok = simpananPokok,
                            simpananWajib = simpananWajib,
                            simpananSukarela = simpananSukarela,
                            databaseName = settings.databaseName,
                            onBack = { activeModule = null }
                        )
                        DashboardModule.SETTING -> SettingScreen(
                            settings = settings,
                            syncState = syncState,
                            syncLogs = syncLogs,
                            pendingCount = summary.pendingSyncCount,
                            isTestingConnection = isTestingConnection,
                            connectionTestStatus = connectionTestStatus,
                            onSaveConnection = { form -> viewModel.saveConnectionSettings(form, resyncAfterSave = true) },
                            onTestConnection = viewModel::testConnection,
                            onSaveAutoSync = viewModel::saveAutoSyncSettings,
                            onSyncNow = viewModel::syncNow,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onClearLogs = viewModel::clearSyncLogs,
                            onBack = { activeModule = null }
                        )
                    }
                }
            } else {
                Scaffold(
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        PijarBottomNavBar(
                            selectedTab = selectedTab,
                            unreadNotifications = unreadCount,
                            onSelectTab = { selectedTab = it }
                        )
                    }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        Crossfade(
                            targetState = selectedTab,
                            animationSpec = tween(200),
                            label = "main_tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeScreen(
                                    session = session,
                                    settings = settings,
                                    syncState = syncState,
                                    pendingCount = summary.pendingSyncCount,
                                    newsList = newsList,
                                    isLoadingNews = isRefreshingNews,
                                    onNewsClick = { selectedNewsId = it.id },
                                    onRefreshNews = { viewModel.refreshNews(showFeedbackMessage = true) },
                                    onSyncClick = viewModel::syncNow
                                )
                                MainTab.DASHBOARD -> {
                                    val fullAccess = session?.hasKspFullAccess ?: false
                                    DashboardScreen(
                                        summary = summary,
                                        settings = settings,
                                        syncState = syncState,
                                        hasKspFullAccess = fullAccess,
                                        userSummary = userDashboardSummary,
                                        isRefreshingSummary = isRefreshingDashboardSummary,
                                        onOpenModule = { module ->
                                            val restricted = module == DashboardModule.KARYAWAN ||
                                                module == DashboardModule.LAPORAN ||
                                                module == DashboardModule.SETTING
                                            if (fullAccess || !restricted) {
                                                activeModule = module
                                            }
                                        },
                                        onSyncClick = {
                                            viewModel.syncNow()
                                            viewModel.refreshUserDashboardSummary(showFeedbackMessage = false)
                                        }
                                    )
                                }
                                MainTab.NOTIFICATION -> NotificationScreen(
                                    notifications = notifications,
                                    onMarkRead = viewModel::markNotificationRead,
                                    onMarkAllRead = viewModel::markAllNotificationsRead,
                                    onClearAll = viewModel::clearNotifications
                                )
                                MainTab.ACCOUNT -> AccountScreen(
                                    session = session,
                                    settings = settings,
                                    userProfile = userProfile,
                                    isLoadingProfile = isRefreshingUserProfile,
                                    onRefreshProfile = { viewModel.refreshUserProfile(showFeedbackMessage = true) },
                                    onVerifyCurrentPassword = viewModel::verifyCurrentPassword,
                                    onChangePassword = viewModel::changePassword,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onLogout = viewModel::logout
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
