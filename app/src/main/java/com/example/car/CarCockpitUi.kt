package com.example.car

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppCombo
import com.example.model.AppSettings
import com.example.model.CarDisplayMode
import com.example.model.DEFAULT_APP_COMBOS
import com.example.model.DEFAULT_MEDIA_CHANNELS
import com.example.model.MediaCommand
import com.example.model.ProjectionState
import com.example.model.VietMapHudData
import com.example.model.VoiceAssistantState
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.HudAmber
import com.example.ui.theme.HudGreen
import com.example.ui.theme.HudRed
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val CAR_DOCK_HEIGHT_DP = 54
const val CAR_DUO_SIDE_RATIO = 0.34f

@Composable
fun CarCockpitOverlayRoot(
    state: ProjectionState,
    settings: AppSettings,
    vietMapHud: VietMapHudData,
    voiceState: VoiceAssistantState,
    isFullscreenVideo: Boolean,
    visibleArea: Rect,
    surfaceWidthPx: Int,
    surfaceHeightPx: Int,
    onSelectMode: (CarDisplayMode) -> Unit,
    onSelectChannelUrl: (String) -> Unit,
    onLaunchCombo: (AppCombo) -> Unit,
    onToggleDuoScreen: () -> Unit,
    onTogglePhoneBlackout: () -> Unit,
    onTriggerVoice: () -> Unit,
    onMediaCommand: (MediaCommand) -> Unit
) {
    if (isFullscreenVideo) return

    val density = LocalDensity.current
    val safePadding = if (!visibleArea.isEmpty && surfaceWidthPx > 0 && surfaceHeightPx > 0) {
        with(density) {
            PaddingValues(
                start = visibleArea.left.coerceAtLeast(0).toDp(),
                top = visibleArea.top.coerceAtLeast(0).toDp(),
                end = (surfaceWidthPx - visibleArea.right).coerceAtLeast(0).toDp(),
                bottom = (surfaceHeightPx - visibleArea.bottom).coerceAtLeast(0).toDp()
            )
        }
    } else {
        PaddingValues(12.dp)
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val accent = Color(settings.cockpitTheme.accentHex)
    val surfaceTint = Color(settings.cockpitTheme.surfaceTintHex)

    val showVoiceBanner = voiceState.isListening ||
        ((voiceState.lastCommandSummary.isNotBlank() || !voiceState.errorMessage.isNullOrBlank()) &&
            (nowMs - voiceState.updatedAtMs) in 0..4500L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(safePadding)
    ) {
        when {
            state.carDisplayMode == CarDisplayMode.COCKPIT_HOME ||
                (state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && !state.isMirroringActive) -> {
                CarCockpitHomeContent(
                    nowMs = nowMs,
                    state = state,
                    settings = settings,
                    vietMapHud = vietMapHud,
                    accent = accent,
                    surfaceTint = surfaceTint,
                    onSelectMode = onSelectMode,
                    onSelectChannelUrl = onSelectChannelUrl,
                    onLaunchCombo = onLaunchCombo,
                    onToggleDuoScreen = onToggleDuoScreen,
                    onTogglePhoneBlackout = onTogglePhoneBlackout,
                    onTriggerVoice = onTriggerVoice,
                    onMediaCommand = onMediaCommand
                )
            }

            state.carDisplayMode == CarDisplayMode.MEDIA_TV -> {
                CarMediaTvOverlayContent(
                    nowMs = nowMs,
                    state = state,
                    settings = settings,
                    vietMapHud = vietMapHud,
                    accent = accent,
                    surfaceTint = surfaceTint,
                    onSelectMode = onSelectMode,
                    onSelectChannelUrl = onSelectChannelUrl,
                    onToggleDuoScreen = onToggleDuoScreen,
                    onTogglePhoneBlackout = onTogglePhoneBlackout,
                    onTriggerVoice = onTriggerVoice,
                    onMediaCommand = onMediaCommand
                )
            }

            state.carDisplayMode == CarDisplayMode.MIRROR_PHONE && state.isMirroringActive -> {
                // Draw crisp floating VietMap Live Speed & Camera Bubble over the mirrored S24 screen
                // whenever VietMap Live is posting live alerts/speed limits (works even if VietMap Live
                // hides its native phone bubble while connected to Android Auto!).
                if (settings.showVietMapHudOverlay && vietMapHud.isLive) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xE80A111F))
                            .border(
                                1.5.dp,
                                if (vietMapHud.alertText != null) HudAmber else accent.copy(alpha = 0.8f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VietMapSpeedSignBadge(hud = vietMapHud, accent = accent)
                        Column {
                            Text(
                                text = vietMapHud.alertText ?: "VietMap Live",
                                color = if (vietMapHud.alertText != null) HudAmber else accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val detail = listOfNotNull(
                                vietMapHud.currentSpeedKmh?.let { "$it km/h" },
                                vietMapHud.distanceText,
                                vietMapHud.roadOrNavText
                            ).distinct().joinToString(" · ")
                            if (detail.isNotBlank()) {
                                Text(
                                    text = detail,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Voice Assistant Banner across all car modes
        AnimatedVisibility(
            visible = showVoiceBanner,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 16.dp, end = 16.dp)
        ) {
            CarVoiceBanner(
                voiceState = voiceState,
                accent = accent,
                onTapMic = onTriggerVoice
            )
        }
    }
}

@Composable
private fun CarCockpitHomeContent(
    nowMs: Long,
    state: ProjectionState,
    settings: AppSettings,
    vietMapHud: VietMapHudData,
    accent: Color,
    surfaceTint: Color,
    onSelectMode: (CarDisplayMode) -> Unit,
    onSelectChannelUrl: (String) -> Unit,
    onLaunchCombo: (AppCombo) -> Unit,
    onToggleDuoScreen: () -> Unit,
    onTogglePhoneBlackout: () -> Unit,
    onTriggerVoice: () -> Unit,
    onMediaCommand: (MediaCommand) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF060B14), surfaceTint, Color(0xFF0A111F))
                )
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Main Cockpit Body: Left "Xế yêu của tôi" (55%) + Right Clock / HUD / Combos (45%)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Toyota Yaris Cross Hero Card + Custom License Plate
            Box(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_yaris_cross_hero),
                    contentDescription = "Toyota Yaris Cross 2024",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Atmospheric bottom & top scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                )

                // Top Car Title Badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "YARIS CROSS 2024",
                        color = Color.White,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp
                    )
                }

                // Subtle Top-End Version & Copyright Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.52f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · © Lê Huy Hùng",
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Bottom Row: Authentic Vietnamese License Plate + Mirroring Hint
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Vietnamese License Plate
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(2.dp, Color(0xFF0F172A), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = settings.licensePlate,
                            color = Color(0xFF0F172A),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            letterSpacing = 1.sp
                        )
                    }

                    // Status chip
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (state.isMirroringActive) HudGreen else accent)
                        )
                        Text(
                            text = if (state.isMirroringActive) "S24 đang chiếu" else settings.cockpitTheme.label,
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Right: Clock + Live VietMap HUD + Quick Launch + 1-Tap Combos
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0D1626).copy(alpha = 0.90f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Clock & Date + VietMap HUD Speed Sign
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatCarTime(nowMs),
                            color = Color.White,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            lineHeight = 36.sp
                        )
                        Text(
                            text = formatVietnameseDate(nowMs),
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }

                    if (settings.showVietMapHudOverlay) {
                        VietMapSpeedSignBadge(
                            hud = vietMapHud,
                            accent = accent
                        )
                    }
                }

                // VietMap Live Alert Strip (real data only)
                if (settings.showVietMapHudOverlay) {
                    VietMapHudCompactBar(
                        hud = vietMapHud,
                        accent = accent
                    )
                }

                // Quick Launch 3 buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CockpitQuickTile(
                        title = "YouTube",
                        icon = Icons.Rounded.PlayArrow,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelectChannelUrl("https://m.youtube.com")
                            onSelectMode(CarDisplayMode.MEDIA_TV)
                        }
                    )
                    CockpitQuickTile(
                        title = "VTVgo",
                        icon = Icons.Rounded.Tv,
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelectChannelUrl("https://vtvgo.vn")
                            onSelectMode(CarDisplayMode.MEDIA_TV)
                        }
                    )
                    CockpitQuickTile(
                        title = "Chiếu S24",
                        icon = Icons.Rounded.Cast,
                        tint = HudAmber,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode(CarDisplayMode.MIRROR_PHONE) }
                    )
                }

                // Bộ ứng dụng 1 chạm (App Combos)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "BỘ ỨNG DỤNG 1 CHẠM",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DEFAULT_APP_COMBOS.take(2).forEach { combo ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .clickable { onLaunchCombo(combo) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = combo.title,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = combo.title,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Persistent Dock Bar
        CarBottomDockBar(
            state = state,
            settings = settings,
            accent = accent,
            onSelectMode = onSelectMode,
            onToggleDuoScreen = onToggleDuoScreen,
            onTogglePhoneBlackout = onTogglePhoneBlackout,
            onTriggerVoice = onTriggerVoice,
            onMediaCommand = onMediaCommand
        )
    }
}

