package com.example.car

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.car.app.AppManager
import androidx.car.app.CarToast
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.CarCastPreferencesRepository
import com.example.data.CarCastStateHolder
import com.example.media.WebViewMediaBridge
import com.example.model.AppSettings
import com.example.model.CarDisplayMode
import com.example.model.ProjectionState
import com.example.service.CarTouchAccessibilityService
import com.example.ui.theme.CarCastHudTheme
import com.example.voice.VoiceCommandController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Renders CarCast HUD onto the Android Auto NavigationTemplate Surface.
 *
 * Uses strict single-producer Surface ownership:
 * - In MIRROR_PHONE (active): releases Presentation and connects MediaProjection VirtualDisplay
 *   DIRECTLY onto Android Auto's host Surface (zero nested Presentation/SurfaceView/TextureView,
 *   eliminating black screens on Android 14-16 & Samsung One UI).
 * - In COCKPIT_HOME / MEDIA_TV (or MIRROR_PHONE waiting): detaches MediaProjection and hosts the
 *   Compose Cockpit Home + YouTube/TV DuoScreen WebView via Presentation.
 */
class CarCastSurfaceRenderer(
    private val session: CarCastSession
) : SurfaceCallback, DefaultLifecycleObserver {

    private enum class SurfaceOwner {
        NONE,
        PRESENTATION,
        DIRECT_MIRROR
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var carHostSurface: Surface? = null
    private var currentSurfaceWidth: Int = 1280
    private var currentSurfaceHeight: Int = 720
    private var currentSurfaceDpi: Int = 240
    private var currentDensity: Float = 1.5f
    private var surfaceOwner: SurfaceOwner = SurfaceOwner.NONE
    private var pendingSwitchRunnable: Runnable? = null

    private var presentationVirtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var carWebView: WebView? = null
    private var composeOverlayView: ComposeView? = null
    private var fullscreenContainer: FrameLayout? = null
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lastLoadedUrl: String? = null
    private var visibleAreaState by mutableStateOf(Rect())
    private var isFullscreenVideoState by mutableStateOf(false)
    private var currentWebBounds: Rect = Rect()

    private var mediaCommandJob: Job? = null
    private var projectionStateJob: Job? = null
    private var lastMirrorTouchHintMs: Long = 0L

    override fun onCreate(owner: LifecycleOwner) {
        session.carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        val prefsRepo = CarCastPreferencesRepository(session.carContext.applicationContext)

        mediaCommandJob?.cancel()
        mediaCommandJob = session.lifecycleScope.launch {
            CarCastStateHolder.mediaCommands.collectLatest { command ->
                val state = CarCastStateHolder.projectionState.value
                val webView = carWebView
                if (state.carDisplayMode == CarDisplayMode.MEDIA_TV && webView != null) {
                    mainHandler.post {
                        WebViewMediaBridge.handleCommand(
                            webView = webView,
                            command = command,
                            currentUrl = CarCastStateHolder.appSettings.value.selectedMediaUrl,
                            onSwitchChannelUrl = { newUrl ->
                                session.lifecycleScope.launch {
                                    prefsRepo.updateSelectedMediaUrl(newUrl)
                                }
                            }
                        )
                    }
                }
            }
        }

        projectionStateJob?.cancel()
        projectionStateJob = session.lifecycleScope.launch {
            CarCastStateHolder.projectionState.collectLatest { state ->
                mainHandler.post {
                    reconcileSurfaceOwnership(state)
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        mediaCommandJob?.cancel()
        mediaCommandJob = null
        projectionStateJob?.cancel()
        projectionStateJob = null
        tearDownAll()
        session.lifecycle.removeObserver(this)
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        tearDownAll()
        val surface = surfaceContainer.surface ?: return
        if (!surface.isValid) return

        val width = surfaceContainer.width.coerceAtLeast(1)
        val height = surfaceContainer.height.coerceAtLeast(1)
        val dpi = surfaceContainer.dpi.coerceIn(120, 480)

        carHostSurface = surface
        currentSurfaceWidth = width
        currentSurfaceHeight = height
        currentSurfaceDpi = dpi
        currentDensity = dpi / 160f

        CarCastStateHolder.updateCarSurfaceInfo(ready = true, width = width, height = height)
        reconcileSurfaceOwnership(CarCastStateHolder.projectionState.value)
    }

    private fun reconcileSurfaceOwnership(state: ProjectionState) {
        val hostSurface = carHostSurface ?: return
        if (!hostSurface.isValid) return

        val wantsDirectMirror = state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && state.isMirroringActive
        val desiredOwner = if (wantsDirectMirror) SurfaceOwner.DIRECT_MIRROR else SurfaceOwner.PRESENTATION

        if (desiredOwner == surfaceOwner) {
            if (desiredOwner == SurfaceOwner.DIRECT_MIRROR) {
                CarCastStateHolder.attachMirrorTargetSurface(
                    surface = hostSurface,
                    width = currentSurfaceWidth,
                    height = currentSurfaceHeight,
                    dpi = currentSurfaceDpi
                )
            }
            return
        }

        cancelPendingSwitch()

        when (desiredOwner) {
            SurfaceOwner.DIRECT_MIRROR -> {
                val hadPresentation = (surfaceOwner == SurfaceOwner.PRESENTATION)
                releasePresentationOnly()
                surfaceOwner = SurfaceOwner.NONE

                val attachTask = Runnable {
                    pendingSwitchRunnable = null
                    val currentHost = carHostSurface
                    val latest = CarCastStateHolder.projectionState.value
                    if (currentHost != null && currentHost.isValid &&
                        latest.carDisplayMode == CarDisplayMode.MIRROR_PHONE &&
                        latest.isMirroringActive
                    ) {
                        surfaceOwner = SurfaceOwner.DIRECT_MIRROR
                        CarCastStateHolder.attachMirrorTargetSurface(
                            surface = currentHost,
                            width = currentSurfaceWidth,
                            height = currentSurfaceHeight,
                            dpi = currentSurfaceDpi
                        )
                    }
                }

                if (hadPresentation) {
                    // Brief delay ensures SurfaceFlinger finishes disconnecting Presentation's producer
                    // before MediaProjection connects directly to Android Auto's BufferQueue.
                    pendingSwitchRunnable = attachTask
                    mainHandler.postDelayed(attachTask, 90L)
                } else {
                    attachTask.run()
                }
            }

            SurfaceOwner.PRESENTATION -> {
                val hadMirror = (surfaceOwner == SurfaceOwner.DIRECT_MIRROR)
                CarCastStateHolder.detachMirrorTargetSurface(hostSurface)
                surfaceOwner = SurfaceOwner.NONE

                val startPresTask = Runnable {
                    pendingSwitchRunnable = null
                    val currentHost = carHostSurface
                    val latest = CarCastStateHolder.projectionState.value
                    val stillWantsMirror = latest.carDisplayMode == CarDisplayMode.MIRROR_PHONE &&
                        latest.isMirroringActive
                    if (currentHost != null && currentHost.isValid && !stillWantsMirror) {
                        startPresentationOnHostSurface(currentHost)
                    }
                }

                if (hadMirror) {
                    pendingSwitchRunnable = startPresTask
                    mainHandler.postDelayed(startPresTask, 90L)
                } else {
                    startPresTask.run()
                }
            }

            SurfaceOwner.NONE -> Unit
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun startPresentationOnHostSurface(hostSurface: Surface) {
        releasePresentationOnly()
        val width = currentSurfaceWidth
        val height = currentSurfaceHeight
        val dpi = currentSurfaceDpi

        val displayManager = session.carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val vd = try {
            displayManager.createVirtualDisplay(
                "CarCastPresentationDisplay",
                width,
                height,
                dpi,
                hostSurface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            )
        } catch (_: Throwable) {
            return
        }
        presentationVirtualDisplay = vd
        surfaceOwner = SurfaceOwner.PRESENTATION

        val prefsRepo = CarCastPreferencesRepository(session.carContext.applicationContext)

        presentation = Presentation(session.carContext, vd.display).apply {
            window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            window?.decorView?.apply {
                setViewTreeLifecycleOwner(session)
                setViewTreeSavedStateRegistryOwner(session)
            }

            val rootContainer = FrameLayout(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val fsContainer = FrameLayout(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }.also { fullscreenContainer = it }

            val webView = WebView(context).apply {
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                this@apply.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            CarCastStateHolder.updateMediaTitle(title)
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view == null) return
                        if (customFullscreenView != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customFullscreenView = view
                        customViewCallback = callback
                        isFullscreenVideoState = true
                        fsContainer.removeAllViews()
                        fsContainer.addView(
                            view,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                        fsContainer.visibility = View.VISIBLE
                    }

                    override fun onHideCustomView() {
                        exitCarWebFullscreen()
                    }
                }
            }.also { carWebView = it }

            val composeOverlay = ComposeView(context).apply {
                setViewTreeLifecycleOwner(session)
                setViewTreeSavedStateRegistryOwner(session)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setContent {
                    val state by CarCastStateHolder.projectionState.collectAsState()
                    val settings by CarCastStateHolder.appSettings.collectAsState()
                    val vietMapHud by CarCastStateHolder.vietMapHud.collectAsState()
                    val voiceState by CarCastStateHolder.voiceState.collectAsState()

                    SideEffect {
                        syncPresentationLayers(state, settings, visibleAreaState)
                    }

                    CarCastHudTheme(darkTheme = true) {
                        CarCockpitOverlayRoot(
                            state = state,
                            settings = settings,
                            vietMapHud = vietMapHud,
                            voiceState = voiceState,
                            isFullscreenVideo = isFullscreenVideoState,
                            visibleArea = visibleAreaState,
                            surfaceWidthPx = width,
                            surfaceHeightPx = height,
                            onSelectMode = { mode ->
                                CarCastStateHolder.setCarDisplayMode(mode)
                                if (mode == CarDisplayMode.MIRROR_PHONE && !state.isMirroringActive) {
                                    CarToast.makeText(
                                        session.carContext,
                                        "Bấm 'Bắt đầu phản chiếu' trên Samsung S24 Ultra.",
                                        CarToast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onSelectChannelUrl = { url ->
                                session.lifecycleScope.launch {
                                    prefsRepo.updateSelectedMediaUrl(url)
                                }
                            },
                            onLaunchCombo = { combo ->
                                CarCastStateHolder.launchAppCombo(session.carContext, combo)
                            },
                            onToggleDuoScreen = {
                                session.lifecycleScope.launch {
                                    prefsRepo.updateDuoScreenEnabled(!settings.duoScreenEnabled)
                                }
                            },
                            onTogglePhoneBlackout = {
                                CarCastStateHolder.togglePhoneBlackout()
                            },
                            onTriggerVoice = {
                                val ok = VoiceCommandController.toggleListening(session.carContext)
                                if (!ok) {
                                    CarToast.makeText(
                                        session.carContext,
                                        "Hãy cấp quyền Micro trong CarCast HUD trên S24 Ultra.",
                                        CarToast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onMediaCommand = { cmd ->
                                CarCastStateHolder.dispatchMediaCommand(session.carContext, cmd)
                            }
                        )
                    }
                }
            }.also { composeOverlayView = it }

            rootContainer.addView(webView)
            rootContainer.addView(composeOverlay)
            rootContainer.addView(fsContainer)

            setContentView(rootContainer)
            show()
        }
    }

    private fun exitCarWebFullscreen() {
        isFullscreenVideoState = false
        val view = customFullscreenView ?: return
        fullscreenContainer?.removeView(view)
        fullscreenContainer?.visibility = View.GONE
        customFullscreenView = null
        try {
            customViewCallback?.onCustomViewHidden()
        } catch (_: Throwable) {
        }
        customViewCallback = null
    }

    private fun syncPresentationLayers(state: ProjectionState, settings: AppSettings, safeArea: Rect) {
        val wView = carWebView
        when (state.carDisplayMode) {
            CarDisplayMode.MEDIA_TV -> {
                wView?.visibility = View.VISIBLE
                layoutCarWebViewBounds(wView, settings.duoScreenEnabled, safeArea)
                CarCastStateHolder.setCarWebPlayerActive(
                    session.carContext,
                    active = true,
                    title = wView?.title ?: "CarCast TV & YouTube"
                )
                if (wView != null && lastLoadedUrl != settings.selectedMediaUrl) {
                    lastLoadedUrl = settings.selectedMediaUrl
                    wView.loadUrl(settings.selectedMediaUrl)
                }
            }
            else -> {
                exitCarWebFullscreen()
                wView?.visibility = View.GONE
                CarCastStateHolder.setCarWebPlayerActive(session.carContext, active = false)
            }
        }
    }

    private fun layoutCarWebViewBounds(webView: WebView?, duoEnabled: Boolean, safeArea: Rect) {
        if (webView == null) return
        val left = if (!safeArea.isEmpty) safeArea.left.coerceAtLeast(0) else (12 * currentDensity).roundToInt()
        val top = if (!safeArea.isEmpty) safeArea.top.coerceAtLeast(0) else (12 * currentDensity).roundToInt()
        val right = if (!safeArea.isEmpty) safeArea.right.coerceAtMost(currentSurfaceWidth) else currentSurfaceWidth - (12 * currentDensity).roundToInt()
        val bottom = if (!safeArea.isEmpty) safeArea.bottom.coerceAtMost(currentSurfaceHeight) else currentSurfaceHeight - (12 * currentDensity).roundToInt()

        val dockHeightPx = (CAR_DOCK_HEIGHT_DP * currentDensity).roundToInt()
        val availWidth = (right - left).coerceAtLeast(200)
        val availHeight = (bottom - top - dockHeightPx).coerceAtLeast(160)
        val webWidth = if (duoEnabled) {
            (availWidth * (1f - CAR_DUO_SIDE_RATIO)).roundToInt().coerceAtLeast(180)
        } else {
            availWidth
        }

        val targetRect = Rect(left, top, left + webWidth, top + availHeight)
        if (targetRect != currentWebBounds) {
            currentWebBounds = targetRect
            val params = FrameLayout.LayoutParams(webWidth, availHeight).apply {
                leftMargin = left
                topMargin = top
            }
            webView.layoutParams = params
        }
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        visibleAreaState = visibleArea
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        if (visibleAreaState.isEmpty) {
            visibleAreaState = stableArea
        }
    }

    override fun onClick(x: Float, y: Float) {
        val state = CarCastStateHolder.projectionState.value
        val fullscreen = customFullscreenView
        if (fullscreen != null) {
            dispatchTapToView(fullscreen, x, y)
            return
        }

        when {
            state.carDisplayMode == CarDisplayMode.COCKPIT_HOME ||
                (state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && !state.isMirroringActive) -> {
                composeOverlayView?.let { dispatchTapToView(it, x, y) }
            }

            state.carDisplayMode == CarDisplayMode.MEDIA_TV -> {
                val web = carWebView
                if (web != null && currentWebBounds.contains(x.roundToInt(), y.roundToInt())) {
                    val localX = (x - currentWebBounds.left).coerceAtLeast(0f)
                    val localY = (y - currentWebBounds.top).coerceAtLeast(0f)
                    dispatchTapToView(web, localX, localY)
                } else {
                    composeOverlayView?.let { dispatchTapToView(it, x, y) }
                }
            }

            state.isMirroringActive -> {
                val handled = CarTouchAccessibilityService.performCarTap(
                    carX = x,
                    carY = y,
                    carW = currentSurfaceWidth,
                    carH = currentSurfaceHeight
                )
                if (!handled) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastMirrorTouchHintMs > 6000L) {
                        lastMirrorTouchHintMs = now
                        CarToast.makeText(
                            session.carContext,
                            "Hãy bật Trợ năng 'CarCast HUD – Chạm màn hình xe' trên S24 Ultra để bấm chạm trực tiếp.",
                            CarToast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    private fun dispatchTapToView(target: View, x: Float, y: Float) {
        mainHandler.post {
            val downTime = SystemClock.uptimeMillis()
            val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
            val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, x, y, 0)
            target.dispatchTouchEvent(downEvent)
            target.dispatchTouchEvent(upEvent)
            downEvent.recycle()
            upEvent.recycle()
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        val state = CarCastStateHolder.projectionState.value
        if (state.carDisplayMode == CarDisplayMode.MEDIA_TV) {
            carWebView?.scrollBy(distanceX.toInt(), distanceY.toInt())
        } else if (state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && state.isMirroringActive) {
            CarTouchAccessibilityService.enqueueCarScroll(
                dx = distanceX,
                dy = distanceY,
                carW = currentSurfaceWidth,
                carH = currentSurfaceHeight
            )
        }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        val state = CarCastStateHolder.projectionState.value
        if (state.carDisplayMode == CarDisplayMode.MEDIA_TV) {
            carWebView?.flingScroll((-velocityX).toInt(), (-velocityY).toInt())
        } else if (state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && state.isMirroringActive) {
            CarTouchAccessibilityService.enqueueCarFling(
                velocityX = velocityX,
                velocityY = velocityY,
                carW = currentSurfaceWidth,
                carH = currentSurfaceHeight
            )
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        tearDownAll()
    }

    private fun cancelPendingSwitch() {
        pendingSwitchRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSwitchRunnable = null
    }

    private fun releasePresentationOnly() {
        exitCarWebFullscreen()
        CarCastStateHolder.setCarWebPlayerActive(session.carContext, active = false)
        composeOverlayView = null
        fullscreenContainer = null
        try {
            carWebView?.destroy()
        } catch (_: Throwable) {
        }
        carWebView = null
        lastLoadedUrl = null
        currentWebBounds = Rect()
        try {
            presentation?.dismiss()
        } catch (_: Throwable) {
        }
        presentation = null
        try {
            presentationVirtualDisplay?.surface = null
            presentationVirtualDisplay?.release()
        } catch (_: Throwable) {
        }
        presentationVirtualDisplay = null
    }

    private fun tearDownAll() {
        cancelPendingSwitch()
        CarCastStateHolder.detachMirrorTargetSurface(carHostSurface)
        releasePresentationOnly()
        surfaceOwner = SurfaceOwner.NONE
        carHostSurface = null
        CarCastStateHolder.updateCarSurfaceInfo(ready = false, width = 1280, height = 720)
    }
}
