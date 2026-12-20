package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.WorkspacePreferences
import com.example.data.network.ExchangeCatalogData
import com.example.model.AlertHistoryEntry
import com.example.model.AppThemeMode
import com.example.ui.charts.ChartsScreen
import com.example.ui.charts.ChartsViewModel
import com.example.ui.components.YouChartLogoMark
import com.example.ui.home.HomeScreen
import com.example.ui.menu.MenuScreen
import com.example.ui.signals.SignalsScreen
import com.example.ui.signals.SignalsViewModel
import com.example.ui.theme.DarkYouChartColors
import com.example.ui.theme.WhiteYouChartColors
import com.example.ui.theme.YcAccent
import com.example.ui.theme.YcAmber
import com.example.ui.theme.YcAmberSoft
import com.example.ui.theme.YcBg
import com.example.ui.theme.YcCardElevated
import com.example.ui.theme.YcInk
import com.example.ui.theme.YcLine
import com.example.ui.theme.YcMuted
import com.example.ui.theme.YcSurface
import com.example.ui.theme.YouChartTheme
import com.example.ui.watchlist.WatchlistScreen
import com.example.ui.watchlist.WatchlistViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

object Routes {
    const val WATCHLIST = "watchlist"
    const val CHARTS = "charts"
    const val SIGNALS = "signals"
    const val MENU = "menu"
    const val HOME = "home"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryTabs = listOf(
    NavTab(Routes.WATCHLIST, "Watchlist", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    NavTab(Routes.CHARTS, "Chart", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart),
    NavTab(Routes.SIGNALS, "AI & Signals", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab(Routes.MENU, "Menu", Icons.Filled.Menu, Icons.Outlined.Menu)
)

class MainActivity : ComponentActivity() {
    private var currentFullscreen: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(DarkYouChartColors.bg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(DarkYouChartColors.surface.toArgb())
        )
        applySystemBarPolicy(isFullscreen = false)
        val app = application as YouChartApp
        setContent {
            val prefs by app.settingsDataStore.preferences.collectAsStateWithLifecycle(
                initialValue = WorkspacePreferences()
            )
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(1300L)
                showSplash = false
            }

            val themeMode = prefs.settings.themeMode
            LaunchedEffect(themeMode, showSplash) {
                val isWhite = !showSplash && themeMode == AppThemeMode.WHITE
                enableEdgeToEdge(
                    statusBarStyle = if (isWhite) {
                        SystemBarStyle.light(WhiteYouChartColors.bg.toArgb(), WhiteYouChartColors.bg.toArgb())
                    } else {
                        SystemBarStyle.dark(
                            if (showSplash) Color.Black.toArgb() else DarkYouChartColors.bg.toArgb()
                        )
                    },
                    navigationBarStyle = if (isWhite) {
                        SystemBarStyle.light(WhiteYouChartColors.surface.toArgb(), WhiteYouChartColors.surface.toArgb())
                    } else {
                        SystemBarStyle.dark(
                            if (showSplash) Color.Black.toArgb() else DarkYouChartColors.surface.toArgb()
                        )
                    }
                )
                applySystemBarPolicy(currentFullscreen)
            }
            YouChartTheme(
                themeMode = themeMode,
                textScale = prefs.settings.textScale
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    YouChartMainShell(app)
                    YouChartSplashOverlay(visible = showSplash)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBarPolicy(currentFullscreen)
        }
    }

    internal fun applySystemBarPolicy(isFullscreen: Boolean) {
        currentFullscreen = isFullscreen
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
        if (isFullscreen) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }
}

@Composable
private fun YouChartSplashOverlay(visible: Boolean) {
    var startAnim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        startAnim = true
    }
    val logoScale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.84f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splashLogoScale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(350))
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("splash_screen")
        ) {
            Image(
                painter = painterResource(id = R.drawable.yc_splash_logo),
                contentDescription = "YouChart splash logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(220.dp)
                    .scale(logoScale)
            )
        }
    }
}