@Composable
private fun CarMediaTvOverlayContent(
    nowMs: Long,
    state: ProjectionState,
    settings: AppSettings,
    vietMapHud: VietMapHudData,
    accent: Color,
    surfaceTint: Color,
    onSelectMode: (CarDisplayMode) -> Unit,
    onSelectChannelUrl: (String) -> Unit,
    onToggleDuoScreen: () -> Unit,
    onTogglePhoneBlackout: () -> Unit,
    onTriggerVoice: () -> Unit,
    onMediaCommand: (MediaCommand) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Upper region: WebView renders transparently underneath on the left!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (settings.duoScreenEnabled) {
                // Right 34% DuoScreen Side Cockpit Panel
                Row(modifier = Modifier.fillMaxSize()) {
                    // Transparent hole for carWebView (left 66%)
                    Spacer(modifier = Modifier.weight(1f - CAR_DUO_SIDE_RATIO))

                    Column(
                        modifier = Modifier
                            .weight(CAR_DUO_SIDE_RATIO)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF09111F), surfaceTint)
                                )
                            )
                            .border(1.dp, accent.copy(alpha = 0.28f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top: Clock + Expand Fullscreen button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = formatCarTime(nowMs),
                                    color = Color.White,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp
                                )
                                Text(
                                    text = "DUOSCREEN · ${settings.licensePlate}",
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable { onToggleDuoScreen() }
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Mở rộng toàn màn hình",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // VietMap Live HUD Widget
                        if (settings.showVietMapHudOverlay) {
                            VietMapHudPanel(
                                hud = vietMapHud,
                                accent = accent
                            )
                        }

                        // Quick Channels (2x2)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "ĐỔI NHANH KÊNH",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val topChannels = DEFAULT_MEDIA_CHANNELS.take(4)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                topChannels.take(2).forEach { ch ->
                                    val selected = settings.selectedMediaUrl.startsWith(ch.url)
                                    DuoChannelChip(
                                        label = ch.name,
                                        selected = selected,
                                        accent = accent,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSelectChannelUrl(ch.url) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                topChannels.drop(2).forEach { ch ->
                                    val selected = settings.selectedMediaUrl.startsWith(ch.url)
                                    DuoChannelChip(
                                        label = ch.name,
                                        selected = selected,
                                        accent = accent,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSelectChannelUrl(ch.url) }
                                    )
                                }
                            }
                        }

                        // Now playing label
                        Text(
                            text = state.currentMediaTitle,
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (settings.showVietMapHudOverlay && vietMapHud.isLive) {
                // Compact floating VietMap HUD pill over full-width YouTube/TV
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE60B1220))
                        .border(1.5.dp, HudAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VietMapSpeedSignBadge(hud = vietMapHud, accent = accent)
                    Column {
                        Text(
                            text = vietMapHud.alertText ?: "VietMap Live HUD",
                            color = HudAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        val detail = listOfNotNull(vietMapHud.distanceText, vietMapHud.roadOrNavText)
                            .joinToString(" · ")
                        if (detail.isNotBlank()) {
                            Text(
                                text = detail,
                                color = Color.White,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bottom Dock Bar
        CarBottomDockBar(
            state = state,
            settings = settings,
            accent = accent,
            onSelectMode = onSelectMode,
            onToggleDuoScreen = onToggleDuoScreen,
            onTogglePhoneBlackout = onTogglePhoneBlackout,
            onTriggerVoice = onTriggerVoice,
            onMediaCommand = onMediaCommand
        )
    }
}

@Composable
private fun CarBottomDockBar(
    state: ProjectionState,
    settings: AppSettings,
    accent: Color,
    onSelectMode: (CarDisplayMode) -> Unit,
    onToggleDuoScreen: () -> Unit,
    onTogglePhoneBlackout: () -> Unit,
    onTriggerVoice: () -> Unit,
    onMediaCommand: (MediaCommand) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CAR_DOCK_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xF00B1322))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left navigation toggles
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DockActionPill(
                icon = Icons.Rounded.Home,
                label = "Trang chủ",
                active = state.carDisplayMode == CarDisplayMode.COCKPIT_HOME,
                accent = accent,
                onClick = { onSelectMode(CarDisplayMode.COCKPIT_HOME) }
            )
            DockActionPill(
                icon = Icons.Rounded.Mic,
                label = "Nói lệnh",
                active = false,
                accent = accent,
                onClick = onTriggerVoice
            )
            DockActionPill(
                icon = Icons.Rounded.Tv,
                label = "TV/YT",
                active = state.carDisplayMode == CarDisplayMode.MEDIA_TV,
                accent = accent,
                onClick = { onSelectMode(CarDisplayMode.MEDIA_TV) }
            )
            if (state.carDisplayMode == CarDisplayMode.MEDIA_TV) {
                DockActionPill(
                    icon = if (settings.duoScreenEnabled) Icons.Rounded.CloseFullscreen else Icons.Rounded.Splitscreen,
                    label = if (settings.duoScreenEnabled) "Duo" else "Toàn màn",
                    active = settings.duoScreenEnabled,
                    accent = accent,
                    onClick = onToggleDuoScreen
                )
            } else {
                DockActionPill(
                    icon = Icons.Rounded.Cast,
                    label = "Chiếu S24",
                    active = state.carDisplayMode == CarDisplayMode.MIRROR_PHONE,
                    accent = accent,
                    onClick = { onSelectMode(CarDisplayMode.MIRROR_PHONE) }
                )
            }
            DockActionPill(
                icon = Icons.Rounded.DarkMode,
                label = if (state.isPhoneBlackoutActive) "Đã tối ĐT" else "Tắt màn ĐT",
                active = state.isPhoneBlackoutActive,
                accent = HudAmber,
                onClick = onTogglePhoneBlackout
            )
        }

        // Right compact media controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DockIconOnly(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Bài trước",
                onClick = { onMediaCommand(MediaCommand.PREVIOUS) }
            )
            DockIconOnly(
                icon = Icons.Rounded.PlayArrow,
                contentDescription = "Phát / Tạm dừng",
                highlighted = true,
                accent = accent,
                onClick = { onMediaCommand(MediaCommand.PLAY_PAUSE) }
            )
            DockIconOnly(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Bài tiếp theo",
                onClick = { onMediaCommand(MediaCommand.NEXT) }
            )
        }
    }
}

