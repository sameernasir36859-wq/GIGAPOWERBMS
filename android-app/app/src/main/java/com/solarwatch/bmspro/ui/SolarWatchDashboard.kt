package com.solarwatch.bmspro.ui

import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.solarwatch.bmspro.alarm.AlarmPlaybackState
import com.solarwatch.bmspro.alarm.LowBatteryAlarmConfig
import com.solarwatch.bmspro.alarm.LowBatteryAlarmState
import com.solarwatch.bmspro.data.offline.DurableQueueStats
import com.solarwatch.bmspro.protocol.AndroidBmsParamSpec
import com.solarwatch.bmspro.protocol.AndroidBmsParameterCatalog
import com.solarwatch.bmspro.protocol.AndroidConfigCategory
import com.solarwatch.bmspro.protocol.AndroidParamDataType
import com.solarwatch.bmspro.protocol.JkProtocolVersion
import com.solarwatch.bmspro.safety.Chemistry
import com.solarwatch.bmspro.safety.SafetyCheckResult
import com.solarwatch.bmspro.safety.SafetyEngine
import com.solarwatch.bmspro.service.RemoteFirebaseMonitorService
import com.solarwatch.bmspro.sync.GoogleSignInHelper
import com.solarwatch.bmspro.sync.GoogleSignInResult
import com.solarwatch.bmspro.sync.RemoteCommandRecord
import com.solarwatch.bmspro.sync.RemoteDashboardSnapshot
import com.solarwatch.bmspro.sync.RemoteFirebaseDashboardRepository
import com.solarwatch.bmspro.sync.RemoteFreshnessEvaluator
import com.solarwatch.bmspro.sync.RemoteGatewayDevice
import com.solarwatch.bmspro.ui.components.AppSectionKeys
import com.solarwatch.bmspro.ui.components.BatteryAnalyticsScreen
import com.solarwatch.bmspro.ui.components.BatteryHealthCard
import com.solarwatch.bmspro.ui.components.BatteryHealthEvaluator
import com.solarwatch.bmspro.ui.components.BatteryHealthStatus
import com.solarwatch.bmspro.ui.components.CellMatrixGridCard
import com.solarwatch.bmspro.ui.components.CollapsibleSectionCard
import com.solarwatch.bmspro.ui.components.ConfigCommandCenterSection
import com.solarwatch.bmspro.ui.components.DataHealthLevel
import com.solarwatch.bmspro.ui.components.EnergyAnalyticsSuite
import com.solarwatch.bmspro.ui.components.EstimatedBatteryRuntimeEvaluator
import com.solarwatch.bmspro.ui.components.EstimatedBatteryRuntimeState
import com.solarwatch.bmspro.ui.components.EstimatedRuntimeStatus
import com.solarwatch.bmspro.ui.components.FirebaseUsagePanel
import com.solarwatch.bmspro.ui.components.LiveDataHealthCard
import com.solarwatch.bmspro.ui.components.LiveDataHealthEvaluator
import com.solarwatch.bmspro.ui.components.DEFAULT_ENERGY_FLOW_DEADBAND_A
import com.solarwatch.bmspro.ui.components.LiveEnergyFlowHeroCard
import com.solarwatch.bmspro.ui.components.LocalSectionCollapseController
import com.solarwatch.bmspro.ui.components.PersistentSectionAlert
import com.solarwatch.bmspro.ui.components.ScreenSectionControlsBar
import com.solarwatch.bmspro.ui.components.SectionCollapseController
import com.solarwatch.bmspro.ui.components.SectionCollapsePreferences
import com.solarwatch.bmspro.ui.components.ThemeSettingsCard
import com.solarwatch.bmspro.ui.components.UpdateAvailableBanner
import com.solarwatch.bmspro.ui.components.UpdateCenterCard
import com.solarwatch.bmspro.update.AppUpdateCoordinator
import com.solarwatch.bmspro.update.UpdateCheckStatus
import com.solarwatch.bmspro.ui.theme.GigaPowerThemeId
import com.solarwatch.bmspro.ui.theme.GigaPowerThemes
import com.solarwatch.bmspro.ui.theme.GraphPreferences
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import com.solarwatch.bmspro.ui.theme.UiPreferencesRepository
import com.solarwatch.bmspro.ui.navigation.CustomizeDashboardScreen
import com.solarwatch.bmspro.ui.navigation.DashboardNavigationPolicy
import com.solarwatch.bmspro.ui.navigation.DashboardSectionId
import com.solarwatch.bmspro.ui.navigation.LocalNavigationLayoutController
import com.solarwatch.bmspro.ui.navigation.NavigationLayoutController
import com.solarwatch.bmspro.ui.navigation.NavigationPreferencesRepository
import com.solarwatch.bmspro.ui.navigation.NavigationRegistry
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun iconForSectionId(sectionId: String): ImageVector = when (sectionId) {
    DashboardSectionId.OVERVIEW -> Icons.Rounded.Dashboard
    DashboardSectionId.CELLS -> Icons.Rounded.GridView
    DashboardSectionId.HISTORY -> Icons.Rounded.History
    DashboardSectionId.BATTERY_ANALYTICS -> Icons.Rounded.Analytics
    DashboardSectionId.CONTROLS -> Icons.Rounded.PowerSettingsNew
    DashboardSectionId.CONFIG -> Icons.Rounded.Settings
    DashboardSectionId.CONNECTION -> Icons.Rounded.Wifi
    DashboardSectionId.GATEWAY -> Icons.Rounded.Router
    DashboardSectionId.USAGE -> Icons.Rounded.BarChart
    DashboardSectionId.ALARMS -> Icons.Rounded.NotificationsActive
    DashboardSectionId.MORE -> Icons.Rounded.MoreHoriz
    else -> Icons.Rounded.Dashboard
}