@Composable
private fun YouChartMainShell(app: YouChartApp) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.WATCHLIST

    val watchlistVm: WatchlistViewModel = viewModel(
        factory = WatchlistViewModel.Factory(app.watchlistRepository, app.marketRepository)
    )
    val chartsVm: ChartsViewModel = viewModel(
        factory = ChartsViewModel.Factory(
            app.marketRepository,
            app.alertsAndDrawingsRepository,
            app.settingsDataStore,
            app.pineScriptRepository
        )
    )
    val signalsVm: SignalsViewModel = viewModel(
        factory = SignalsViewModel.Factory(app.marketRepository, app.watchlistRepository)
    )

    val watchlistState by watchlistVm.uiState.collectAsStateWithLifecycle()
    val chartsState by chartsVm.uiState.collectAsStateWithLifecycle()
    val feeds by app.marketRepository.feeds.collectAsStateWithLifecycle()
    val accountState by app.authManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var openAlertsTrigger by remember { mutableIntStateOf(0) }
    var triggeredBanner by remember { mutableStateOf<AlertHistoryEntry?>(null) }
    var isChartFullscreen by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val view = LocalView.current
    val isChartScreen = currentRoute == Routes.CHARTS
    val effectiveFullscreen = isChartScreen && isChartFullscreen

    // Chart back/edge-swipe interception is handled inside ChartsScreen (innermost inside NavHost)
    // so NavController never pops Routes.CHARTS back to Watchlist on edge swipe.

    LaunchedEffect(effectiveFullscreen) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        (activity as? MainActivity)?.applySystemBarPolicy(effectiveFullscreen) ?: run {
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
            if (effectiveFullscreen) {
                controller.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
        activity.requestedOrientation = if (effectiveFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(Unit) {
        app.alertsAndDrawingsRepository.triggeredEvents.collect { event ->
            triggeredBanner = event
        }
    }
    LaunchedEffect(triggeredBanner) {
        if (triggeredBanner != null) {
            delay(4500L)
            triggeredBanner = null
        }
    }

    fun navigateTab(route: String) {
        if (route != Routes.CHARTS && isChartFullscreen) {
            isChartFullscreen = false
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = YcBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!isChartScreen) {
                val isMenuScreen = currentRoute == Routes.MENU
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(YcBg.copy(alpha = 0.94f))
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .border(0.5.dp, YcLine)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("header_logo")
                    ) {
                        YouChartLogoMark(size = 28.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = buildAnnotatedString {
                                append("You")
                                withStyle(SpanStyle(color = YcAccent)) { append("Chart") }
                            },
                            color = YcInk,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isMenuScreen) YcAccent.copy(alpha = 0.16f) else YcSurface)
                            .border(1.dp, if (isMenuScreen) YcAccent else YcLine, RoundedCornerShape(10.dp))
                            .clickable {
                                if (!isMenuScreen) {
                                    navigateTab(Routes.MENU)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("header_main_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Main settings",
                            tint = if (isMenuScreen) YcAccent else YcInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Settings",
                            color = if (isMenuScreen) YcAccent else YcInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (!effectiveFullscreen) {
                NavigationBar(
                    containerColor = YcSurface,
                    contentColor = YcInk,
                    windowInsets = WindowInsets.navigationBars,
                    tonalElevation = 0.dp,
                    modifier = Modifier.border(0.5.dp, YcLine)
                ) {
                    PrimaryTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(tab.label, fontSize = 11.sp, maxLines = 1)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = YcAccent,
                                selectedTextColor = YcAccent,
                                unselectedIconColor = YcMuted,
                                unselectedTextColor = YcMuted,
                                indicatorColor = YcAccent.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val topStatusModifier = when {
            effectiveFullscreen -> Modifier.padding(innerPadding).windowInsetsPadding(WindowInsets.displayCutout)
            isChartScreen -> Modifier.padding(innerPadding).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            else -> Modifier.padding(innerPadding)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.WATCHLIST,
                modifier = topStatusModifier
            ) {
                composable(Routes.WATCHLIST) {
                    WatchlistScreen(
                        viewModel = watchlistVm,
                        onOpenChart = { inst ->
                            chartsVm.selectInstrument(inst)
                            navigateTab(Routes.CHARTS)
                        }
                    )
                }
                composable(Routes.CHARTS) {
                    ChartsScreen(
                        viewModel = chartsVm,
                        openAlertsTrigger = openAlertsTrigger,
                        isFullscreen = effectiveFullscreen,
                        isSignedIn = accountState.user != null,
                        onToggleFullscreen = { isChartFullscreen = !isChartFullscreen }
                    )
                }
                composable(Routes.SIGNALS) {
                    SignalsScreen(
                        viewModel = signalsVm,
                        onOpenChart = { inst ->
                            chartsVm.selectInstrument(inst)
                            navigateTab(Routes.CHARTS)
                        }
                    )
                }
                composable(Routes.MENU) {
                    MenuScreen(
                        accountState = accountState,
                        onSignInWithGoogle = {
                            scope.launch { app.authManager.signInWithGoogle(context) }
                        },
                        onSignOut = {
                            scope.launch {
                                app.authManager.signOut(
                                    context = context,
                                    onBeforeSignOut = { app.userSyncRepository?.stopSync() }
                                )
                            }
                        },
                        onSyncNow = { app.userSyncRepository?.triggerManualSync() },
                        onDismissAuthError = { app.authManager.clearError() },
                        savedWatchlistCount = watchlistState.activeList?.items?.size ?: 0,
                        activeAlertsCount = chartsState.allAlerts.count { it.active },
                        feeds = feeds,
                        themeMode = chartsState.settings.themeMode,
                        onSelectThemeMode = { mode ->
                            scope.launch { app.settingsDataStore.setThemeMode(mode) }
                        },
                        textScale = chartsState.settings.textScale,
                        onSelectTextScale = { scale ->
                            scope.launch { app.settingsDataStore.setTextScale(scale) }
                        },
                        onNavigateHome = { navController.navigate(Routes.HOME) },
                        onNavigateWatchlist = { navigateTab(Routes.WATCHLIST) },
                        onNavigateCharts = { navigateTab(Routes.CHARTS) },
                        onNavigateSignals = { navigateTab(Routes.SIGNALS) },
                        onOpenAlertsPanel = {
                            openAlertsTrigger++
                            navigateTab(Routes.CHARTS)
                        },
                        onRefreshFeeds = { app.marketRepository.refreshAllLoadedOrCore() }
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        rows = watchlistState.rows,
                        activeAlerts = chartsState.allAlerts.filter { it.active },
                        onBack = { navController.popBackStack() },
                        onOpenCharts = { navigateTab(Routes.CHARTS) },
                        onOpenWatchlist = { navigateTab(Routes.WATCHLIST) },
                        onOpenInstrumentChart = { inst ->
                            chartsVm.selectInstrument(inst)
                            navigateTab(Routes.CHARTS)
                        }
                    )
                }
            }

            // Real-time Triggered Alert Banner Overlay
            AnimatedVisibility(
                visible = triggeredBanner != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                triggeredBanner?.let { ev ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(YcCardElevated)
                            .border(1.dp, YcAmber, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = YcAmber, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Alert Triggered · ${ev.symbolLabel}", color = YcAmberSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "${ev.condition.label} ${ExchangeCatalogData.formatPrice(ev.targetPrice, ev.decimals)} (hit ${ExchangeCatalogData.formatPrice(ev.hitPrice, ev.decimals)})",
                                color = YcInk,
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = { triggeredBanner = null }) {
                            Text("OK", color = YcAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
