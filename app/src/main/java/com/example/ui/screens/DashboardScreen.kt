package com.example.ui.screens

import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppCombo
import com.example.model.CarDisplayMode
import com.example.model.DEFAULT_APP_COMBOS
import com.example.model.ProjectionState
import com.example.model.VietMapHudData
import com.example.model.VoiceAssistantState
import com.example.ui.theme.HudAmber
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudGreen
import com.example.ui.theme.HudRed
import com.example.ui.theme.MonoFontFamily
import com.example.update.GitHubUpdateChecker
import com.example.update.UpdateCheckState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    projectionState: ProjectionState,
    vietMapHud: VietMapHudData,
    voiceState: VoiceAssistantState,
    updateState: UpdateCheckState,
    isAccessibilityEnabled: Boolean,
    isNotifListenerEnabled: Boolean,
    isGoogleMapsInstalled: Boolean,
    isVietMapInstalled: Boolean,
    onRequestMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onSelectCarMode: (CarDisplayMode) -> Unit,
    onTogglePhoneBlackout: () -> Unit,
    onTriggerVoice: () -> Unit,
    onDismissVoiceBanner: () -> Unit,
    onLaunchCombo: (AppCombo) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit,
    onDialAuthor: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenOwnAppDetails: () -> Unit,
    onLaunchVietMap: () -> Unit,
    onLaunchGoogleMaps: () -> Unit,
    onOpenVietMapOverlaySettings: () -> Unit,
    onInstallVietMap: () -> Unit,
    onOpenTvTab: () -> Unit,
    onOpenGuideTab: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCarConnected = projectionState.carConnectionType == CarConnection.CONNECTION_TYPE_PROJECTION ||
        projectionState.carConnectionType == CarConnection.CONNECTION_TYPE_NATIVE

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (updateState is UpdateCheckState.UpdateAvailable) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.border(
                            1.5.dp,
                            HudGreen,
                            MaterialTheme.shapes.medium
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "Cập nhật phiên bản mới",
                                    tint = HudGreen
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Có bản cập nhật mới ${updateState.release.tagName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HudGreen
                                    )
                                    Text(
                                        text = "Bản hiện tại v${updateState.currentVersion} → Bấm cập nhật để tải APK trực tiếp từ GitHub và cài đè.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { onOpenUpdateUrl(updateState.release.bestUpdateUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_update_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Cập nhật ngay (${updateState.release.tagName})")
                            }
                        }
                    }
                }
            }

            if (!projectionState.lastError.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = projectionState.lastError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissError) {
                                Text("Đóng")
                            }
                        }
                    }
                }
            }

            // Live Voice Assistant Status Banner
            if (voiceState.isListening || voiceState.lastCommandSummary.isNotBlank() || !voiceState.errorMessage.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.border(
                            1.dp,
                            if (voiceState.errorMessage != null) HudRed else HudCyan,
                            MaterialTheme.shapes.medium
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Trợ lý giọng nói",
                                tint = if (voiceState.errorMessage != null) HudRed else HudCyan
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        voiceState.isListening -> "Đang nghe lệnh tiếng Việt..."
                                        voiceState.errorMessage != null -> "Giọng nói"
                                        else -> "Đã thực hiện lệnh"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (voiceState.errorMessage != null) HudRed else HudCyan
                                )
                                Text(
                                    text = when {
                                        voiceState.isListening -> voiceState.partialTranscript
                                        !voiceState.errorMessage.isNullOrBlank() -> voiceState.errorMessage
                                        else -> voiceState.lastCommandSummary
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            TextButton(onClick = onDismissVoiceBanner) {
                                Text("Ẩn")
                            }
                        }
                    }
                }
            }

            // 1. Hero Connection, Mirroring, Voice & OLED Blackout Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            MaterialTheme.shapes.large
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isCarConnected) HudGreen else HudAmber)
                                )
                                Text(
                                    text = when (projectionState.carConnectionType) {
                                        CarConnection.CONNECTION_TYPE_PROJECTION ->
                                            "Đã kết nối Android Auto (Yaris Cross)"
                                        CarConnection.CONNECTION_TYPE_NATIVE ->
                                            "Đã kết nối Android Automotive"
                                        else -> "Chờ kết nối xe Toyota Yaris Cross"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isCarConnected) HudGreen else HudAmber
                                )
                            }
                            Icon(
                                imageVector = if (projectionState.isMirroringActive) {
                                    Icons.Rounded.CastConnected
                                } else {
                                    Icons.Rounded.DirectionsCar
                                },
                                contentDescription = "Trạng thái kết nối",
                                tint = if (projectionState.isMirroringActive) HudGreen else HudCyan
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (projectionState.isMirroringActive) {
                                    "Đang phản chiếu toàn màn hình S24 Ultra"
                                } else {
                                    "Buồng lái & Phản chiếu S24 Ultra"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Chọn Trang chủ Buồng lái Yaris, TV/YouTube DuoScreen hoặc Phản chiếu toàn màn hình kèm bong bóng VietMap Live.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!projectionState.isMirroringActive) {
                            Button(
                                onClick = onRequestMirroring,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_mirror_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Bắt đầu phản chiếu toàn màn hình")
                            }
                        } else {
                            Button(
                                onClick = onStopMirroring,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stop_mirror_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Dừng phản chiếu")
                            }
                            Text(
                                text = if (projectionState.isCarSurfaceReady) {
                                    "Màn hình Yaris Cross đang nhận hình (${projectionState.carSurfaceWidth}x${projectionState.carSurfaceHeight})."
                                } else {
                                    "Đã bật nguồn chiếu trên S24 Ultra — Hãy mở biểu tượng CarCast HUD trên màn hình Android Auto của xe (không mở đồng thời Fermata Auto để tránh treo máy)."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (projectionState.isCarSurfaceReady) HudGreen else HudAmber
                            )
                        }

                        // Voice Command + OLED Phone Blackout quick buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTriggerVoice,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_command_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = if (voiceState.isListening) HudGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (voiceState.isListening) "Đang nghe..." else "Nói lệnh VN")
                            }

                            OutlinedButton(
                                onClick = onTogglePhoneBlackout,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("oled_blackout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    tint = if (projectionState.isPhoneBlackoutActive) HudAmber else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (projectionState.isPhoneBlackoutActive) "Bật sáng ĐT" else "Tắt màn ĐT")
                            }
                        }

                        // Car display mode selector (Cockpit Home / TV-Web / Mirror S24)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Chế độ hiển thị trên màn hình xe",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CarDisplayMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = projectionState.carDisplayMode == mode,
                                        onClick = { onSelectCarMode(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("car_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Bộ ứng dụng 1 chạm (App Combos)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Bộ ứng dụng 1 chạm (App Combos)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Mở nhanh đúng cặp ứng dụng hoặc chế độ DuoScreen trên màn Yaris Cross.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        DEFAULT_APP_COMBOS.forEach { combo ->
                            OutlinedButton(
                                onClick = { onLaunchCombo(combo) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("combo_${combo.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = combo.title,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = combo.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Mục 4: VietMap Live HUD Notification Reader Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        if (isNotifListenerEnabled) HudGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (isNotifListenerEnabled) HudGreen else HudAmber
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isNotifListenerEnabled) {
                                        "HUD đọc cảnh báo VietMap Live: Đã bật"
                                    } else {
                                        "HUD đọc cảnh báo VietMap Live: Chưa cấp quyền"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isNotifListenerEnabled) HudGreen else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (vietMapHud.isLive) {
                                        listOfNotNull(
                                            vietMapHud.speedLimitKmh?.let { "Giới hạn $it km/h" },
                                            vietMapHud.alertText,
                                            vietMapHud.distanceText,
                                            vietMapHud.roadOrNavText
                                        ).joinToString(" · ")
                                    } else if (isNotifListenerEnabled) {
                                        "Đã sẵn sàng đọc tốc độ & camera từ thông báo chạy nền của VietMap Live để vẽ lên Trang chủ & DuoScreen."
                                    } else {
                                        "Cấp quyền Truy cập thông báo để CarCast HUD tự vẽ biển tốc độ & cảnh báo camera của VietMap Live ngay cả khi đang xem TV/YouTube trên màn xe."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (vietMapHud.isLive && vietMapHud.speedLimitKmh != null) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(3.5.dp, HudRed, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = vietMapHud.speedLimitKmh.toString(),
                                        color = Color(0xFF0F172A),
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }

                        if (!isNotifListenerEnabled) {
                            Button(
                                onClick = onOpenNotificationListenerSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_notif_listener_button")
                            ) {
                                Text("Bật quyền Truy cập thông báo (HUD VietMap)")
                            }
                        }
                    }
                }
            }

            // 4. Two-Way Car Touchscreen Control (Accessibility Service)
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        if (isAccessibilityEnabled) HudGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = if (isAccessibilityEnabled) HudGreen else HudAmber
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAccessibilityEnabled) {
                                        "Cảm ứng màn hình xe: Đã bật"
                                    } else {
                                        "Cảm ứng màn hình xe: Chưa bật Trợ năng"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isAccessibilityEnabled) HudGreen else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isAccessibilityEnabled) {
                                        "Chạm, cuộn và bấm Quay lại / Trang chủ trực tiếp trên màn hình Yaris Cross."
                                    } else {
                                        "Bật Trợ năng 'CarCast HUD – Chạm màn hình xe' để chạm điều khiển ứng dụng khi đang phản chiếu S24 Ultra."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!isAccessibilityEnabled) {
                            Text(
                                text = "Mẹo S24 Ultra: Nếu mục Trợ năng hoặc Thông báo bị mờ 'Cài đặt bị hạn chế', bấm '1. Mở hạn chế S24' → dấu 3 chấm góc trên phải → 'Cho phép cài đặt bị hạn chế'.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenOwnAppDetails,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("unlock_restricted_settings_button")
                                ) {
                                    Text("1. Mở hạn chế S24")
                                }
                                Button(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_accessibility_settings_button")
                                ) {
                                    Text("2. Bật Trợ năng")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Manual Launch Shortcuts (VietMap Live + Google Maps + YouTube/TV)
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Mở nhanh ứng dụng & Trình phát TV",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Mở VietMap Live trước rồi mở Google Maps để tránh loạn định vị GPS.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isVietMapInstalled) {
                                Button(
                                    onClick = onLaunchVietMap,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("launch_vietmap_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = "VietMap Live",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onInstallVietMap,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("install_vietmap_button")
                                ) {
                                    Text(
                                        text = "Cài VietMap",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onLaunchGoogleMaps,
                                enabled = isGoogleMapsInstalled,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("launch_gmaps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = if (isGoogleMapsInstalled) "Google Maps" else "Chưa cài Maps",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = onOpenTvTab,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_tv_tab_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Mở trình phát YouTube & TV toàn màn hình")
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isVietMapInstalled) {
                                TextButton(
                                    onClick = onOpenVietMapOverlaySettings,
                                    modifier = Modifier.testTag("vietmap_overlay_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GpsFixed,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = "Quyền nổi VietMap",
                                        maxLines = 1
                                    )
                                }
                            }
                            TextButton(
                                onClick = onOpenGuideTab,
                                modifier = Modifier.testTag("open_gps_fix_guide_button")
                            ) {
                                Text(
                                    text = "Hướng dẫn GPS →",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 6. Version, Quick Update & Author Copyright Footer
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        if (updateState is UpdateCheckState.UpdateAvailable) {
                            HudGreen.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        },
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CarCast HUD v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )

                        // Live update status feedback right where the user taps
                        when (updateState) {
                            is UpdateCheckState.Idle -> {
                                Text(
                                    text = "Kiểm tra bản APK mới nhất trực tiếp từ GitHub Releases.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            is UpdateCheckState.Checking -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Đang kiểm tra phiên bản trên GitHub...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            is UpdateCheckState.UpToDate -> {
                                Text(
                                    text = "Bạn đang dùng phiên bản mới nhất (v${updateState.currentVersion}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudGreen,
                                    textAlign = TextAlign.Center
                                )
                            }
                            is UpdateCheckState.UpdateAvailable -> {
                                Text(
                                    text = "Đã có phiên bản mới ${updateState.release.tagName}! Bấm nút bên dưới để tải APK và cài đè.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudGreen,
                                    textAlign = TextAlign.Center
                                )
                            }
                            is UpdateCheckState.NoReleaseYet -> {
                                Text(
                                    text = updateState.detailMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudAmber,
                                    textAlign = TextAlign.Center
                                )
                            }
                            is UpdateCheckState.Error -> {
                                Text(
                                    text = updateState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudAmber,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (updateState is UpdateCheckState.UpdateAvailable) {
                            Button(
                                onClick = { onOpenUpdateUrl(updateState.release.bestUpdateUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("footer_download_update_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Tải & Cập nhật ${updateState.release.tagName}")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCheckForUpdates,
                                enabled = updateState !is UpdateCheckState.Checking,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_check_update_button")
                            ) {
                                Text(
                                    text = if (updateState is UpdateCheckState.Checking) "Đang kiểm tra..." else "Kiểm tra cập nhật",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val url = if (updateState is UpdateCheckState.NoReleaseYet) {
                                        GitHubUpdateChecker.ACTIONS_PAGE_URL
                                    } else {
                                        GitHubUpdateChecker.RELEASES_PAGE_URL
                                    }
                                    onOpenUpdateUrl(url)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_open_github_button")
                            ) {
                                Text(
                                    text = if (updateState is UpdateCheckState.NoReleaseYet) "Xem Actions" else "Trang GitHub",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        Text(
                            text = stringResource(R.string.copyright_owner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        TextButton(
                            onClick = onDialAuthor,
                            modifier = Modifier.testTag("dashboard_author_tel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = "Gọi điện tác giả",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.copyright_tel))
                        }
                    }
                }
            }
        }
    }
}
