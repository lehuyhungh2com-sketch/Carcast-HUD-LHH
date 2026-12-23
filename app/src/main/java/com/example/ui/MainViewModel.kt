package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.CarCastPreferencesRepository
import com.example.data.CarCastStateHolder
import com.example.model.AppCombo
import com.example.model.AppSettings
import com.example.model.CarDisplayMode
import com.example.model.CockpitTheme
import com.example.model.MirrorQuality
import com.example.model.ProjectionState
import com.example.model.VietMapHudData
import com.example.model.VoiceAssistantState
import com.example.service.CarTouchAccessibilityService
import com.example.service.ProjectionForegroundService
import com.example.service.VietMapNotificationListenerService
import com.example.update.GitHubUpdateChecker
import com.example.update.UpdateCheckState
import com.example.voice.VoiceCommandController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = CarCastPreferencesRepository(application)
    private var carConnection: CarConnection? = null

    val projectionState: StateFlow<ProjectionState> = CarCastStateHolder.projectionState
    val appSettings: StateFlow<AppSettings> = CarCastStateHolder.appSettings
    val vietMapHud: StateFlow<VietMapHudData> = CarCastStateHolder.vietMapHud
    val voiceState: StateFlow<VoiceAssistantState> = CarCastStateHolder.voiceState
    val isAccessibilityEnabled: StateFlow<Boolean> = CarTouchAccessibilityService.isRunning
    val isNotificationListenerConnected: StateFlow<Boolean> = VietMapNotificationListenerService.isConnected

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val carConnectionObserver = Observer<Int> { type ->
        CarCastStateHolder.updateCarConnectionType(type)
    }

    init {
        if (hasCarConnectionProvider(application)) {
            runCatching {
                CarConnection(application).also { conn ->
                    carConnection = conn
                    conn.type.observeForever(carConnectionObserver)
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.settingsFlow.collectLatest { settings ->
                CarCastStateHolder.updateAppSettings(settings)
            }
        }
        checkForUpdates()
    }

    private fun hasCarConnectionProvider(context: Application): Boolean {
        val pm = context.packageManager
        val providerInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveContentProvider(
                    CAR_CONNECTION_AUTHORITY,
                    PackageManager.ComponentInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.resolveContentProvider(CAR_CONNECTION_AUTHORITY, 0)
            }
        }.getOrNull()
        return providerInfo != null
    }

    override fun onCleared() {
        carConnection?.type?.removeObserver(carConnectionObserver)
        carConnection = null
        super.onCleared()
    }

    fun setMirrorQuality(quality: MirrorQuality) {
        viewModelScope.launch { prefsRepo.updateMirrorQuality(quality) }
    }

    fun setAutoLandscapeVideo(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateAutoLandscapeVideo(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateKeepScreenOn(enabled) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefsRepo.updateDarkTheme(dark) }
    }

    fun setSelectedMediaUrl(url: String) {
        val normalized = normalizeUrl(url)
        viewModelScope.launch { prefsRepo.updateSelectedMediaUrl(normalized) }
    }

    fun setLicensePlate(plate: String) {
        viewModelScope.launch { prefsRepo.updateLicensePlate(plate) }
    }

    fun setCockpitTheme(theme: CockpitTheme) {
        viewModelScope.launch { prefsRepo.updateCockpitTheme(theme) }
    }

    fun setDuoScreenEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateDuoScreenEnabled(enabled) }
    }

    fun setShowVietMapHudOverlay(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateShowVietMapHudOverlay(enabled) }
    }

    fun setCarDisplayMode(mode: CarDisplayMode) {
        CarCastStateHolder.setCarDisplayMode(mode)
    }

    fun togglePhoneBlackout() {
        CarCastStateHolder.togglePhoneBlackout()
    }

    fun setPhoneBlackout(active: Boolean) {
        CarCastStateHolder.setPhoneBlackout(active)
    }

    fun launchAppCombo(combo: AppCombo) {
        CarCastStateHolder.launchAppCombo(getApplication(), combo)
    }

    fun toggleVoiceCommand(): Boolean {
        return VoiceCommandController.toggleListening(getApplication())
    }

    fun clearVoiceBanner() {
        CarCastStateHolder.clearVoiceBanner()
    }

    fun startMirroring(resultCode: Int, data: Intent) {
        CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MIRROR_PHONE)
        ProjectionForegroundService.startMirror(getApplication(), resultCode, data)
    }

    fun stopMirroring() {
        ProjectionForegroundService.stopMirror(getApplication())
    }

    fun clearError() {
        CarCastStateHolder.setError(null)
    }

    fun isNotificationListenerGranted(): Boolean {
        return VietMapNotificationListenerService.isPermissionGranted(getApplication())
    }

    fun isPackageInstalled(packageName: String): Boolean {
        val pm = getApplication<Application>().packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun launchExternalApp(packageName: String): Boolean {
        val app = getApplication<Application>()
        val launchIntent = app.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            app.startActivity(launchIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openAppDetailsSettings(packageName: String): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    fun openOverlayPermissionSettings(packageName: String): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    fun openAccessibilitySettings(): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    fun openNotificationListenerSettings(): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    fun openOwnAppDetailsSettings(): Boolean {
        return openAppDetailsSettings(getApplication<Application>().packageName)
    }

    fun openPlayStoreListing(packageName: String) {
        openExternalUrl("https://play.google.com/store/apps/details?id=$packageName")
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateCheckState.Checking) return
        _updateState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            _updateState.value = GitHubUpdateChecker.checkLatestRelease(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE
            )
        }
    }

    fun openExternalUrl(url: String): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    fun dialAuthorPhone(): Boolean {
        val app = getApplication<Application>()
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:0919709286")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    companion object {
        const val PKG_GOOGLE_MAPS = "com.google.android.apps.maps"
        const val PKG_VIETMAP_LIVE = "vn.vietmap.live"
        const val PKG_ANDROID_AUTO = "com.google.android.projection.gearhead"
        const val CAR_CONNECTION_AUTHORITY = "androidx.car.app.connection"
    }
}
