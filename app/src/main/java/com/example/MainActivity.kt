package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.CarDisplayMode
import com.example.ui.MainViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HudSettingsScreen
import com.example.ui.screens.MediaTvScreen
import com.example.ui.screens.SetupGuideScreen
import com.example.ui.theme.CarCastHudTheme
import com.example.update.UpdateCheckState
import kotlinx.coroutines.launch

enum class MainTab(
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Cast, "tab_dashboard"),
    MEDIA_TV(R.string.nav_media, Icons.Rounded.Tv, "tab_media_tv"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Tune, "tab_hud_settings"),
    SETUP_GUIDE(R.string.nav_guide, Icons.Rounded.HelpOutline, "tab_setup_guide")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CarCastAppRoot(activity = this)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarCastAppRoot(
    activity: Activity,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val projectionState by viewModel.projectionState.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val vietMapHud by viewModel.vietMapHud.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled.collectAsStateWithLifecycle()
    val isNotifListenerConnected by viewModel.isNotificationListenerConnected.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var isMediaFullscreen by rememberSaveable { mutableStateOf(false) }
    var permissionRefreshTrigger by remember { mutableIntStateOf(0) }
    var manualUpdateRequested by remember { mutableStateOf(false) }

    LaunchedEffect(updateState, manualUpdateRequested) {
        if (!manualUpdateRequested) return@LaunchedEffect
        val message = when (val state = updateState) {
            is UpdateCheckState.Checking, is UpdateCheckState.Idle -> null
            is UpdateCheckState.UpdateAvailable ->
                "Đã có bản mới ${state.release.tagName}! Bấm 'Cập nhật ngay' để tải APK."
            is UpdateCheckState.UpToDate ->
                "Bạn đang dùng phiên bản mới nhất (v${state.currentVersion})."
            is UpdateCheckState.NoReleaseYet -> state.detailMessage
            is UpdateCheckState.Error -> state.message
        }
        if (message != null) {
            manualUpdateRequested = false
            snackbarHostState.showSnackbar(message)
        }
    }

    // Refresh permissions & listener status whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentTab) {
        if (currentTab != MainTab.MEDIA_TV && isMediaFullscreen) {
            isMediaFullscreen = false
        }
    }

    // Pure OLED Blackout only when phone screen is NOT being mirrored by MediaProjection;
    // when mirroring, lower backlight to minimum (0.01f) without painting black over the car mirror!
    val showPureOledOverlay = projectionState.isPhoneBlackoutActive &&
        !(projectionState.isMirroringActive && projectionState.carDisplayMode == CarDisplayMode.MIRROR_PHONE)

    // Window brightness control for S24 Ultra OLED blackout / dim mode
    DisposableEffect(projectionState.isPhoneBlackoutActive) {
        val window = activity.window
        val attrs = window.attributes
        attrs.screenBrightness = if (projectionState.isPhoneBlackoutActive) {
            0.01f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
        onDispose {
            val resetAttrs = window.attributes
            resetAttrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = resetAttrs
        }
    }

    // Immersive fullscreen + auto-landscape orientation management for YouTube/TV & OLED Blackout
    DisposableEffect(isMediaFullscreen, showPureOledOverlay, settings.autoLandscapeVideo) {
        val window = activity.window
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (isMediaFullscreen || showPureOledOverlay) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            if (isMediaFullscreen && settings.autoLandscapeVideo) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Keep S24 Ultra awake while mirroring, playing TV/YouTube, or in OLED Blackout mode
    val shouldKeepScreenOn = settings.keepScreenOn &&
        (projectionState.isMirroringActive || currentTab == MainTab.MEDIA_TV || projectionState.isPhoneBlackoutActive)
    DisposableEffect(shouldKeepScreenOn) {
        if (shouldKeepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val hasNotificationPermission = remember(permissionRefreshTrigger) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val hasAudioPermission = remember(permissionRefreshTrigger) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    val hasNotifListenerPermission = remember(permissionRefreshTrigger, isNotifListenerConnected) {
        isNotifListenerConnected || viewModel.isNotificationListenerGranted()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTrigger++
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTrigger++
        if (granted) {
            viewModel.toggleVoiceCommand()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Cần quyền Micro để ra lệnh giọng nói tiếng Việt.")
            }
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startMirroring(result.resultCode, result.data!!)
            scope.launch {
                snackbarHostState.showSnackbar("Đang phản chiếu toàn màn hình (kèm bong bóng nổi VietMap Live).")
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Bạn đã hủy quyền phản chiếu màn hình.")
            }
        }
    }

    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val triggerVoiceCommand: () -> Unit = {
        if (hasAudioPermission) {
            viewModel.toggleVoiceCommand()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestScreenMirroring = {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            mpm.createScreenCaptureIntent()
        }
        mediaProjectionLauncher.launch(captureIntent)
    }

    if (showPureOledOverlay) {
        BackHandler {
            viewModel.setPhoneBlackout(false)
        }
    } else if (currentTab != MainTab.DASHBOARD && !isMediaFullscreen) {
        BackHandler {
            currentTab = MainTab.DASHBOARD
        }
    }

    val isGoogleMapsInstalled = remember {
        viewModel.isPackageInstalled(MainViewModel.PKG_GOOGLE_MAPS)
    }
    val isVietMapInstalled = remember {
        viewModel.isPackageInstalled(MainViewModel.PKG_VIETMAP_LIVE)
    }
    val isCarConnected = projectionState.carConnectionType == CarConnection.CONNECTION_TYPE_PROJECTION ||
        projectionState.carConnectionType == CarConnection.CONNECTION_TYPE_NATIVE

    CarCastHudTheme(darkTheme = settings.darkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp && !isMediaFullscreen

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = if (isMediaFullscreen) WindowInsets(0) else WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (!isMediaFullscreen) {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "${stringResource(R.string.app_subtitle)} · ${settings.licensePlate}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = "Toyota Yaris Cross 2024",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 16.dp)
                                    )
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavigationRail && !isMediaFullscreen) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            when (currentTab) {
                                MainTab.DASHBOARD -> DashboardScreen(
                                    projectionState = projectionState,
                                    vietMapHud = vietMapHud,
                                    voiceState = voiceState,
                                    updateState = updateState,
                                    isAccessibilityEnabled = isAccessibilityEnabled,
                                    isNotifListenerEnabled = hasNotifListenerPermission,
                                    isGoogleMapsInstalled = isGoogleMapsInstalled,
                                    isVietMapInstalled = isVietMapInstalled,
                                    onRequestMirroring = requestScreenMirroring,
                                    onStopMirroring = { viewModel.stopMirroring() },
                                    onSelectCarMode = { mode -> viewModel.setCarDisplayMode(mode) },
                                    onTogglePhoneBlackout = {
                                        viewModel.togglePhoneBlackout()
                                        if (!projectionState.isPhoneBlackoutActive &&
                                            projectionState.isMirroringActive &&
                                            projectionState.carDisplayMode == CarDisplayMode.MIRROR_PHONE
                                        ) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Đã hạ sáng S24 Ultra xuống mức tối thiểu (giữ màn xe sáng rõ)."
                                                )
                                            }
                                        }
                                    },
                                    onTriggerVoice = triggerVoiceCommand,
                                    onDismissVoiceBanner = { viewModel.clearVoiceBanner() },
                                    onLaunchCombo = { combo ->
                                        viewModel.launchAppCombo(combo)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Đang kích hoạt bộ: ${combo.title}")
                                        }
                                    },
                                    onCheckForUpdates = {
                                        manualUpdateRequested = true
                                        viewModel.checkForUpdates()
                                    },
                                    onOpenUpdateUrl = { url -> viewModel.openExternalUrl(url) },
                                    onDialAuthor = { viewModel.dialAuthorPhone() },
                                    onOpenAccessibilitySettings = {
                                        viewModel.openAccessibilitySettings()
                                    },
                                    onOpenNotificationListenerSettings = {
                                        viewModel.openNotificationListenerSettings()
                                    },
                                    onOpenOwnAppDetails = {
                                        viewModel.openOwnAppDetailsSettings()
                                    },
                                    onLaunchVietMap = {
                                        if (!viewModel.launchExternalApp(MainViewModel.PKG_VIETMAP_LIVE)) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Không mở được VietMap Live.")
                                            }
                                        }
                                    },
                                    onLaunchGoogleMaps = {
                                        if (!viewModel.launchExternalApp(MainViewModel.PKG_GOOGLE_MAPS)) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Không mở được Google Maps.")
                                            }
                                        }
                                    },
                                    onOpenVietMapOverlaySettings = {
                                        if (!viewModel.openOverlayPermissionSettings(MainViewModel.PKG_VIETMAP_LIVE)) {
                                            viewModel.openAppDetailsSettings(MainViewModel.PKG_VIETMAP_LIVE)
                                        }
                                    },
                                    onInstallVietMap = {
                                        viewModel.openPlayStoreListing(MainViewModel.PKG_VIETMAP_LIVE)
                                    },
                                    onOpenTvTab = { currentTab = MainTab.MEDIA_TV },
                                    onOpenGuideTab = { currentTab = MainTab.SETUP_GUIDE },
                                    onDismissError = { viewModel.clearError() }
                                )

                                MainTab.MEDIA_TV -> MediaTvScreen(
                                    projectionState = projectionState,
                                    settings = settings,
                                    isFullscreenMode = isMediaFullscreen,
                                    onSetFullscreenMode = { fullscreen -> isMediaFullscreen = fullscreen },
                                    onSelectUrl = { url -> viewModel.setSelectedMediaUrl(url) },
                                    onPushToCarTvMode = {
                                        viewModel.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Đã chuyển màn hình xe sang chế độ TV & YouTube.")
                                        }
                                    }
                                )

                                MainTab.SETTINGS -> HudSettingsScreen(
                                    settings = settings,
                                    updateState = updateState,
                                    isNotifListenerEnabled = hasNotifListenerPermission,
                                    onCheckForUpdates = {
                                        manualUpdateRequested = true
                                        viewModel.checkForUpdates()
                                    },
                                    onOpenUpdateUrl = { url -> viewModel.openExternalUrl(url) },
                                    onDialAuthor = { viewModel.dialAuthorPhone() },
                                    onLicensePlateSave = { plate ->
                                        viewModel.setLicensePlate(plate)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Đã lưu biển số xe: ${plate.trim().uppercase()}")
                                        }
                                    },
                                    onCockpitThemeChange = { viewModel.setCockpitTheme(it) },
                                    onDuoScreenChange = { viewModel.setDuoScreenEnabled(it) },
                                    onShowVietMapHudChange = { viewModel.setShowVietMapHudOverlay(it) },
                                    onQualityChange = { viewModel.setMirrorQuality(it) },
                                    onAutoLandscapeChange = { viewModel.setAutoLandscapeVideo(it) },
                                    onKeepScreenOnChange = { viewModel.setKeepScreenOn(it) },
                                    onDarkThemeChange = { viewModel.setDarkTheme(it) },
                                    onOpenNotificationListenerSettings = {
                                        viewModel.openNotificationListenerSettings()
                                    },
                                    onOpenVietMapSettings = {
                                        viewModel.openAppDetailsSettings(MainViewModel.PKG_VIETMAP_LIVE)
                                    },
                                    onOpenVietMapOverlaySettings = {
                                        if (!viewModel.openOverlayPermissionSettings(MainViewModel.PKG_VIETMAP_LIVE)) {
                                            viewModel.openAppDetailsSettings(MainViewModel.PKG_VIETMAP_LIVE)
                                        }
                                    },
                                    onOpenAndroidAutoSettings = {
                                        viewModel.openAppDetailsSettings(MainViewModel.PKG_ANDROID_AUTO)
                                    }
                                )

                                MainTab.SETUP_GUIDE -> SetupGuideScreen(
                                    hasNotificationPermission = hasNotificationPermission,
                                    hasAudioPermission = hasAudioPermission,
                                    isAccessibilityEnabled = isAccessibilityEnabled,
                                    isNotifListenerEnabled = hasNotifListenerPermission,
                                    isCarConnected = isCarConnected,
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onRequestAudioPermission = {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onOpenAccessibilitySettings = {
                                        viewModel.openAccessibilitySettings()
                                    },
                                    onOpenNotificationListenerSettings = {
                                        viewModel.openNotificationListenerSettings()
                                    },
                                    onOpenVietMapSettings = {
                                        viewModel.openAppDetailsSettings(MainViewModel.PKG_VIETMAP_LIVE)
                                    },
                                    onOpenAndroidAutoSettings = {
                                        viewModel.openAppDetailsSettings(MainViewModel.PKG_ANDROID_AUTO)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Pure black OLED screen saver overlay for S24 Ultra while Car Screen runs Cockpit/TV independently
            if (showPureOledOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .testTag("oled_blackout_overlay")
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { viewModel.setPhoneBlackout(false) }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = "Chế độ tắt màn hình OLED",
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.oled_blackout_hint),
                            color = Color(0xFF475569),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