@Composable
private fun DockActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (active) accent else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color(0xFFE2E8F0),
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            color = if (active) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun DockIconOnly(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean = false,
    accent: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(if (highlighted) accent else Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) Color(0xFF041016) else Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun CockpitQuickTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun DuoChannelChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VietMapSpeedSignBadge(
    hud: VietMapHudData,
    accent: Color
) {
    val speedLimit = hud.speedLimitKmh
    if (hud.isLive && speedLimit != null) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(4.dp, HudRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = speedLimit.toString(),
                color = Color(0xFF0F172A),
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.5.dp, accent.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = "VietMap Live HUD",
                tint = if (hud.isLive) HudGreen else Color(0xFF94A3B8),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun VietMapHudCompactBar(
    hud: VietMapHudData,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (hud.isLive && hud.alertText != null) HudAmber.copy(alpha = 0.18f)
                else Color.White.copy(alpha = 0.06f)
            )
            .border(
                1.dp,
                if (hud.isLive && hud.alertText != null) HudAmber.copy(alpha = 0.6f)
                else Color.White.copy(alpha = 0.09f),
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (hud.alertText != null) Icons.Rounded.Warning else Icons.Rounded.Speed,
            contentDescription = null,
            tint = if (hud.alertText != null) HudAmber else if (hud.isLive) HudGreen else accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = when {
                hud.isLive && !hud.alertText.isNullOrBlank() ->
                    listOfNotNull(hud.alertText, hud.distanceText).joinToString(" · ")
                hud.isLive && !hud.roadOrNavText.isNullOrBlank() -> hud.roadOrNavText
                hud.isLive -> "VietMap Live HUD đang hoạt động"
                else -> "VietMap Live HUD: Đang chờ ứng dụng chạy nền"
            },
            color = if (hud.isLive) Color.White else Color(0xFF94A3B8),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VietMapHudPanel(
    hud: VietMapHudData,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(
                1.dp,
                if (hud.isLive && hud.alertText != null) HudAmber.copy(alpha = 0.7f)
                else accent.copy(alpha = 0.3f),
                RoundedCornerShape(14.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VietMapSpeedSignBadge(hud = hud, accent = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hud.isLive) (hud.alertText ?: "VietMap Live HUD") else "VietMap HUD",
                    color = if (hud.alertText != null) HudAmber else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        hud.isLive && !hud.distanceText.isNullOrBlank() -> hud.distanceText
                        hud.isLive && !hud.roadOrNavText.isNullOrBlank() -> hud.roadOrNavText
                        hud.isLive -> "Đang đọc cảnh báo thực tế"
                        else -> "Chờ VietMap Live chạy nền"
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CarVoiceBanner(
    voiceState: VoiceAssistantState,
    accent: Color,
    onTapMic: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xF20A1324))
            .border(
                1.5.dp,
                if (voiceState.errorMessage != null) HudRed else accent,
                RoundedCornerShape(18.dp)
            )
            .clickable { onTapMic() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (voiceState.isListening) accent else Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "Trợ lý giọng nói",
                tint = if (voiceState.isListening) Color(0xFF031018) else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Column {
            Text(
                text = when {
                    voiceState.isListening -> "Đang nghe lệnh tiếng Việt..."
                    voiceState.errorMessage != null -> "Giọng nói"
                    else -> "Đã nhận lệnh"
                },
                color = if (voiceState.errorMessage != null) HudRed else accent,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            Text(
                text = when {
                    voiceState.isListening -> voiceState.partialTranscript.ifBlank { "Nói: Chỉ đường đi..., Mở YouTube..." }
                    !voiceState.errorMessage.isNullOrBlank() -> voiceState.errorMessage
                    else -> voiceState.lastCommandSummary
                },
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatCarTime(nowMs: Long): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
}

private fun formatVietnameseDate(nowMs: Long): String {
    val formatted = SimpleDateFormat("EEEE, dd/MM", Locale("vi", "VN")).format(Date(nowMs))
    return formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("vi", "VN")) else it.toString() }
}
