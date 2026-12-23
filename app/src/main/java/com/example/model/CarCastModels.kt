package com.example.model

import androidx.car.app.connection.CarConnection

enum class CarDisplayMode(val label: String, val shortCarLabel: String) {
    COCKPIT_HOME("Buồng lái Yaris", "Trang chủ"),
    MEDIA_TV("TV & YouTube xe", "TV/Web"),
    MIRROR_PHONE("Phản chiếu S24", "Chiếu S24")
}

enum class CockpitTheme(
    val label: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val surfaceTintHex: Long
) {
    EMERALD_NIGHT(
        label = "Buồng lái Ngọc",
        accentHex = 0xFF34D399,
        secondaryHex = 0xFF22D3EE,
        surfaceTintHex = 0xFF0A1D1B
    ),
    CYAN_HORIZON(
        label = "Xanh Đại dương",
        accentHex = 0xFF22D3EE,
        secondaryHex = 0xFF38BDF8,
        surfaceTintHex = 0xFF0B1628
    ),
    AMBER_SPORT(
        label = "Thể thao Hổ phách",
        accentHex = 0xFFF59E0B,
        secondaryHex = 0xFFFB923C,
        surfaceTintHex = 0xFF1F160A
    )
}

enum class MediaCommand {
    NEXT,
    PREVIOUS,
    PLAY_PAUSE,
    WEB_BACK
}

enum class MirrorQuality(val label: String, val maxHeight: Int) {
    SMOOTH_720P("720p Mượt (Khuyên dùng)", 720),
    CRISP_1080P("1080p Sắc nét", 1080)
}

data class MediaChannel(
    val id: String,
    val name: String,
    val category: String,
    val url: String,
    val description: String
)

data class AppCombo(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetMode: CarDisplayMode,
    val launchPackages: List<String> = emptyList(),
    val mediaUrl: String? = null,
    val enableDuoScreen: Boolean = false
)

data class VietMapHudData(
    val speedLimitKmh: Int? = null,
    val currentSpeedKmh: Int? = null,
    val alertText: String? = null,
    val distanceText: String? = null,
    val roadOrNavText: String? = null,
    val rawTitle: String = "",
    val rawText: String = "",
    val isLive: Boolean = false,
    val updatedAtMs: Long = 0L
)

data class VoiceAssistantState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val lastCommandSummary: String = "",
    val errorMessage: String? = null,
    val updatedAtMs: Long = 0L
)

data class AppSettings(
    val mirrorQuality: MirrorQuality = MirrorQuality.SMOOTH_720P,
    val autoLandscapeVideo: Boolean = true,
    val keepScreenOn: Boolean = true,
    val darkTheme: Boolean = true,
    val selectedMediaUrl: String = DEFAULT_MEDIA_CHANNELS.first().url,
    val licensePlate: String = "30K-888.88",
    val cockpitTheme: CockpitTheme = CockpitTheme.EMERALD_NIGHT,
    val duoScreenEnabled: Boolean = true,
    val showVietMapHudOverlay: Boolean = true
)

data class ProjectionState(
    val isMirroringActive: Boolean = false,
    val carConnectionType: Int = CarConnection.CONNECTION_TYPE_NOT_CONNECTED,
    val carDisplayMode: CarDisplayMode = CarDisplayMode.COCKPIT_HOME,
    val carSurfaceWidth: Int = 1280,
    val carSurfaceHeight: Int = 720,
    val isCarSurfaceReady: Boolean = false,
    val isPhoneBlackoutActive: Boolean = false,
    val currentMediaTitle: String = "CarCast YouTube & TV",
    val lastError: String? = null
)

val DEFAULT_MEDIA_CHANNELS = listOf(
    MediaChannel(
        id = "youtube",
        name = "YouTube",
        category = "Video",
        url = "https://m.youtube.com",
        description = "Xem YouTube toàn màn hình ngang hoặc DuoScreen kèm HUD VietMap"
    ),
    MediaChannel(
        id = "vtvgo",
        name = "VTVgo",
        category = "Truyền hình",
        url = "https://vtvgo.vn",
        description = "Kênh VTV1 – VTV9 & thể thao trực tuyến"
    ),
    MediaChannel(
        id = "tv360",
        name = "TV360",
        category = "Truyền hình",
        url = "https://tv360.vn",
        description = "Truyền hình trực tuyến & phim"
    ),
    MediaChannel(
        id = "fptplay",
        name = "FPT Play",
        category = "Truyền hình",
        url = "https://fptplay.vn",
        description = "Kênh giải trí, tin tức và bóng đá"
    ),
    MediaChannel(
        id = "htv",
        name = "HTV Online",
        category = "Truyền hình",
        url = "https://hplus.com.vn",
        description = "Kênh truyền hình TP.HCM"
    ),
    MediaChannel(
        id = "ytmusic",
        name = "YouTube Music",
        category = "Âm nhạc",
        url = "https://music.youtube.com",
        description = "Nghe nhạc & MV khi dừng xe"
    )
)

val DEFAULT_APP_COMBOS = listOf(
    AppCombo(
        id = "combo_maps_vml",
        title = "Maps + VietMap",
        subtitle = "Mở VietMap Live nền + Google Maps",
        targetMode = CarDisplayMode.MIRROR_PHONE,
        launchPackages = listOf("vn.vietmap.live", "com.google.android.apps.maps")
    ),
    AppCombo(
        id = "combo_yt_duo",
        title = "YouTube + HUD",
        subtitle = "YouTube 65% + HUD & Đồng hồ 35%",
        targetMode = CarDisplayMode.MEDIA_TV,
        mediaUrl = "https://m.youtube.com",
        enableDuoScreen = true
    ),
    AppCombo(
        id = "combo_vtv_duo",
        title = "VTVgo + HUD",
        subtitle = "Xem truyền hình VTVgo + HUD tốc độ",
        targetMode = CarDisplayMode.MEDIA_TV,
        mediaUrl = "https://vtvgo.vn",
        enableDuoScreen = true
    )
)