@Composable
fun SolarWatchDashboardRoot(
    remoteRepo: RemoteFirebaseDashboardRepository,
    updateCoordinator: AppUpdateCoordinator? = null,
    openUpdateCenterSignal: Int = 0,
    onShareDiagnosticReport: (String) -> Unit,
    onCopyDiagnosticReport: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickAlarmSound: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    onRequestInstallPermission: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolvedUpdater = remember(context, updateCoordinator) {
        updateCoordinator ?: AppUpdateCoordinator.getInstance(context)
    }
    val updateState by resolvedUpdater.state.collectAsState()
    val snap by remoteRepo.snapshot.collectAsState()
    val alarmManager = remoteRepo.alarmManager
    val alarmConfig by alarmManager.config.collectAsState()
    val alarmState by alarmManager.state.collectAsState()
    val alarmPlayback by alarmManager.playbackState.collectAsState()
    val selectedSoundTitle by alarmManager.selectedSoundTitle.collectAsState()
    val alarmSyncMessage by alarmManager.lastSyncMessage.collectAsState()
    val monitorServiceRunning by RemoteFirebaseMonitorService.isRunning.collectAsState()

    val uiPrefs = remember(context) { UiPreferencesRepository(context) }
    var activeThemeId by remember { mutableStateOf(uiPrefs.loadThemeId()) }
    var graphConfig by remember { mutableStateOf(uiPrefs.loadGraphPreferences()) }
    val navController = remember(context) {
        NavigationLayoutController(NavigationPreferencesRepository(context))
    }
    var activeSectionId by remember {
        mutableStateOf(
            if (openUpdateCenterSignal > 0) DashboardSectionId.CONFIG else DashboardSectionId.OVERVIEW
        )
    }
    var isCustomizingNavigation by remember { mutableStateOf(false) }
    val activeSectionDef = NavigationRegistry.findById(activeSectionId)
        ?: NavigationRegistry.requireById(DashboardSectionId.OVERVIEW)
    val visibleBottomIds = remember(navController.config) {
        DashboardNavigationPolicy.visibleBottomBarIds(navController.config)
    }
    val visibleMoreIds = remember(navController.config) {
        DashboardNavigationPolicy.visibleMoreMenuIds(navController.config)
    }

    LaunchedEffect(openUpdateCenterSignal) {
        if (openUpdateCenterSignal > 0) {
            isCustomizingNavigation = false
            activeSectionId = DashboardSectionId.CONFIG
        }
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var nowWallMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var autoStartBoot by remember { mutableStateOf(alarmManager.isAutoStartOnBootEnabled()) }
    val batteryExempt = remember(nowWallMs / 5000L) {
        RemoteFirebaseMonitorService.isBatteryOptimizationExempt(context)
    }
    val oemGuidance = remember(batteryExempt) {
        RemoteFirebaseMonitorService.oemBackgroundGuidance(context)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowWallMs = System.currentTimeMillis()
        }
    }

    // Back priority: close drawer -> close Customize Dashboard -> return to Overview -> exit.
    BackHandler(enabled = drawerState.isOpen || isCustomizingNavigation || activeSectionId != DashboardSectionId.OVERVIEW) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            isCustomizingNavigation -> isCustomizingNavigation = false
            else -> activeSectionId = DashboardSectionId.OVERVIEW
        }
    }

    val palette = GigaPowerThemes.paletteFor(activeThemeId)
    val view = LocalView.current
    SideEffect {
        val window = generateSequence(view.context) { ctx ->
            if (ctx is ContextWrapper) ctx.baseContext else null
        }.filterIsInstance<Activity>().firstOrNull()?.window
        if (window != null) {
            window.statusBarColor = palette.surface.toArgb()
            window.navigationBarColor = palette.surface.toArgb()
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !palette.isDark
            insets.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    val serverNowMs = nowWallMs + snap.rtdbServerOffsetMs
    val gatewayHealth = snap.gatewayHealth(serverNowMs)
    val freshness = snap.freshness(serverNowMs)

    val sectionController = remember(context) {
        SectionCollapseController(SectionCollapsePreferences(context))
    }

    CompositionLocalProvider(
        LocalGigaPowerPalette provides palette,
        LocalSectionCollapseController provides sectionController,
        LocalNavigationLayoutController provides navController
    ) {
        MaterialTheme(colorScheme = palette.toMaterialColorScheme()) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = palette.surface,
                        drawerContentColor = palette.textPrimary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "GIGAPOWERBMS",
                                        color = palette.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "Remote Firebase Client · No Direct BLE",
                                        color = palette.accent,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        isCustomizingNavigation = true
                                        scope.launch { drawerState.close() }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "Customize Dashboard",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))

                            Text(
                                text = "MORE MENU",
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                            if (visibleMoreIds.isEmpty()) {
                                Text(
                                    text = "All sections are currently on your Bottom Navigation bar.",
                                    color = palette.textMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            } else {
                                visibleMoreIds.forEach { sectionId ->
                                    val def = NavigationRegistry.requireById(sectionId)
                                    NavigationDrawerItem(
                                        label = { Text(def.fullTitle, fontSize = 13.sp, maxLines = 1) },
                                        icon = {
                                            Icon(
                                                iconForSectionId(sectionId),
                                                contentDescription = def.fullTitle,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        selected = !isCustomizingNavigation && activeSectionId == sectionId,
                                        onClick = {
                                            isCustomizingNavigation = false
                                            activeSectionId = sectionId
                                            scope.launch { drawerState.close() }
                                        }
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                            Text(
                                text = "DASHBOARD",
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("Customize Dashboard", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                icon = {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "Customize Dashboard",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                selected = isCustomizingNavigation,
                                onClick = {
                                    isCustomizingNavigation = true
                                    scope.launch { drawerState.close() }
                                }
                            )
                            NavigationDrawerItem(
                                label = { Text("App Updates & About", fontSize = 13.sp, maxLines = 1) },
                                icon = {
                                    Icon(
                                        Icons.Rounded.SystemUpdate,
                                        contentDescription = "App Updates & About",
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                selected = false,
                                onClick = {
                                    isCustomizingNavigation = false
                                    activeSectionId = DashboardSectionId.CONFIG
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    }
                }
            ) {
                Scaffold(
                    containerColor = palette.canvas,
                    topBar = {
                        RemoteDashboardHeader(
                            snap = snap,
                            sectionTitle = if (isCustomizingNavigation) "Customize Dashboard" else activeSectionDef.fullTitle,
                            gatewayOnline = gatewayHealth.isOnline,
                            gatewayLabel = gatewayHealth.label,
                            freshness = freshness,
                            alarmPlaying = alarmPlayback.isPlaying,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onStopAlarm = {
                                alarmManager.stopActiveAlarm(snap.selectedDeviceId, markAcknowledged = true)
                            }
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = palette.surface,
                            contentColor = palette.textPrimary
                        ) {
                            visibleBottomIds.forEach { sectionId ->
                                val def = NavigationRegistry.requireById(sectionId)
                                NavigationBarItem(
                                    selected = !isCustomizingNavigation && activeSectionId == sectionId,
                                    onClick = {
                                        isCustomizingNavigation = false
                                        activeSectionId = sectionId
                                    },
                                    icon = {
                                        Icon(
                                            iconForSectionId(sectionId),
                                            contentDescription = def.fullTitle,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            def.shortLabel,
                                            fontSize = if (visibleBottomIds.size >= 6) 8.sp else 9.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                            val secondarySelected = isCustomizingNavigation || activeSectionId !in visibleBottomIds
                            NavigationBarItem(
                                selected = secondarySelected,
                                onClick = { scope.launch { drawerState.open() } },
                                icon = { Icon(Icons.Rounded.MoreHoriz, contentDescription = "More sections", modifier = Modifier.size(20.dp)) },
                                label = {
                                    Text(
                                        "More",
                                        fontSize = if (visibleBottomIds.size >= 6) 8.sp else 9.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.canvas)
                            .padding(innerPadding)
                    ) {
                        if (isCustomizingNavigation) {
                            CustomizeDashboardScreen(
                                controller = navController,
                                iconForSection = ::iconForSectionId,
                                onBack = { isCustomizingNavigation = false },
                                onOpenSection = { sectionId ->
                                    isCustomizingNavigation = false
                                    activeSectionId = sectionId
                                }
                            )
                        } else {
                        val scrollState = rememberScrollState()
                        LaunchedEffect(activeSectionId) {
                            scrollState.scrollTo(0)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (alarmPlayback.isPlaying) {
                                ActiveAlarmBanner(
                                    playback = alarmPlayback,
                                    onStop = {
                                        alarmManager.stopActiveAlarm(snap.selectedDeviceId, markAcknowledged = true)
                                    }
                                )
                            }

                            if (updateState.shouldShowBanner && activeSectionId != DashboardSectionId.CONFIG) {
                                UpdateAvailableBanner(
                                    state = updateState,
                                    onUpdateNow = {
                                        resolvedUpdater.startDownloadAndInstall(onRequestInstallPermission)
                                    },
                                    onOpenDetails = { activeSectionId = DashboardSectionId.CONFIG },
                                    onDismiss = { resolvedUpdater.dismissBannerForCurrentRelease() }
                                )
                            }

                            val activeSectionKeys = when (activeSectionId) {
                                DashboardSectionId.OVERVIEW -> AppSectionKeys.OVERVIEW_ALL
                                DashboardSectionId.CELLS -> AppSectionKeys.CELLS_ALL
                                DashboardSectionId.HISTORY -> AppSectionKeys.HISTORY_ALL
                                DashboardSectionId.BATTERY_ANALYTICS -> AppSectionKeys.ANALYTICS_ALL
                                DashboardSectionId.CONTROLS -> AppSectionKeys.CONTROLS_ALL
                                DashboardSectionId.CONFIG -> AppSectionKeys.CONFIG_ALL
                                DashboardSectionId.CONNECTION -> AppSectionKeys.CONNECTION_ALL
                                DashboardSectionId.GATEWAY -> AppSectionKeys.GATEWAY_ALL
                                DashboardSectionId.USAGE -> AppSectionKeys.USAGE_ALL
                                DashboardSectionId.ALARMS -> AppSectionKeys.ALARMS_ALL
                                else -> AppSectionKeys.OVERVIEW_ALL
                            }
                            ScreenSectionControlsBar(
                                screenTitle = activeSectionDef.fullTitle,
                                sectionKeys = activeSectionKeys
                            )

                            when (activeSectionId) {
                                DashboardSectionId.OVERVIEW -> {
                                    DashboardTabContent(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        graphConfig = graphConfig,
                                        alarmConfig = alarmConfig,
                                        alarmState = alarmState,
                                        alarmPlayback = alarmPlayback,
                                        selectedSoundTitle = selectedSoundTitle,
                                        onUpdateGraph = { next ->
                                            graphConfig = next
                                            uiPrefs.saveGraphPreferences(next)
                                        },
                                        onRefreshHistory = { remoteRepo.loadHistoryNow() },
                                        onOpenAlarmSettings = { activeSectionId = DashboardSectionId.ALARMS },
                                        onTestAlarm = {
                                            alarmManager.startTestAlarmSound(
                                                deviceId = snap.selectedDeviceId,
                                                currentSocPercent = snap.latestTelemetry?.socPercent?.roundToInt(),
                                                packVoltageV = snap.latestTelemetry?.packVoltageV
                                            )
                                        },
                                        onStopAlarm = {
                                            alarmManager.stopActiveAlarm(snap.selectedDeviceId, markAcknowledged = true)
                                        }
                                    )
                                }

                                DashboardSectionId.CELLS -> {
                                    CellMatrixTab(snap = snap, serverNowMs = serverNowMs)
                                }

                                DashboardSectionId.HISTORY -> {
                                    HistoryAndExportsTab(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        graphConfig = graphConfig,
                                        onUpdateGraph = { next ->
                                            graphConfig = next
                                            uiPrefs.saveGraphPreferences(next)
                                        },
                                        onRefreshHistory = { remoteRepo.loadHistoryNow() },
                                        onShareExport = onShareDiagnosticReport,
                                        onCopyExport = onCopyDiagnosticReport
                                    )
                                }

                                DashboardSectionId.BATTERY_ANALYTICS -> {
                                    BatteryAnalyticsScreen(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        onRefreshHistory = { remoteRepo.loadHistoryNow() },
                                        lowSocThresholdPercent = alarmConfig.thresholdSoc
                                    )
                                }

                                DashboardSectionId.CONTROLS -> {
                                    RemoteControlsTab(
                                        snap = snap,
                                        gatewayOnline = gatewayHealth.isOnline,
                                        onDispatchCommand = { paramId, targetName, prevVal, nextVal ->
                                            remoteRepo.submitRemoteCommand(paramId, targetName, prevVal, nextVal)
                                        }
                                    )
                                }

                                DashboardSectionId.CONFIG -> {
                                    CollapsibleSectionCard(
                                        sectionKey = AppSectionKeys.CONFIG_APP_UPDATES,
                                        title = "App Updates & About",
                                        summary = "v${updateState.installedVersionName} (code ${updateState.installedVersionCode}) · ${updateState.checkStatus.name}",
                                        badgeText = if (updateState.checkStatus == UpdateCheckStatus.UPDATE_AVAILABLE) "UPDATE" else "APP",
                                        badgeColor = if (updateState.checkStatus == UpdateCheckStatus.UPDATE_AVAILABLE) palette.warning else palette.accent,
                                        contentPadding = 10.dp,
                                        persistentAlertContent = when {
                                            updateState.checkStatus == UpdateCheckStatus.UPDATE_AVAILABLE && updateState.availableRelease != null -> {
                                                {
                                                    PersistentSectionAlert(
                                                        text = "Update available: v${updateState.availableRelease?.versionName} (code ${updateState.availableRelease?.versionCode}).",
                                                        accentColor = palette.warning
                                                    )
                                                }
                                            }
                                            updateState.checkStatus == UpdateCheckStatus.ERROR -> {
                                                {
                                                    PersistentSectionAlert(
                                                        text = "Update check error: ${updateState.statusMessage}",
                                                        accentColor = palette.danger
                                                    )
                                                }
                                            }
                                            else -> null
                                        }
                                    ) {
                                        UpdateCenterCard(
                                            state = updateState,
                                            onCheckNow = { resolvedUpdater.checkForUpdates(manual = true) },
                                            onUpdateNow = { resolvedUpdater.startDownloadAndInstall(onRequestInstallPermission) },
                                            onRetryInstall = { resolvedUpdater.retryInstallIfReady(onRequestInstallPermission) },
                                            onCancelDownload = { resolvedUpdater.cancelDownload() },
                                            onGrantInstallPermission = onRequestInstallPermission,
                                            onToggleAutoCheck = { enabled -> resolvedUpdater.setAutoCheckEnabled(enabled) },
                                            onRunBuild4Diagnostic = { resolvedUpdater.runBuild4Diagnostic() },
                                            onClearDiagnostic = { resolvedUpdater.clearDiagnosticReport() }
                                        )
                                    }
                                    RemoteConfigControlTab(
                                        snap = snap,
                                        gatewayOnline = gatewayHealth.isOnline,
                                        onDispatchCommand = { paramId, targetName, prevVal, nextVal ->
                                            remoteRepo.submitRemoteCommand(paramId, targetName, prevVal, nextVal)
                                        }
                                    )
                                    CollapsibleSectionCard(
                                        sectionKey = AppSectionKeys.CONFIG_THEME_CLOCK,
                                        title = "Appearance & Theme",
                                        summary = "Theme: ${activeThemeId.displayName}",
                                        badgeText = "UI",
                                        badgeColor = palette.accent2,
                                        contentPadding = 10.dp
                                    ) {
                                        ThemeSettingsCard(
                                            activeThemeId = activeThemeId,
                                            onSelectTheme = { next ->
                                                activeThemeId = next
                                                uiPrefs.saveThemeId(next)
                                            }
                                        )
                                    }
                                }

                                DashboardSectionId.CONNECTION -> {
                                    ConnectionTab(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        onSignIn = {
                                            scope.launch {
                                                remoteRepo.setAuthBusy(true)
                                                when (val res = GoogleSignInHelper.signInWithGoogle(context)) {
                                                    is GoogleSignInResult.Success -> remoteRepo.setAuthBusy(false)
                                                    is GoogleSignInResult.Cancelled -> remoteRepo.setAuthBusy(false)
                                                    is GoogleSignInResult.Error -> remoteRepo.setAuthBusy(false, res.message)
                                                }
                                            }
                                        },
                                        onSignOut = {
                                            scope.launch {
                                                remoteRepo.setAuthBusy(true)
                                                GoogleSignInHelper.signOut(context)
                                                remoteRepo.setAuthBusy(false)
                                            }
                                        },
                                        onRefreshAuth = { remoteRepo.refreshAuthVerification() },
                                        onRefreshDevices = { remoteRepo.refreshDiscoveryAndHistory() },
                                        onSelectDevice = { id, name -> remoteRepo.selectGatewayDevice(id, name) }
                                    )
                                }

                                DashboardSectionId.GATEWAY -> {
                                    GatewayMonitorTab(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        activeThemeId = activeThemeId,
                                        onSelectTheme = { next ->
                                            activeThemeId = next
                                            uiPrefs.saveThemeId(next)
                                        },
                                        onRefreshGateway = { remoteRepo.refreshDiscoveryAndHistory() }
                                    )
                                    DiagnosticsTab(
                                        snap = snap,
                                        serverNowMs = serverNowMs,
                                        monitorServiceRunning = monitorServiceRunning,
                                        batteryExempt = batteryExempt,
                                        autoStartBoot = autoStartBoot,
                                        reportText = remember(snap, serverNowMs / 5000L, monitorServiceRunning, batteryExempt, autoStartBoot) {
                                            remoteRepo.buildDiagnosticReport()
                                        },
                                        onShare = onShareDiagnosticReport,
                                        onCopy = onCopyDiagnosticReport
                                    )
                                }

                                DashboardSectionId.USAGE -> {
                                    FirebaseUsagePanel(
                                        usageTracker = remoteRepo.usageTracker,
                                        queueStats = DurableQueueStats()
                                    )
                                }

                                DashboardSectionId.ALARMS -> {
                                    AlarmSettingsTab(
                                        alarmConfig = alarmConfig,
                                        alarmState = alarmState,
                                        alarmPlayback = alarmPlayback,
                                        selectedSoundTitle = selectedSoundTitle,
                                        alarmSyncMessage = alarmSyncMessage,
                                        volumeInfo = alarmManager.resolveAlarmVolumeInfo(),
                                        hasNotifPermission = alarmManager.hasNotificationPermission(),
                                        monitorServiceRunning = monitorServiceRunning,
                                        batteryExempt = batteryExempt,
                                        autoStartBoot = autoStartBoot,
                                        fcmStatusMessage = snap.fcmStatusMessage,
                                        oemBackgroundGuidance = oemGuidance,
                                        onSaveAlarmConfig = { next ->
                                            val saved = alarmManager.saveConfig(snap.selectedDeviceId, next)
                                            snap.selectedDeviceId?.let { id ->
                                                remoteRepo.syncLowBatteryAlarmConfig(id, saved)
                                            }
                                        },
                                        onPickAlarmSound = onPickAlarmSound,
                                        onTestAlarm = {
                                            alarmManager.startTestAlarmSound(
                                                deviceId = snap.selectedDeviceId,
                                                currentSocPercent = snap.latestTelemetry?.socPercent?.roundToInt(),
                                                packVoltageV = snap.latestTelemetry?.packVoltageV
                                            )
                                        },
                                        onStopAlarm = {
                                            alarmManager.stopActiveAlarm(snap.selectedDeviceId, markAcknowledged = true)
                                        },
                                        onOpenSoundSettings = onOpenSoundSettings,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        onOpenNotificationSettings = onOpenNotificationSettings,
                                        onOpenAppSettings = onOpenAppSettings,
                                        onToggleAutoStartOnBoot = { enabled ->
                                            alarmManager.setAutoStartOnBootEnabled(enabled)
                                            autoStartBoot = enabled
                                        },
                                        onEnsureMonitorService = {
                                            RemoteFirebaseMonitorService.ensureStarted(context)
                                        },
                                        onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                                        onOpenBatterySettings = onOpenBatterySettings
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteDashboardHeader(
    snap: RemoteDashboardSnapshot,
    sectionTitle: String,
    gatewayOnline: Boolean,
    gatewayLabel: String,
    freshness: com.solarwatch.bmspro.sync.RemoteFreshnessInfo,
    alarmPlaying: Boolean,
    onOpenDrawer: () -> Unit,
    onStopAlarm: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val cloudColor = when {
        !snap.auth.signedIn || !snap.auth.emailVerified -> p.warning
        snap.rtdbConnected -> p.positive
        snap.firestoreStatus == "Connected" || snap.firestoreStatus == "Fallback Active" -> p.accent
        else -> p.danger
    }
    val cloudLabel = when {
        !snap.auth.signedIn -> "AUTH REQUIRED"
        !snap.auth.emailVerified -> "VERIFY EMAIL"
        snap.rtdbConnected -> "FIREBASE LIVE"
        snap.firestoreStatus == "Fallback Active" -> "FIRESTORE"
        else -> "CLOUD OFFLINE"
    }
    val gwColor = if (gatewayOnline) p.positive else p.danger
    val freshColor = when (freshness.state) {
        TelemetryFreshnessState.LIVE_DATA -> p.positive
        TelemetryFreshnessState.STALE -> p.warning
        TelemetryFreshnessState.WAITING -> p.accent
        TelemetryFreshnessState.DISCONNECTED -> p.textMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu", tint = p.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sectionTitle,
                    color = p.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("GIGAPOWERBMS · Remote Cloud")
                        snap.selectedDeviceName?.takeIf { it.isNotBlank() }?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    color = p.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (alarmPlaying) {
                Button(
                    onClick = onStopAlarm,
                    colors = ButtonDefaults.buttonColors(containerColor = p.danger, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("STOP", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            } else {
                Icon(
                    imageVector = if (snap.rtdbConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = cloudLabel,
                    tint = cloudColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusChip(text = cloudLabel, color = cloudColor)
            StatusChip(text = gatewayLabel, color = gwColor)
            StatusChip(text = freshness.state.badgeLabel, color = freshColor)
        }
        HorizontalDivider(color = p.border)
    }
}

@Composable
private fun ActiveAlarmBanner(
    playback: AlarmPlaybackState,
    onStop: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    Card(
        colors = CardDefaults.cardColors(containerColor = p.danger.copy(alpha = 0.16f)),
        border = BorderStroke(1.5.dp, p.danger)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = p.danger)
                Column {
                    Text(
                        text = if (playback.isTest) "TESTING ALARM SOUND" else "LOW BATTERY SOC ALARM",
                        color = p.danger,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = playback.statusMessage,
                        color = p.textPrimary,
                        fontSize = 10.sp,
                        maxLines = 2
                    )
                }
            }
            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(containerColor = p.danger, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Stop Alarm", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun DashboardTabContent(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    graphConfig: GraphPreferences,
    alarmConfig: LowBatteryAlarmConfig,
    alarmState: LowBatteryAlarmState,
    alarmPlayback: AlarmPlaybackState,
    selectedSoundTitle: String,
    onUpdateGraph: (GraphPreferences) -> Unit,
    onRefreshHistory: () -> Unit,
    onOpenAlarmSettings: () -> Unit,
    onTestAlarm: () -> Unit,
    onStopAlarm: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)
    val telemetry = snap.latestTelemetry
    val socInt = telemetry?.socPercent?.roundToInt()?.coerceIn(0, 100)
    val currentA = telemetry?.packCurrentA
    val isCharging = (currentA ?: 0.0) > DEFAULT_ENERGY_FLOW_DEADBAND_A
    val isDischarging = (currentA ?: 0.0) < -DEFAULT_ENERGY_FLOW_DEADBAND_A
    val hasFault = (telemetry?.alarmCount ?: 0) > 0
    val cycleDisplay = snap.cycleDisplay(serverNowMs)

    // 1. Live Energy Flow & Animated Battery Hero Centerpiece
    val flowSummary = buildString {
        append(socInt?.let { "$it% SOC" } ?: "SOC --")
        telemetry?.packVoltageV?.takeIf { it.isFinite() }?.let {
            append(" · ").append(String.format(Locale.US, "%.2fV", it))
        }
        currentA?.takeIf { it.isFinite() }?.let {
            append(" · ").append(String.format(Locale.US, "%+.2fA", it))
        }
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_LIVE_FLOW,
        title = "Live Energy Flow",
        summary = flowSummary,
        badgeText = when {
            isCharging -> "CHARGING"
            isDischarging -> "DISCHARGING"
            telemetry != null -> "IDLE"
            else -> "WAIT"
        },
        badgeColor = when {
            isCharging -> p.positive
            isDischarging -> p.accent
            else -> p.textMuted
        },
        borderColor = if (hasFault) p.danger.copy(alpha = 0.6f) else p.border,
        contentPadding = 8.dp,
        persistentAlertContent = if (hasFault) {
            {
                PersistentSectionAlert(
                    text = "JK BMS reports ${telemetry?.alarmCount ?: 0} active alarm(s).",
                    accentColor = p.danger
                )
            }
        } else null
    ) {
        LiveEnergyFlowHeroCard(
            telemetry = telemetry,
            gatewayHealth = gw,
            freshness = fresh,
            rtdbConnected = snap.rtdbConnected,
            cycleDisplay = cycleDisplay,
            serverNowMs = serverNowMs,
            historySamples = snap.historySamples,
            currentDeadbandA = DEFAULT_ENERGY_FLOW_DEADBAND_A
        )
    }

    // 2. Physical JK BMS Battery Cycle Count (directly beneath Live Energy Flow)
    val cycleAccent = when (cycleDisplay.statusKind) {
        BatteryCycleStatusKind.ACTUAL_LIVE -> p.positive
        BatteryCycleStatusKind.LAST_KNOWN -> p.accent
        BatteryCycleStatusKind.COMMUNICATION_FAILURE -> p.danger
        BatteryCycleStatusKind.UNAVAILABLE -> p.textMuted
    }
    val cycleBadgeText = when (cycleDisplay.statusKind) {
        BatteryCycleStatusKind.ACTUAL_LIVE -> "BMS LIVE"
        BatteryCycleStatusKind.LAST_KNOWN -> "LAST KNOWN"
        BatteryCycleStatusKind.COMMUNICATION_FAILURE -> "COMM ERR"
        BatteryCycleStatusKind.UNAVAILABLE -> "UNAVAILABLE"
    }
    val cycleSummary = if (cycleDisplay.value != null) {
        "${cycleDisplay.valueText} cycles · JK BMS"
    } else {
        "Unavailable · JK BMS"
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_CYCLE_COUNT,
        title = "Battery Cycle Count",
        summary = cycleSummary,
        badgeText = cycleBadgeText,
        badgeColor = cycleAccent,
        icon = Icons.Rounded.Sync,
        iconTint = cycleAccent,
        borderColor = if (cycleDisplay.statusKind == BatteryCycleStatusKind.COMMUNICATION_FAILURE) {
            p.danger.copy(alpha = 0.5f)
        } else {
            p.border
        },
        contentPadding = 10.dp
    ) {
        BatteryCycleCountCard(cycleDisplay = cycleDisplay)
    }

    // 3. Estimated Battery Runtime (directly beneath Battery Cycle Count)
    val selectedDeviceMeta = snap.discoveredDevices.firstOrNull { it.deviceId == snap.selectedDeviceId }
    val runtimeState = remember(
        telemetry,
        gw.isOnline,
        fresh.state,
        snap.activeConfig,
        selectedDeviceMeta,
        snap.historySamples,
        serverNowMs / 5000L
    ) {
        EstimatedBatteryRuntimeEvaluator.evaluate(
            telemetry = telemetry,
            gatewayOnline = gw.isOnline,
            freshnessState = fresh.state,
            activeConfig = snap.activeConfig,
            selectedDevice = selectedDeviceMeta,
            historySamples = snap.historySamples,
            nowMs = serverNowMs,
            deadbandA = DEFAULT_ENERGY_FLOW_DEADBAND_A
        )
    }
    val runtimeAccent = when (runtimeState.status) {
        EstimatedRuntimeStatus.DISCHARGING_ESTIMATE -> p.accent
        EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE -> p.warning
        EstimatedRuntimeStatus.CHARGING -> p.positive
        EstimatedRuntimeStatus.IDLE -> p.textMuted
        EstimatedRuntimeStatus.STALE -> p.warning
        EstimatedRuntimeStatus.OFFLINE -> p.danger
        EstimatedRuntimeStatus.WAITING -> p.textMuted
    }
    val runtimeSummary = when {
        runtimeState.hasEstimate -> "${runtimeState.primaryText} (Est.) · ${runtimeState.detailLine ?: "JK BMS"}"
        else -> runtimeState.primaryText
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_ESTIMATED_RUNTIME,
        title = "Estimated Battery Runtime",
        summary = runtimeSummary,
        badgeText = runtimeState.status.badgeText,
        badgeColor = runtimeAccent,
        icon = Icons.Rounded.Schedule,
        iconTint = runtimeAccent,
        borderColor = when (runtimeState.status) {
            EstimatedRuntimeStatus.OFFLINE -> p.danger.copy(alpha = 0.5f)
            EstimatedRuntimeStatus.STALE -> p.warning.copy(alpha = 0.5f)
            else -> p.border
        },
        contentPadding = 10.dp
    ) {
        EstimatedBatteryRuntimeCard(runtimeState = runtimeState)
    }

    // 5. Compact Audible SOC Alarm Strip
    val alarmActive = alarmState.triggered && !alarmState.acknowledged
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_ALARM_STRIP,
        title = "Low-SOC Alarm Status",
        summary = if (alarmConfig.enabled) "<= ${alarmConfig.thresholdSoc}% · $selectedSoundTitle" else "Disabled",
        badgeText = if (alarmPlayback.isPlaying) "RINGING" else if (alarmConfig.enabled) "ARMED" else "OFF",
        badgeColor = if (alarmPlayback.isPlaying || alarmActive) p.danger else if (alarmConfig.enabled) p.positive else p.textMuted,
        borderColor = if (alarmActive || alarmPlayback.isPlaying) p.danger else p.border,
        contentPadding = 10.dp,
        persistentAlertContent = if (alarmActive || alarmPlayback.isPlaying) {
            {
                PersistentSectionAlert(
                    text = if (alarmPlayback.isPlaying) "LOW-BATTERY ALARM RINGING — tap Stop to silence." else "Low-SOC alarm triggered (<= ${alarmConfig.thresholdSoc}%).",
                    accentColor = p.danger
                )
            }
        } else null
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = p.inset),
            border = BorderStroke(1.dp, if (alarmActive) p.danger else p.border),
            modifier = Modifier.clickable { onOpenAlarmSettings() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (alarmConfig.enabled) {
                            "SOC Alarm Active · <= ${alarmConfig.thresholdSoc}% (re-arm > ${alarmConfig.rearmAboveSoc}%)"
                        } else {
                            "SOC Alarm Disabled"
                        },
                        color = if (alarmConfig.enabled) p.textPrimary else p.textMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Sound: $selectedSoundTitle · Tap to configure",
                        color = p.textMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (alarmPlayback.isPlaying) {
                    Button(
                        onClick = onStopAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = p.danger, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Stop", fontSize = 10.sp) }
                } else {
                    OutlinedButton(
                        onClick = onTestAlarm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Test", fontSize = 10.sp) }
                }
            }
        }
    }

    // 6. Temperatures & MOSFET Status Card
    val mosSummary = buildString {
        append("MOS ").append(telemetry?.mosfetTempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--")
        append(" · CHG ").append(when (telemetry?.chargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" })
        append(" · DSG ").append(when (telemetry?.dischargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" })
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_THERMAL,
        title = "Thermal & Protection Status",
        summary = mosSummary,
        badgeText = if (telemetry?.isBalancingActive == true) "BALANCING" else "OK",
        badgeColor = if (telemetry?.isBalancingActive == true) p.warning else p.positive,
        contentPadding = 12.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "MOSFET",
                    value = telemetry?.mosfetTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                    accent = p.warning
                )
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "TEMP 1",
                    value = telemetry?.batteryTemp1C?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                    accent = p.positive
                )
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "TEMP 2",
                    value = telemetry?.batteryTemp2C?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                    accent = p.accent
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "CHG MOS",
                    value = when (telemetry?.chargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" },
                    accent = if (telemetry?.chargeMosfetOn == true) p.positive else p.danger
                )
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "DSG MOS",
                    value = when (telemetry?.dischargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" },
                    accent = if (telemetry?.dischargeMosfetOn == true) p.accent else p.danger
                )
                KpiBox(
                    modifier = Modifier.weight(1f),
                    label = "BALANCER",
                    value = when (telemetry?.isBalancingActive) {
                        true -> telemetry.balancingCurrentA?.let { String.format(Locale.US, "%.2fA", it) } ?: "ACTIVE"
                        false -> if (telemetry.balancerEnabled == true) "ARMED" else "OFF"
                        null -> "--"
                    },
                    accent = if (telemetry?.isBalancingActive == true) p.warning else p.textMuted
                )
            }
            if (telemetry != null) {
                Text(
                    text = "Gateway BMS link: ${gw.bmsLinkLabel} · Cycle count source: ${cycleDisplay.sourceCaption} (${cycleDisplay.statusLabel})",
                    color = p.textMuted,
                    fontSize = 10.sp
                )
            }
        }
    }

    // 6a. Live Data Health Monitor (event-driven, genuine gateway/BMS/Firebase state)
    val recentTelemetryEvents = remember(snap.selectedDeviceId) {
        mutableStateListOf<Long>()
    }
    LaunchedEffect(snap.selectedDeviceId, snap.packetsReceivedSession, telemetry?.updatedAtMs) {
        val eventTs = telemetry?.updatedAtMs?.takeIf { it > 0L } ?: return@LaunchedEffect
        if (recentTelemetryEvents.lastOrNull() != eventTs) {
            recentTelemetryEvents.add(eventTs)
            val cutoff = serverNowMs - LiveDataHealthEvaluator.DEFAULT_FREQUENCY_WINDOW_MS
            recentTelemetryEvents.removeAll { it < cutoff }
            while (recentTelemetryEvents.size > 60) {
                recentTelemetryEvents.removeAt(0)
            }
        }
    }
    val liveHealth = remember(
        snap,
        serverNowMs,
        recentTelemetryEvents.size,
        recentTelemetryEvents.lastOrNull(),
        gw,
        fresh
    ) {
        LiveDataHealthEvaluator.evaluate(
            snap = snap,
            serverNowMs = serverNowMs,
            recentTelemetryEventTimestampsMs = recentTelemetryEvents.toList(),
            gatewayHealth = gw,
            freshness = fresh
        )
    }
    val liveHealthAlert = liveHealth.overallLevel in setOf(
        DataHealthLevel.WARNING,
        DataHealthLevel.OFFLINE,
        DataHealthLevel.ERROR,
        DataHealthLevel.DISCONNECTED
    )
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_LIVE_HEALTH,
        title = "Live Data Health Monitor",
        summary = "${liveHealth.overallBadgeLabel} · ${fresh.label}",
        badgeText = liveHealth.overallBadgeLabel,
        badgeColor = when (liveHealth.overallLevel) {
            DataHealthLevel.LIVE -> p.positive
            DataHealthLevel.WARNING -> p.warning
            else -> p.danger
        },
        contentPadding = 10.dp,
        persistentAlertContent = if (liveHealthAlert) {
            {
                PersistentSectionAlert(
                    text = liveHealth.overallSummary,
                    accentColor = if (liveHealth.overallLevel == DataHealthLevel.WARNING) p.warning else p.danger
                )
            }
        } else null
    ) {
        LiveDataHealthCard(assessment = liveHealth)
    }

    // 6b. Battery Health & Cell Balance Monitor (genuine 8S telemetry & configured BMS thresholds)
    val healthAssessment = remember(
        telemetry,
        snap.activeConfig,
        gw.isOnline,
        fresh.state,
        isCharging,
        isDischarging
    ) {
        BatteryHealthEvaluator.evaluate(
            telemetry = telemetry,
            activeConfig = snap.activeConfig,
            gatewayOnline = gw.isOnline,
            freshnessState = fresh.state,
            isCharging = isCharging,
            isDischarging = isDischarging
        )
    }
    val batteryHealthAlert = healthAssessment.overallStatus == BatteryHealthStatus.CRITICAL ||
        healthAssessment.overallStatus == BatteryHealthStatus.WARNING
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_BATTERY_HEALTH,
        title = "Battery Health & Cell Balance",
        summary = healthAssessment.deltaMv?.let {
            "${healthAssessment.overallStatus.label} · Δ ${String.format(Locale.US, "%.0f mV", it)}"
        } ?: healthAssessment.overallStatus.label,
        badgeText = healthAssessment.overallStatus.label,
        badgeColor = when (healthAssessment.overallStatus) {
            BatteryHealthStatus.NORMAL -> p.positive
            BatteryHealthStatus.WARNING, BatteryHealthStatus.STALE -> p.warning
            BatteryHealthStatus.CRITICAL -> p.danger
            else -> p.textMuted
        },
        borderColor = if (healthAssessment.overallStatus == BatteryHealthStatus.CRITICAL) p.danger.copy(alpha = 0.6f) else p.border,
        contentPadding = 10.dp,
        persistentAlertContent = if (batteryHealthAlert) {
            {
                PersistentSectionAlert(
                    text = healthAssessment.statusSummary,
                    accentColor = if (healthAssessment.overallStatus == BatteryHealthStatus.CRITICAL) p.danger else p.warning
                )
            }
        } else null
    ) {
        BatteryHealthCard(assessment = healthAssessment)
    }

    // 7. Advanced Graphical 8-Cell Voltage Matrix
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_CELL_MATRIX,
        title = "8-Cell Voltage Matrix",
        summary = healthAssessment.deltaMv?.let {
            "${healthAssessment.validCellCount} cells · Δ ${String.format(Locale.US, "%.0f mV", it)}"
        } ?: "${healthAssessment.validCellCount} cell(s)",
        badgeText = healthAssessment.deltaMv?.let { "${it.roundToInt()}mV" },
        badgeColor = if ((healthAssessment.deltaMv ?: 0.0) >= 80.0) p.warning else p.positive,
        contentPadding = 10.dp
    ) {
        CellMatrixGridCard(
            assessment = healthAssessment,
            telemetry = telemetry,
            showThermalProbes = false
        )
    }

    // 8. Interactive Live Graphs (Firestore History + Live RTDB Stream)
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.OVERVIEW_TELEMETRY_GRAPH,
        title = "Telemetry Graph & Trends",
        summary = "${snap.historySamples.size} pts · ${graphConfig.range.label} · ${graphConfig.metric.label}",
        badgeText = graphConfig.range.label,
        badgeColor = p.accent,
        contentPadding = 10.dp
    ) {
        EnergyAnalyticsSuite(
            samples = snap.historySamples,
            preferences = graphConfig,
            onUpdatePreferences = onUpdateGraph,
            isLoadingHistory = snap.isLoadingHistory,
            historyError = snap.historyError,
            onRefreshHistory = onRefreshHistory,
            nowWallMs = serverNowMs,
            showAnalyticsSummary = false
        )
    }
}

@Composable
private fun RemoteGatewayConnectionCard(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onRefreshAuth: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String, String?) -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    var showManualId by remember { mutableStateOf(false) }
    var manualIdInput by remember { mutableStateOf(snap.selectedDeviceId.orEmpty()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!snap.auth.signedIn) {
                Text(
                    text = "Connect to Your Existing Gateway",
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "This app is a remote cloud dashboard client. Sign in with the same verified Google account used on your Android Gateway phone to view live JK BMS telemetry from Firebase.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
                if (!snap.auth.error.isNullOrBlank()) {
                    Text(snap.auth.error, color = p.danger, fontSize = 11.sp)
                }
                Button(
                    onClick = onSignIn,
                    enabled = !snap.auth.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (snap.auth.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Sign In with Google")
                }
                return@Column
            }

            if (!snap.auth.emailVerified) {
                Text(
                    text = "Verified Account Required",
                    color = p.warning,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Signed in as ${snap.auth.email ?: snap.auth.uid}, but Firebase security rules require a verified email address.",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRefreshAuth, modifier = Modifier.weight(1f)) { Text("Refresh") }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f)) { Text("Sign Out") }
                }
                return@Column
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Remote Gateway Link",
                        color = p.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = snap.auth.email ?: snap.auth.uid ?: "",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onRefreshDevices) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh gateways", tint = p.accent)
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign Out", fontSize = 11.sp, color = p.textMuted)
                }
            }

            // Discovered gateway BMS devices
            if (snap.isDiscoveringDevices) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text("Discovering gateway BMS devices...", color = p.textMuted, fontSize = 11.sp)
                }
            } else if (snap.discoveredDevices.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snap.discoveredDevices.forEach { dev: RemoteGatewayDevice ->
                        val selected = dev.deviceId == snap.selectedDeviceId
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDevice(dev.deviceId, dev.deviceName) },
                            label = {
                                Text(
                                    text = "${dev.deviceName} (${dev.cellCount}S)",
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            } else if (!snap.selectedDeviceId.isNullOrBlank()) {
                Text(
                    text = buildString {
                        append("Active gateway: ")
                        append(snap.selectedDeviceName?.takeIf { it.isNotBlank() } ?: snap.selectedDeviceId)
                        if (snap.firestoreQuotaLimited) {
                            append(" · Firestore quota paused (RTDB live)")
                        }
                    },
                    color = if (snap.firestoreQuotaLimited) p.warning else p.positive,
                    fontSize = 10.sp
                )
            } else if (snap.firestoreQuotaLimited) {
                Text(
                    text = "Firestore daily read limit reached. Live RTDB sync continues independently — enter a verified gateway Device ID below if needed.",
                    color = p.warning,
                    fontSize = 10.sp
                )
            } else {
                Text(
                    text = "No gateway devices discovered yet for this account. Ensure your gateway phone has uploaded at least once, or enter its device ID below.",
                    color = p.textMuted,
                    fontSize = 10.sp
                )
            }

            if (!snap.deviceValidationMessage.isNullOrBlank()) {
                Text(
                    text = snap.deviceValidationMessage,
                    color = if (snap.deviceValidationMessage.startsWith("Verifying")) p.accent else p.warning,
                    fontSize = 10.sp
                )
            }

            // Compact gateway status strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.inset, RoundedCornerShape(8.dp))
                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = gw.bmsLinkLabel,
                        color = if (gw.isBmsConnected) p.positive else p.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Last telemetry: ${formatCloudTime(snap.latestTelemetry?.updatedAtMs)} · Rate: ${String.format(Locale.US, "%.1f", snap.streamHz)} Hz",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
                TextButton(onClick = { showManualId = !showManualId }) {
                    Text(if (showManualId) "Hide ID" else "Device ID", fontSize = 10.sp)
                }
            }

            if (showManualId) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualIdInput,
                        onValueChange = { manualIdInput = it },
                        label = { Text("Gateway Device ID", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (manualIdInput.isNotBlank()) {
                                onSelectDevice(manualIdInput.trim(), manualIdInput.trim())
                                showManualId = false
                            }
                        }
                    ) { Text("Load", fontSize = 11.sp) }
                }
            }

            if (!snap.lastError.isNullOrBlank()) {
                Text(snap.lastError, color = p.danger, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun RemoteConfigControlTab(
    snap: RemoteDashboardSnapshot,
    gatewayOnline: Boolean,
    onDispatchCommand: suspend (paramId: String, targetName: String, prevVal: String, nextVal: String) -> Result<String>
) {
    ConfigCommandCenterSection(
        snap = snap,
        gatewayOnline = gatewayOnline,
        onDispatchCommand = onDispatchCommand
    )
}

@Composable
private fun GatewayMonitorTab(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    activeThemeId: GigaPowerThemeId,
    onSelectTheme: (GigaPowerThemeId) -> Unit,
    onRefreshGateway: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)

    // 1. Remote Gateway Monitor (Read-only telemetry monitor — no Start/Stop Gateway!)
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.GATEWAY_MONITOR,
        title = "Existing Gateway Monitor",
        summary = "${gw.label} · ${fresh.label}",
        badgeText = if (gw.isOnline) "ONLINE" else "OFFLINE",
        badgeColor = if (gw.isOnline) p.positive else p.warning,
        borderColor = if (!gw.isOnline || !snap.lastError.isNullOrBlank()) p.warning.copy(alpha = 0.55f) else p.border,
        trailingHeaderContent = {
            IconButton(onClick = onRefreshGateway, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = p.accent, modifier = Modifier.size(18.dp))
            }
        },
        persistentAlertContent = if (!gw.isOnline || !snap.lastError.isNullOrBlank()) {
            {
                PersistentSectionAlert(
                    text = snap.lastError?.takeIf { it.isNotBlank() } ?: "Gateway is offline (${gw.label}).",
                    accentColor = if (!snap.lastError.isNullOrBlank()) p.danger else p.warning
                )
            }
        } else null
    ) {
        Text(
            text = "Monitoring your separate Android Gateway mobile phone via Firebase. This dashboard never acts as a Bluetooth gateway.",
            color = p.textMuted,
            fontSize = 11.sp
        )
        DiagRow("Gateway Device ID", snap.selectedDeviceId ?: "None selected")
        DiagRow("Gateway Status", gw.label)
        DiagRow("Gateway-Reported BMS", gw.bmsLinkLabel)
        DiagRow("Last Heartbeat", formatCloudTime(snap.gatewayStatus?.updatedAtMs))
        DiagRow("Last Telemetry Packet", formatCloudTime(snap.latestTelemetry?.updatedAtMs))
        DiagRow("Telemetry Freshness", fresh.label)
        DiagRow("Stream Frequency", "${String.format(Locale.US, "%.2f", snap.streamHz)} Hz")
        DiagRow("Session Packets", snap.packetsReceivedSession.toString())
        DiagRow("Active Cloud Source", snap.latestTelemetry?.source ?: "Waiting")
        DiagRow("Sync / Cloud Error", snap.lastError ?: "None")
    }

    // 2. All 4 Themes
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.GATEWAY_THEME_CLOCK,
        title = "Appearance & Theme",
        summary = "Theme: ${activeThemeId.displayName}",
        badgeText = "UI",
        badgeColor = p.accent2,
        contentPadding = 10.dp
    ) {
        ThemeSettingsCard(
            activeThemeId = activeThemeId,
            onSelectTheme = onSelectTheme
        )
    }
}

@Composable
private fun AlarmSettingsTab(
    alarmConfig: LowBatteryAlarmConfig,
    alarmState: LowBatteryAlarmState,
    alarmPlayback: AlarmPlaybackState,
    selectedSoundTitle: String,
    alarmSyncMessage: String,
    volumeInfo: com.solarwatch.bmspro.alarm.AlarmVolumeInfo,
    hasNotifPermission: Boolean,
    monitorServiceRunning: Boolean,
    batteryExempt: Boolean,
    autoStartBoot: Boolean,
    fcmStatusMessage: String,
    oemBackgroundGuidance: String,
    onSaveAlarmConfig: (LowBatteryAlarmConfig) -> Unit,
    onPickAlarmSound: () -> Unit,
    onTestAlarm: () -> Unit,
    onStopAlarm: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onEnsureMonitorService: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val p = LocalGigaPowerPalette.current

    // 1. Audible Low-Battery SOC Alarm
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ALARMS_SOC_SETTINGS,
        title = "Audible Low-Battery SOC Alarm",
        summary = if (alarmConfig.enabled) "<= ${alarmConfig.thresholdSoc}% · re-arm > ${alarmConfig.rearmAboveSoc}%" else "Disabled",
        badgeText = if (alarmPlayback.isPlaying) "RINGING" else if (alarmConfig.enabled) "ON" else "OFF",
        badgeColor = if (alarmPlayback.isPlaying) p.danger else if (alarmConfig.enabled) p.positive else p.textMuted,
        borderColor = if (alarmPlayback.isPlaying) p.danger else p.border,
        persistentAlertContent = if (alarmPlayback.isPlaying || (alarmState.triggered && !alarmState.acknowledged)) {
            {
                PersistentSectionAlert(
                    text = if (alarmPlayback.isPlaying) "LOW-BATTERY ALARM RINGING — tap Stop Alarm below or in header." else "Low-SOC alarm triggered at ${alarmState.lastTriggeredSoc ?: "--"}%.",
                    accentColor = p.danger
                )
            }
        } else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Uses phone alarm stream (USAGE_ALARM) on fresh live gateway telemetry.",
                    color = p.textMuted,
                    fontSize = 10.sp
                )
            }
            Switch(
                checked = alarmConfig.enabled,
                onCheckedChange = { onSaveAlarmConfig(alarmConfig.copy(enabled = it)) }
            )
        }

        // Threshold & Re-arm steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Trigger SOC <= ${alarmConfig.thresholdSoc}%", color = p.textPrimary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val next = (alarmConfig.thresholdSoc - 1).coerceIn(1, 99)
                        onSaveAlarmConfig(alarmConfig.copy(thresholdSoc = next, rearmAboveSoc = maxOf(next, alarmConfig.rearmAboveSoc)))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text("-") }
                OutlinedButton(
                    onClick = {
                        val next = (alarmConfig.thresholdSoc + 1).coerceIn(1, 99)
                        onSaveAlarmConfig(alarmConfig.copy(thresholdSoc = next, rearmAboveSoc = maxOf(next, alarmConfig.rearmAboveSoc)))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text("+") }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Re-arm SOC > ${alarmConfig.rearmAboveSoc}%", color = p.textPrimary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val next = (alarmConfig.rearmAboveSoc - 1).coerceIn(alarmConfig.thresholdSoc, 100)
                        onSaveAlarmConfig(alarmConfig.copy(rearmAboveSoc = next))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text("-") }
                OutlinedButton(
                    onClick = {
                        val next = (alarmConfig.rearmAboveSoc + 1).coerceIn(alarmConfig.thresholdSoc, 100)
                        onSaveAlarmConfig(alarmConfig.copy(rearmAboveSoc = next))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text("+") }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Audible Sound", color = p.textPrimary, fontSize = 12.sp)
            Switch(checked = alarmConfig.soundEnabled, onCheckedChange = { onSaveAlarmConfig(alarmConfig.copy(soundEnabled = it)) })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Vibration Alert", color = p.textPrimary, fontSize = 12.sp)
            Switch(checked = alarmConfig.vibrationEnabled, onCheckedChange = { onSaveAlarmConfig(alarmConfig.copy(vibrationEnabled = it)) })
        }

        if (alarmState.lastTriggeredAtMs > 0L) {
            Text(
                text = "Last triggered: ${formatCloudTime(alarmState.lastTriggeredAtMs)} at ${alarmState.lastTriggeredSoc ?: "--"}%${if (alarmState.acknowledged) " (acknowledged)" else ""}",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
    }

    // 2. Native Android Alarm Sound Picker
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ALARMS_SOUND_PICKER,
        title = "Alarm Sound Selection",
        summary = selectedSoundTitle,
        badgeText = if (volumeInfo.isMutedOrZero || volumeInfo.dndActive) "WARN" else "READY",
        badgeColor = if (volumeInfo.isMutedOrZero || volumeInfo.dndActive) p.warning else p.positive,
        persistentAlertContent = if (volumeInfo.isMutedOrZero || volumeInfo.dndActive) {
            {
                PersistentSectionAlert(
                    text = volumeInfo.guidanceText,
                    accentColor = p.warning
                )
            }
        } else null
    ) {
        Text(
            text = "Selected: $selectedSoundTitle",
            color = p.accent,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickAlarmSound, modifier = Modifier.weight(1f)) {
                Text("Choose Sound", fontSize = 11.sp)
            }
            if (alarmPlayback.isPlaying) {
                Button(
                    onClick = onStopAlarm,
                    colors = ButtonDefaults.buttonColors(containerColor = p.danger, contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) { Text("Stop Alarm", fontSize = 11.sp) }
            } else {
                OutlinedButton(onClick = onTestAlarm, modifier = Modifier.weight(1f)) {
                    Text("Test Alarm", fontSize = 11.sp)
                }
            }
        }
        Text(
            text = volumeInfo.guidanceText,
            color = if (volumeInfo.isMutedOrZero || volumeInfo.dndActive) p.warning else p.textMuted,
            fontSize = 10.sp
        )
        Text(
            text = "Status: ${alarmPlayback.statusMessage} · Threshold Sync: $alarmSyncMessage",
            color = p.textMuted,
            fontSize = 9.sp
        )
    }

    // 3. Always-On Background Firebase & Push Alarm Continuity Controls
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ALARMS_BACKGROUND,
        title = "Background Alarm Continuity",
        summary = if (monitorServiceRunning) "Monitor Active · ${if (batteryExempt) "Unrestricted" else "Optimized"}" else "Monitor Inactive",
        badgeText = if (monitorServiceRunning && batteryExempt) "OK" else "WARN",
        badgeColor = if (monitorServiceRunning && batteryExempt) p.positive else p.warning,
        borderColor = if (monitorServiceRunning && batteryExempt) p.positive.copy(alpha = 0.5f) else p.warning.copy(alpha = 0.5f),
        persistentAlertContent = if (!monitorServiceRunning || !batteryExempt) {
            {
                PersistentSectionAlert(
                    text = if (!monitorServiceRunning) "Foreground alarm monitor is INACTIVE — tap Start to keep alerts reliable." else "Battery optimization is enabled — alarms may be delayed in background.",
                    accentColor = p.warning
                )
            }
        } else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (monitorServiceRunning) "Foreground Monitor: ACTIVE" else "Foreground Monitor: INACTIVE",
                color = if (monitorServiceRunning) p.positive else p.warning,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            if (!monitorServiceRunning) {
                OutlinedButton(
                    onClick = onEnsureMonitorService,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) { Text("Start", fontSize = 10.sp) }
            }
        }
        Text(
            text = "FCM Cloud Wakeup: $fcmStatusMessage",
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-Start Monitoring on Boot", color = p.textPrimary, fontSize = 11.sp)
            Switch(checked = autoStartBoot, onCheckedChange = onToggleAutoStartOnBoot)
        }
        Text(
            text = oemBackgroundGuidance,
            color = if (batteryExempt) p.textMuted else p.warning,
            fontSize = 10.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onRequestIgnoreBatteryOptimizations,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (batteryExempt) "Battery: Unrestricted" else "Allow Unrestricted Battery",
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            OutlinedButton(onClick = onOpenBatterySettings, modifier = Modifier.weight(1f)) {
                Text("Background & Autostart", fontSize = 10.sp, maxLines = 1)
            }
        }
    }

    // 4. Permissions & System Shortcuts
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.ALARMS_SYSTEM_ACTIONS,
        title = "Permissions & System Settings",
        summary = if (hasNotifPermission) "Notifications allowed" else "Notification permission needed",
        badgeText = if (hasNotifPermission) "OK" else "ACTION",
        badgeColor = if (hasNotifPermission) p.positive else p.warning,
        persistentAlertContent = if (!hasNotifPermission) {
            {
                PersistentSectionAlert(
                    text = "Notification permission is required for audible background alerts.",
                    accentColor = p.warning
                )
            }
        } else null
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onOpenSoundSettings, modifier = Modifier.weight(1f)) {
                Text("Sound Settings", fontSize = 10.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = if (hasNotifPermission) onOpenNotificationSettings else onRequestNotificationPermission,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (hasNotifPermission) "Notifications" else "Allow Alerts", fontSize = 10.sp, maxLines = 1)
            }
            OutlinedButton(onClick = onOpenAppSettings, modifier = Modifier.weight(1f)) {
                Text("App Info", fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun DiagnosticsTab(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    monitorServiceRunning: Boolean,
    batteryExempt: Boolean,
    autoStartBoot: Boolean,
    reportText: String,
    onShare: (String) -> Unit,
    onCopy: (String) -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)
    val lastCmd = snap.remoteCommands.firstOrNull()

    val lastDiagError = listOfNotNull(
        snap.lastError?.takeIf { it.isNotBlank() },
        snap.lastRtdbError?.takeIf { it.isNotBlank() },
        snap.lastFirestoreError?.takeIf { it.isNotBlank() }
    ).firstOrNull()
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.GATEWAY_DIAGNOSTICS,
        title = "Remote Cloud Diagnostics",
        summary = "${gw.label} · ${snap.packetsReceivedSession} pkts",
        badgeText = if (lastDiagError != null) "ERROR" else "INFO",
        badgeColor = if (lastDiagError != null) p.danger else p.accent,
        persistentAlertContent = if (lastDiagError != null) {
            {
                PersistentSectionAlert(
                    text = lastDiagError,
                    accentColor = p.danger
                )
            }
        } else null
    ) {
        DiagRow("Architecture", "Remote Firebase Client (No BLE)")
        DiagRow("Auth Signed In", if (snap.auth.signedIn) "Yes (${snap.auth.email ?: "user"})" else "No")
        DiagRow("Email Verified", if (snap.auth.emailVerified) "Verified" else "Unverified")
        DiagRow("Auth UID", snap.auth.uid ?: "None")
        DiagRow("Network Available", if (snap.networkAvailable) "Yes" else "No")
        DiagRow("RTDB Connected", if (snap.rtdbConnected) "Connected" else "Disconnected")
        DiagRow("RTDB Clock Offset", "${snap.rtdbServerOffsetMs} ms")
        DiagRow("Firestore Status", snap.firestoreStatus)
        DiagRow("Selected Gateway", snap.selectedDeviceId ?: "None")
        DiagRow("Gateway Health", gw.label)
        DiagRow("Gateway Heartbeat", formatCloudTime(snap.gatewayStatus?.updatedAtMs))
        DiagRow("Telemetry Sub", fresh.label)
        DiagRow("Last Packet", formatCloudTime(snap.latestTelemetry?.updatedAtMs))
        DiagRow("Packets (Session)", snap.packetsReceivedSession.toString())
        DiagRow(
            "Last Command Ack",
            lastCmd?.let { "${it.paramId}: ${RemoteFreshnessEvaluator.commandStatusLabel(it.status)}" } ?: "None"
        )
        DiagRow("Last Error", snap.lastError ?: "None")
        DiagRow("Last RTDB Error", snap.lastRtdbError ?: "None")
        DiagRow("Last Firestore Error", snap.lastFirestoreError ?: "None")
        DiagRow("Background Service", if (monitorServiceRunning) "Active (remoteMessaging)" else "Inactive")
        DiagRow("Battery Optimization", if (batteryExempt) "Unrestricted" else "Optimized (May Throttle)")
        DiagRow("Auto-Start Boot", if (autoStartBoot) "Enabled" else "Disabled")
        DiagRow("FCM Push Status", snap.fcmStatusMessage)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onShare(reportText) }, modifier = Modifier.weight(1f)) {
                Text("Share Report", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { onCopy(reportText) }, modifier = Modifier.weight(1f)) {
                Text("Copy Report", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CellMatrixTab(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long
) {
    val telemetry = snap.latestTelemetry
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)
    val currentA = telemetry?.packCurrentA
    val isCharging = (currentA ?: 0.0) > 0.15
    val isDischarging = (currentA ?: 0.0) < -0.15

    val assessment = remember(
        telemetry,
        snap.activeConfig,
        gw.isOnline,
        fresh.state,
        isCharging,
        isDischarging
    ) {
        BatteryHealthEvaluator.evaluate(
            telemetry = telemetry,
            activeConfig = snap.activeConfig,
            gatewayOnline = gw.isOnline,
            freshnessState = fresh.state,
            isCharging = isCharging,
            isDischarging = isDischarging
        )
    }

    val p = LocalGigaPowerPalette.current
    val healthAlert = assessment.overallStatus == BatteryHealthStatus.CRITICAL ||
        assessment.overallStatus == BatteryHealthStatus.WARNING
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CELLS_MATRIX,
        title = "8-Cell Voltage Matrix & Thermal Probes",
        summary = assessment.deltaMv?.let {
            "${assessment.validCellCount} cells · Δ ${String.format(Locale.US, "%.0f mV", it)}"
        } ?: "${assessment.validCellCount} cell(s)",
        badgeText = assessment.deltaMv?.let { "${it.roundToInt()}mV" },
        badgeColor = if ((assessment.deltaMv ?: 0.0) >= 80.0) p.warning else p.positive,
        contentPadding = 10.dp
    ) {
        CellMatrixGridCard(
            assessment = assessment,
            telemetry = telemetry,
            showThermalProbes = true
        )
    }

    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CELLS_HEALTH,
        title = "Battery Health & Cell Balance",
        summary = assessment.overallStatus.label,
        badgeText = assessment.overallStatus.label,
        badgeColor = when (assessment.overallStatus) {
            BatteryHealthStatus.NORMAL -> p.positive
            BatteryHealthStatus.WARNING, BatteryHealthStatus.STALE -> p.warning
            BatteryHealthStatus.CRITICAL -> p.danger
            else -> p.textMuted
        },
        borderColor = if (assessment.overallStatus == BatteryHealthStatus.CRITICAL) p.danger.copy(alpha = 0.6f) else p.border,
        contentPadding = 10.dp,
        persistentAlertContent = if (healthAlert) {
            {
                PersistentSectionAlert(
                    text = assessment.statusSummary,
                    accentColor = if (assessment.overallStatus == BatteryHealthStatus.CRITICAL) p.danger else p.warning
                )
            }
        } else null
    ) {
        BatteryHealthCard(assessment = assessment)
    }
}

@Composable
private fun HistoryAndExportsTab(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    graphConfig: GraphPreferences,
    onUpdateGraph: (GraphPreferences) -> Unit,
    onRefreshHistory: () -> Unit,
    onShareExport: (String) -> Unit,
    onCopyExport: (String) -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val samples = snap.historySamples

    val csvPayload = remember(samples) {
        buildString {
            appendLine("timestamp_ms,seq,soc_percent,pack_voltage_v,pack_current_a,pack_power_w,cell_diff_mv")
            samples.forEach { s ->
                appendLine("${s.timestampMs},${s.sequenceNumber},${s.socPercent},${s.packVoltageV},${s.packCurrentA},${s.packPowerW},${s.cellDiffMv}")
            }
        }
    }

    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.HISTORY_EXPORTS,
        title = "History & Exports",
        summary = "${samples.size} samples ready for CSV export",
        badgeText = "${samples.size}",
        badgeColor = p.accent,
        trailingHeaderContent = {
            IconButton(onClick = onRefreshHistory, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh history", tint = p.accent, modifier = Modifier.size(18.dp))
            }
        },
        persistentAlertContent = if (!snap.historyError.isNullOrBlank()) {
            {
                PersistentSectionAlert(
                    text = snap.historyError,
                    accentColor = p.warning
                )
            }
        } else null
    ) {
        Text(
            text = "Loaded from Firestore history & live RTDB stream via your existing gateway.",
            color = p.textMuted,
            fontSize = 11.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onShareExport(csvPayload) },
                enabled = samples.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Export CSV", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = { onCopyExport(csvPayload) },
                enabled = samples.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Copy CSV", fontSize = 11.sp)
            }
        }
    }

    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.HISTORY_ANALYTICS_SUITE,
        title = "Telemetry Graph & Summary",
        summary = "${samples.size} pts · ${graphConfig.range.label} · ${graphConfig.metric.label}",
        badgeText = graphConfig.range.label,
        badgeColor = p.accent2,
        contentPadding = 10.dp
    ) {
        EnergyAnalyticsSuite(
            samples = samples,
            preferences = graphConfig,
            onUpdatePreferences = onUpdateGraph,
            isLoadingHistory = snap.isLoadingHistory,
            historyError = snap.historyError,
            onRefreshHistory = onRefreshHistory,
            nowWallMs = serverNowMs,
            showAnalyticsSummary = true
        )
    }
}

@Composable
private fun RemoteControlsTab(
    snap: RemoteDashboardSnapshot,
    gatewayOnline: Boolean,
    onDispatchCommand: suspend (paramId: String, targetName: String, prevVal: String, nextVal: String) -> Result<String>
) {
    val p = LocalGigaPowerPalette.current
    val scope = rememberCoroutineScope()
    val t = snap.latestTelemetry
    val canSend = snap.auth.signedIn && snap.auth.emailVerified && !snap.selectedDeviceId.isNullOrBlank() && gatewayOnline && !snap.commandDispatchBusy
    var pendingToggle by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var confirmPhrase by remember { mutableStateOf("") }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val mosControlSummary = buildString {
        append("CHG ").append(when (t?.chargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" })
        append(" · DSG ").append(when (t?.dischargeMosfetOn) { true -> "ON"; false -> "OFF"; null -> "--" })
        append(" · BAL ").append(when (t?.balancerEnabled) { true -> "ON"; false -> "OFF"; null -> "--" })
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CONTROLS_MOSFET,
        title = "Remote Battery Controls",
        summary = mosControlSummary,
        badgeText = if (gatewayOnline) "READY" else "OFFLINE",
        badgeColor = if (gatewayOnline) p.positive else p.danger,
        borderColor = if (gatewayOnline) p.accent else p.warning,
        persistentAlertContent = if (!canSend) {
            {
                PersistentSectionAlert(
                    text = when {
                        !snap.auth.signedIn -> "Sign in required to send remote MOSFET commands."
                        !snap.auth.emailVerified -> "Email verification required to send commands."
                        !gatewayOnline -> "Gateway offline — remote controls locked."
                        else -> "Controls temporarily unavailable."
                    },
                    accentColor = p.warning
                )
            }
        } else null
    ) {
        Text(
            text = "Commands route through Firebase → Existing Gateway → JK BMS and wait for verified readback.",
            color = p.textMuted,
            fontSize = 10.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RemoteSwitchTile(
                modifier = Modifier.weight(1f),
                label = "CHARGE MOS",
                isOn = t?.chargeMosfetOn,
                enabled = canSend && t?.chargeMosfetOn != null,
                accent = p.positive,
                onClick = {
                    val cur = t?.chargeMosfetOn ?: return@RemoteSwitchTile
                    confirmPhrase = ""
                    pendingToggle = Triple("charge_mosfet", "Charge MOSFET", !cur)
                }
            )
            RemoteSwitchTile(
                modifier = Modifier.weight(1f),
                label = "DISCHG MOS",
                isOn = t?.dischargeMosfetOn,
                enabled = canSend && t?.dischargeMosfetOn != null,
                accent = p.accent,
                onClick = {
                    val cur = t?.dischargeMosfetOn ?: return@RemoteSwitchTile
                    confirmPhrase = ""
                    pendingToggle = Triple("discharge_mosfet", "Discharge MOSFET", !cur)
                }
            )
            RemoteSwitchTile(
                modifier = Modifier.weight(1f),
                label = "BALANCER",
                isOn = t?.balancerEnabled,
                enabled = canSend && t?.balancerEnabled != null,
                accent = p.warning,
                onClick = {
                    val cur = t?.balancerEnabled ?: return@RemoteSwitchTile
                    confirmPhrase = ""
                    pendingToggle = Triple("balancer_enabled", "Active Balancer", !cur)
                }
            )
        }
        statusNote?.let {
            Text(it, color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
    }

    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CONTROLS_HISTORY,
        title = "Command Status & Acknowledgements",
        summary = if (snap.remoteCommands.isEmpty()) "No session commands" else "${snap.remoteCommands.size} command(s)",
        badgeText = "${snap.remoteCommands.size}",
        badgeColor = p.accent2
    ) {
        if (snap.remoteCommands.isEmpty()) {
            Text("No remote commands sent in this session.", color = p.textMuted, fontSize = 11.sp)
        } else {
            snap.remoteCommands.take(15).forEach { cmd ->
                DiagRow(
                    label = "${cmd.targetName} (${cmd.previousValue} → ${cmd.requestedValue})",
                    value = "${RemoteFreshnessEvaluator.commandStatusLabel(cmd.status)}${cmd.verifiedValue?.let { " · $it" } ?: ""}"
                )
            }
        }
    }

    pendingToggle?.let { (paramId, label, targetOn) ->
        val needsPhrase = !targetOn && paramId != "balancer_enabled"
        AlertDialog(
            onDismissRequest = { pendingToggle = null },
            title = { Text(if (targetOn) "Enable $label?" else "Disable $label?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dispatches a remote Firebase command to your existing gateway and awaits JK BMS readback verification.")
                    if (needsPhrase) {
                        OutlinedTextField(
                            value = confirmPhrase,
                            onValueChange = { confirmPhrase = it },
                            label = { Text("Type CONFIRM OFF") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !needsPhrase || confirmPhrase.trim().uppercase(Locale.US) == "CONFIRM OFF",
                    onClick = {
                        pendingToggle = null
                        scope.launch {
                            val res = onDispatchCommand(paramId, label, (!targetOn).toString(), targetOn.toString())
                            statusNote = res.fold(
                                onSuccess = { "Queued command: $it" },
                                onFailure = { "Error: ${it.message}" }
                            )
                        }
                    }
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { pendingToggle = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ConnectionTab(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onRefreshAuth: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String, String?) -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)

    val gatewayError = listOfNotNull(
        snap.auth.error?.takeIf { it.isNotBlank() },
        snap.lastError?.takeIf { it.isNotBlank() }
    ).firstOrNull()
    val connAlert = when {
        !snap.auth.signedIn -> "Sign in with Google required to connect to your BMS gateway."
        !snap.auth.emailVerified -> "Email verification required by Firebase security rules."
        !gw.isOnline -> "Gateway offline (${gw.label}) — waiting for heartbeat."
        !snap.rtdbConnected -> "Firebase RTDB disconnected."
        gatewayError != null -> gatewayError
        else -> null
    }
    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CONNECTION_GATEWAY,
        title = "Account & Gateway Link",
        summary = "${gw.label} · ${snap.selectedDeviceId ?: "No device"}",
        badgeText = if (gw.isOnline) "ONLINE" else "OFFLINE",
        badgeColor = if (gw.isOnline) p.positive else p.warning,
        borderColor = if (connAlert != null) p.warning.copy(alpha = 0.55f) else p.border,
        contentPadding = 10.dp,
        persistentAlertContent = if (connAlert != null) {
            {
                PersistentSectionAlert(
                    text = connAlert,
                    accentColor = if (!snap.auth.signedIn || !gw.isOnline || !snap.rtdbConnected) p.warning else p.danger
                )
            }
        } else null
    ) {
        RemoteGatewayConnectionCard(
            snap = snap,
            serverNowMs = serverNowMs,
            onSignIn = onSignIn,
            onSignOut = onSignOut,
            onRefreshAuth = onRefreshAuth,
            onRefreshDevices = onRefreshDevices,
            onSelectDevice = onSelectDevice
        )
    }

    CollapsibleSectionCard(
        sectionKey = AppSectionKeys.CONNECTION_SUMMARY,
        title = "Connection Summary",
        summary = "RTDB ${if (snap.rtdbConnected) "ON" else "OFF"} · ${fresh.label}",
        badgeText = if (snap.rtdbConnected) "LINKED" else "WAIT",
        badgeColor = if (snap.rtdbConnected) p.positive else p.warning
    ) {
        DiagRow("Firebase RTDB", if (snap.rtdbConnected) "Connected" else "Disconnected")
        DiagRow("Firestore", snap.firestoreStatus)
        DiagRow("Existing Gateway", gw.label)
        DiagRow("Battery BMS Link", gw.bmsLinkLabel)
        DiagRow("Last Telemetry", formatCloudTime(snap.latestTelemetry?.updatedAtMs))
        DiagRow("Data Freshness", fresh.label)
    }
}

@Composable
private fun RemoteSwitchTile(
    modifier: Modifier,
    label: String,
    isOn: Boolean?,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val stateColor = when (isOn) {
        true -> accent
        false -> p.danger
        null -> p.textMuted
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.inset)
            .border(1.dp, if (enabled) stateColor.copy(alpha = 0.7f) else p.border, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(stateColor)
        )
        Text(
            text = label,
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1
        )
        Text(
            text = when (isOn) { true -> "ON"; false -> "OFF"; null -> "--" },
            color = stateColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun KpiBox(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color
) {
    val p = LocalGigaPowerPalette.current
    Column(
        modifier = modifier
            .background(p.inset, RoundedCornerShape(10.dp))
            .border(1.dp, p.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    val p = LocalGigaPowerPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.inset, RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = p.textMuted, fontSize = 11.sp, modifier = Modifier.weight(0.45f))
        Text(
            value,
            color = p.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun BatteryCycleCountCard(
    cycleDisplay: BatteryCycleDisplayState,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val accent = when (cycleDisplay.statusKind) {
        BatteryCycleStatusKind.ACTUAL_LIVE -> p.positive
        BatteryCycleStatusKind.LAST_KNOWN -> p.accent
        BatteryCycleStatusKind.COMMUNICATION_FAILURE -> p.danger
        BatteryCycleStatusKind.UNAVAILABLE -> p.textMuted
    }
    val hasCount = cycleDisplay.value != null
    val cardGradient = Brush.horizontalGradient(
        colors = if (p.isDark) {
            listOf(
                Color(
                    red = (p.inset.red + accent.red * 0.08f).coerceAtMost(1f),
                    green = (p.inset.green + accent.green * 0.08f).coerceAtMost(1f),
                    blue = (p.inset.blue + accent.blue * 0.10f).coerceAtMost(1f),
                    alpha = 1f
                ),
                p.inset
            )
        } else {
            listOf(
                p.surface,
                p.inset
            )
        }
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardGradient)
            .border(1.dp, accent.copy(alpha = if (hasCount) 0.35f else 0.22f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (p.isDark) 0.16f else 0.11f))
                .border(1.5.dp, accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = "Battery Cycle Count",
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "PHYSICAL BMS CYCLES",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (hasCount) cycleDisplay.valueText else "Unavailable",
                    color = if (hasCount) p.textPrimary else p.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (hasCount) 24.sp else 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasCount) {
                    Text(
                        text = if (cycleDisplay.value == 1L) "cycle" else "cycles",
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
            Text(
                text = cycleDisplay.statusLabel,
                color = p.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = if (p.isDark) 0.16f else 0.11f))
                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "JK BMS",
                    color = accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }
            Text(
                text = "Physical BMS",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EstimatedBatteryRuntimeCard(
    runtimeState: EstimatedBatteryRuntimeState,
    modifier: Modifier = Modifier
) {
    val p = LocalGigaPowerPalette.current
    val accent = when (runtimeState.status) {
        EstimatedRuntimeStatus.DISCHARGING_ESTIMATE -> p.accent
        EstimatedRuntimeStatus.DISCHARGING_UNAVAILABLE -> p.warning
        EstimatedRuntimeStatus.CHARGING -> p.positive
        EstimatedRuntimeStatus.IDLE -> p.textMuted
        EstimatedRuntimeStatus.STALE -> p.warning
        EstimatedRuntimeStatus.OFFLINE -> p.danger
        EstimatedRuntimeStatus.WAITING -> p.textMuted
    }
    val hasEstimate = runtimeState.hasEstimate
    val cardGradient = Brush.horizontalGradient(
        colors = if (p.isDark) {
            listOf(
                Color(
                    red = (p.inset.red + accent.red * 0.08f).coerceAtMost(1f),
                    green = (p.inset.green + accent.green * 0.08f).coerceAtMost(1f),
                    blue = (p.inset.blue + accent.blue * 0.10f).coerceAtMost(1f),
                    alpha = 1f
                ),
                p.inset
            )
        } else {
            listOf(
                p.surface,
                p.inset
            )
        }
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardGradient)
            .border(1.dp, accent.copy(alpha = if (hasEstimate) 0.42f else 0.24f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (p.isDark) 0.16f else 0.11f))
                .border(1.5.dp, accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Estimated Battery Runtime",
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "EST. REMAINING RUNTIME",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
            Text(
                text = runtimeState.primaryText,
                color = if (hasEstimate) p.textPrimary else accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (hasEstimate) 22.sp else 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = runtimeState.secondaryText,
                color = p.textMuted,
                fontSize = 9.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!runtimeState.detailLine.isNullOrBlank()) {
                Text(
                    text = runtimeState.detailLine,
                    color = p.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = if (p.isDark) 0.16f else 0.11f))
                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = runtimeState.status.badgeText,
                    color = accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    maxLines = 1
                )
            }
            Text(
                text = "Not guaranteed",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp,
                maxLines = 1
            )
        }
    }
}

private fun formatCloudTime(timestampMs: Long?): String {
    if (timestampMs == null || timestampMs <= 0L) return "None"
    return SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(Date(timestampMs))
}
