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
import android.view.SurfaceHolder
import android.view.SurfaceView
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

class CarCastSurfaceRenderer(
    private val session: CarCastSession
) : SurfaceCallback, DefaultLifecycleObserver {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var mirrorSurfaceView: SurfaceView? = null
    private var carWebView: WebView? = null
    private var composeOverlayView: ComposeView? = null
    private var fullscreenContainer: FrameLayout? = null
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lastLoadedUrl: String? = null
    private var visibleAreaState by mutableStateOf(Rect())
    private var isFullscreenVideoState by mutableStateOf(false)
    private var currentSurfaceWidth: Int = 1280
    private var currentSurfaceHeight: Int = 720
    private var currentDensity: Float = 1.5f
    private var currentWebBounds: Rect = Rect()
    private var mediaCommandJob: Job? = null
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
    }

    override fun onDestroy(owner: LifecycleOwner) {
        mediaCommandJob?.cancel()
        mediaCommandJob = null
        tearDownSurface()
        session.lifecycle.removeObserver(this)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        tearDownSurface()
        val surface = surfaceContainer.surface ?: return
        val width = surfaceContainer.width.coerceAtLeast(1)
        val height = surfaceContainer.height.coerceAtLeast(1)
        val dpi = surfaceContainer.dpi.coerceIn(120, 480)
        currentSurfaceWidth = width
        currentSurfaceHeight = height
        currentDensity = dpi / 160f

        CarCastStateHolder.updateCarSurfaceInfo(ready = true, width = width, height = height)

        val displayManager = session.carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val vd = displayManager.createVirtualDisplay(
            "CarCastPresentationDisplay",
            width,
            height,
            dpi,
            surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
        )
        virtualDisplay = vd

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

            // Persistent SurfaceView stays VISIBLE for the entire Android Auto session so its
            // SurfaceHolder never gets destroyed on mode switches, and works reliably with
            // MediaProjection VirtualDisplay inside a CarAppService Presentation window.
            val mSurfaceView = SurfaceView(context).apply {
                visibility = View.VISIBLE
                setZOrderOnTop(false)
                setZOrderMediaOverlay(false)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        val s = holder.surface
                        if (s != null && s.isValid) {
                            CarCastStateHolder.attachMirrorTargetSurface(
                                s,
                                this@apply.width.takeIf { it > 0 } ?: currentSurfaceWidth,
                                this@apply.height.takeIf { it > 0 } ?: currentSurfaceHeight
                            )
                        }
                    }

                    override fun surfaceChanged(
                        holder: SurfaceHolder,
                        format: Int,
                        w: Int,
                        h: Int
                    ) {
                        val s = holder.surface
                        if (s != null && s.isValid) {
                            CarCastStateHolder.attachMirrorTargetSurface(s, w, h)
                        }
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        CarCastStateHolder.detachMirrorTargetSurface(holder.surface)
                    }
                })
            }.also { mirrorSurfaceView = it }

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
                        syncViewLayers(state, settings, visibleAreaState)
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

            rootContainer.addView(mSurfaceView)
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

    private fun syncViewLayers(state: ProjectionState, settings: AppSettings, safeArea: Rect) {
        val mView = mirrorSurfaceView
        val wView = carWebView
        when (state.carDisplayMode) {
            CarDisplayMode.COCKPIT_HOME -> {
                exitCarWebFullscreen()
                // Keep SurfaceView VISIBLE underneath the opaque Cockpit Home so its Surface stays alive
                wView?.visibility = View.GONE
                CarCastStateHolder.setCarWebPlayerActive(session.carContext, active = false)
            }
            CarDisplayMode.MIRROR_PHONE -> {
                exitCarWebFullscreen()
                wView?.visibility = View.GONE
                CarCastStateHolder.setCarWebPlayerActive(session.carContext, active = false)
                if (state.isMirroringActive) {
                    val holderSurface = mView?.holder?.surface
                    if (holderSurface != null && holderSurface.isValid) {
                        CarCastStateHolder.attachMirrorTargetSurface(
                            holderSurface,
                            mView.width.takeIf { it > 0 } ?: currentSurfaceWidth,
                            mView.height.takeIf { it > 0 } ?: currentSurfaceHeight
                        )
                    }
                }
            }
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
        tearDownSurface()
    }

    private fun tearDownSurface() {
        exitCarWebFullscreen()
        CarCastStateHolder.setCarWebPlayerActive(session.carContext, active = false)
        CarCastStateHolder.updateCarSurfaceInfo(ready = false, width = 1280, height = 720)
        mirrorSurfaceView?.holder?.surface?.let { s ->
            CarCastStateHolder.detachMirrorTargetSurface(s)
        }
        mirrorSurfaceView = null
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
            virtualDisplay?.release()
        } catch (_: Throwable) {
        }
        virtualDisplay = null
    }
}
