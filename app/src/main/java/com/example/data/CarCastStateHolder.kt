package com.example.data

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.example.media.CarMediaSessionController
import com.example.model.AppCombo
import com.example.model.AppSettings
import com.example.model.CarDisplayMode
import com.example.model.MediaCommand
import com.example.model.ProjectionState
import com.example.model.VietMapHudData
import com.example.model.VoiceAssistantState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Process-wide state bridge shared between ProjectionForegroundService, CarCastCarAppService,
 * VietMapNotificationListenerService, VoiceCommandController, CarMediaSessionController, and MainViewModel.
 *
 * Uses direct-to-Android-Auto Surface attachment for MediaProjection (matching Fermata Auto's
 * 1-hop VirtualDisplay pipeline) and defers VirtualDisplay creation until a valid non-null car
 * Surface is handed over (required for reliable frame delivery on Samsung One UI / Android 14-16).
 */
object CarCastStateHolder {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _projectionState = MutableStateFlow(ProjectionState())
    val projectionState: StateFlow<ProjectionState> = _projectionState.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _vietMapHud = MutableStateFlow(VietMapHudData())
    val vietMapHud: StateFlow<VietMapHudData> = _vietMapHud.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceAssistantState())
    val voiceState: StateFlow<VoiceAssistantState> = _voiceState.asStateFlow()

    private val _mediaCommands = MutableSharedFlow<MediaCommand>(extraBufferCapacity = 16)
    val mediaCommands: SharedFlow<MediaCommand> = _mediaCommands.asSharedFlow()

    private var mediaSessionController: CarMediaSessionController? = null
    private var isPhoneWebPlayerActive: Boolean = false
    private var isCarWebPlayerActive: Boolean = false
    private var currentMediaTitle: String = "CarCast YouTube & TV"

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var activeTargetSurface: Surface? = null
    private var mirrorWidth: Int = 1280
    private var mirrorHeight: Int = 720
    private var mirrorDpi: Int = 240

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post {
                releaseProjectionInternal()
            }
        }
    }

    fun ensureMediaSession(context: Context) {
        if (mediaSessionController == null) {
            mediaSessionController = CarMediaSessionController(context.applicationContext) { cmd ->
                _mediaCommands.tryEmit(cmd)
            }
        }
    }

    fun setPhoneWebPlayerActive(context: Context, active: Boolean, title: String? = null) {
        ensureMediaSession(context)
        isPhoneWebPlayerActive = active
        if (!title.isNullOrBlank()) {
            currentMediaTitle = title
            _projectionState.update { it.copy(currentMediaTitle = title) }
        }
        syncMediaSessionState()
    }

    fun setCarWebPlayerActive(context: Context, active: Boolean, title: String? = null) {
        ensureMediaSession(context)
        isCarWebPlayerActive = active
        if (!title.isNullOrBlank()) {
            currentMediaTitle = title
            _projectionState.update { it.copy(currentMediaTitle = title) }
        }
        syncMediaSessionState()
    }

    fun updateMediaTitle(title: String) {
        if (title.isBlank()) return
        currentMediaTitle = title
        _projectionState.update { it.copy(currentMediaTitle = title) }
        mediaSessionController?.updateMetadata(title)
    }

    fun dispatchMediaCommand(context: Context, command: MediaCommand) {
        ensureMediaSession(context)
        val builtInActive = isPhoneWebPlayerActive || isCarWebPlayerActive
        if (builtInActive || command == MediaCommand.WEB_BACK) {
            _mediaCommands.tryEmit(command)
        } else {
            mediaSessionController?.dispatchExternalMediaKey(command)
        }
    }

    private fun syncMediaSessionState() {
        val shouldBeActive = isPhoneWebPlayerActive || isCarWebPlayerActive
        mediaSessionController?.setBuiltInPlayerActive(shouldBeActive, currentMediaTitle)
    }

    fun updateAppSettings(settings: AppSettings) {
        _appSettings.value = settings
    }

    fun updateVietMapHud(data: VietMapHudData) {
        _vietMapHud.value = data
    }

    fun updateVoiceState(state: VoiceAssistantState) {
        _voiceState.value = state
    }

    fun clearVoiceBanner() {
        _voiceState.update {
            it.copy(lastCommandSummary = "", errorMessage = null, partialTranscript = "")
        }
    }

    fun setPhoneBlackout(active: Boolean) {
        _projectionState.update { it.copy(isPhoneBlackoutActive = active) }
    }

    fun togglePhoneBlackout() {
        _projectionState.update { it.copy(isPhoneBlackoutActive = !it.isPhoneBlackoutActive) }
    }

    fun updateCarConnectionType(type: Int) {
        _projectionState.update { it.copy(carConnectionType = type) }
    }

    fun setCarDisplayMode(mode: CarDisplayMode) {
        _projectionState.update { it.copy(carDisplayMode = mode) }
    }

    fun updateCarSurfaceInfo(ready: Boolean, width: Int, height: Int) {
        _projectionState.update { current ->
            val updatedConn = if (ready && current.carConnectionType == androidx.car.app.connection.CarConnection.CONNECTION_TYPE_NOT_CONNECTED) {
                androidx.car.app.connection.CarConnection.CONNECTION_TYPE_PROJECTION
            } else {
                current.carConnectionType
            }
            current.copy(
                isCarSurfaceReady = ready,
                carConnectionType = updatedConn,
                carSurfaceWidth = width.coerceAtLeast(1),
                carSurfaceHeight = height.coerceAtLeast(1)
            )
        }
    }

    fun setError(message: String?) {
        _projectionState.update { it.copy(lastError = message) }
    }

    /**
     * Executes a 1-tap App Combo from either the Yaris Cross car screen or the S24 Ultra Dashboard.
     */
    fun launchAppCombo(context: Context, combo: AppCombo) {
        val appCtx = context.applicationContext
        val prefsRepo = CarCastPreferencesRepository(appCtx)

        if (!combo.mediaUrl.isNullOrBlank()) {
            ioScope.launch {
                prefsRepo.updateSelectedMediaUrl(combo.mediaUrl)
                prefsRepo.updateDuoScreenEnabled(combo.enableDuoScreen)
            }
        }

        setCarDisplayMode(combo.targetMode)

        if (combo.launchPackages.isNotEmpty()) {
            combo.launchPackages.forEachIndexed { index, pkg ->
                val delayMs = index * 950L
                mainHandler.postDelayed({
                    val intent = appCtx.packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { appCtx.startActivity(intent) }
                    }
                }, delayMs)
            }
        }
    }

    fun attachMediaProjection(
        projection: MediaProjection,
        width: Int,
        height: Int,
        dpi: Int
    ) {
        releaseProjectionInternal()
        mediaProjection = projection
        mirrorWidth = ensureEven(width.coerceAtLeast(640))
        mirrorHeight = ensureEven(height.coerceAtLeast(360))
        mirrorDpi = dpi.coerceIn(140, 320)

        projection.registerCallback(projectionCallback, mainHandler)

        // Mark mirroring active immediately so CarCastSurfaceRenderer releases its Presentation
        // and hands over the direct Android Auto host Surface. Never call createVirtualDisplay
        // with a null Surface on Android 14-16 (Samsung One UI stalls frame capture if created null).
        _projectionState.update { it.copy(isMirroringActive = true, lastError = null) }

        val readySurface = activeTargetSurface?.takeIf { it.isValid }
        if (readySurface != null) {
            createOrAttachVirtualDisplay(readySurface)
        }
    }

    fun attachMirrorTargetSurface(
        surface: Surface?,
        width: Int,
        height: Int,
        dpi: Int = mirrorDpi
    ) {
        if (surface == null) {
            detachMirrorTargetSurface(activeTargetSurface)
            return
        }
        if (!surface.isValid) return

        activeTargetSurface = surface
        if (width > 0 && height > 0) {
            val qualityMaxH = _appSettings.value.mirrorQuality.maxHeight
            val scaledHeight = height.coerceAtMost(qualityMaxH)
            val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
            mirrorHeight = ensureEven(scaledHeight.coerceAtLeast(360))
            mirrorWidth = ensureEven((mirrorHeight * aspect).toInt().coerceAtLeast(640))
        }
        mirrorDpi = dpi.coerceIn(140, 320)

        if (mediaProjection != null) {
            createOrAttachVirtualDisplay(surface)
        }
    }

    private fun createOrAttachVirtualDisplay(surface: Surface) {
        val projection = mediaProjection ?: return
        if (!surface.isValid) return

        val existingVd = virtualDisplay
        if (existingVd != null) {
            try {
                existingVd.resize(mirrorWidth, mirrorHeight, mirrorDpi)
                existingVd.surface = surface
                _projectionState.update { it.copy(isMirroringActive = true, lastError = null) }
                return
            } catch (_: Throwable) {
                // Fall through and cleanly recreate VirtualDisplay on the new Surface
                try {
                    existingVd.surface = null
                    existingVd.release()
                } catch (_: Throwable) {
                }
                virtualDisplay = null
            }
        }

        try {
            virtualDisplay = projection.createVirtualDisplay(
                "CarCastMirrorDisplay",
                mirrorWidth,
                mirrorHeight,
                mirrorDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                mainHandler
            )
            _projectionState.update { it.copy(isMirroringActive = true, lastError = null) }
        } catch (t: Throwable) {
            _projectionState.update {
                it.copy(
                    lastError = "Không thể gắn luồng chiếu vào màn xe: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
            }
        }
    }

    fun detachMirrorTargetSurface(surface: Surface?) {
        if (surface == null || activeTargetSurface == surface) {
            activeTargetSurface = null
            val vd = virtualDisplay
            if (vd != null) {
                try {
                    vd.surface = null
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopMediaProjection() {
        releaseProjectionInternal()
    }

    private fun ensureEven(value: Int): Int = if (value % 2 == 0) value else value + 1

    private fun releaseProjectionInternal() {
        try {
            virtualDisplay?.surface = null
            virtualDisplay?.release()
        } catch (_: Throwable) {
        }
        virtualDisplay = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
        } catch (_: Throwable) {
        }
        try {
            mediaProjection?.stop()
        } catch (_: Throwable) {
        }
        mediaProjection = null
        _projectionState.update { it.copy(isMirroringActive = false) }
    }
}
