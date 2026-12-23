package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppSettings
import com.example.model.CockpitTheme
import com.example.model.MirrorQuality
import com.example.ui.theme.HudAmber
import com.example.ui.theme.HudGreen
import com.example.ui.theme.MonoFontFamily
import com.example.update.GitHubUpdateChecker
import com.example.update.UpdateCheckState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudSettingsScreen(
    settings: AppSettings,
    updateState: UpdateCheckState,
    isNotifListenerEnabled: Boolean,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit,
    onDialAuthor: () -> Unit,
    onLicensePlateSave: (String) -> Unit,
    onCockpitThemeChange: (CockpitTheme) -> Unit,
    onDuoScreenChange: (Boolean) -> Unit,
    onShowVietMapHudChange: (Boolean) -> Unit,
    onQualityChange: (MirrorQuality) -> Unit,
    onAutoLandscapeChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenVietMapSettings: () -> Unit,
    onOpenVietMapOverlaySettings: () -> Unit,
    onOpenAndroidAutoSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var plateInput by remember { mutableStateOf(settings.licensePlate) }
    LaunchedEffect(settings.licensePlate) {
        plateInput = settings.licensePlate
    }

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
            // 1. Xế yêu của tôi & Buồng lái Yaris Cross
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = Color(settings.cockpitTheme.accentHex)
                            )
                            Text(
                                text = "Xế yêu của tôi · Buồng lái Yaris Cross",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        // Live Hero Preview Card with License Plate
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    Color(settings.cockpitTheme.accentHex).copy(alpha = 0.5f),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_yaris_cross_hero),
                                contentDescription = "Toyota Yaris Cross 2024",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .border(2.dp, Color(0xFF0F172A), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = plateInput.trim().uppercase().ifBlank { settings.licensePlate },
                                    color = Color(0xFF0F172A),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        // License Plate Editor
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = plateInput,
                                onValueChange = { plateInput = it.take(16) },
                                label = { Text("Biển số xe của bạn") },
                                placeholder = { Text("30K-888.88") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("license_plate_input")
                            )
                            Button(
                                onClick = { onLicensePlateSave(plateInput) },
                                modifier = Modifier.testTag("save_license_plate_button")
                            ) {
                                Text("Lưu")
                            }
                        }

                        // Cockpit Theme selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Chủ đề màu buồng lái trên màn xe",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CockpitTheme.entries.forEach { theme ->
                                    FilterChip(
                                        selected = settings.cockpitTheme == theme,
                                        onClick = { onCockpitThemeChange(theme) },
                                        label = { Text(theme.label) },
                                        modifier = Modifier.testTag("cockpit_theme_${theme.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // DuoScreen toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Splitscreen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Chế độ DuoScreen (Chia 2 khung TV + HUD)",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "66% YouTube/TV bên trái + 34% Đồng hồ, đổi kênh & HUD VietMap bên phải",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.duoScreenEnabled,
                                onCheckedChange = onDuoScreenChange,
                                modifier = Modifier.testTag("duo_screen_switch")
                            )
                        }

                        // VietMap Live HUD Overlay toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (isNotifListenerEnabled) HudGreen else HudAmber
                                )
                                Column {
                                    Text(
                                        text = "Hiện HUD tốc độ & camera VietMap Live",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = if (isNotifListenerEnabled) {
                                            "Đang bật quyền đọc thông báo VietMap Live"
                                        } else {
                                            "Cần bật quyền Truy cập thông báo ở nút bên dưới"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.showVietMapHudOverlay,
                                onCheckedChange = onShowVietMapHudChange,
                                modifier = Modifier.testTag("vietmap_hud_overlay_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenNotificationListenerSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_notif_listener_button")
                        ) {
                            Text(
                                if (isNotifListenerEnabled) {
                                    "Quyền đọc thông báo VietMap Live (Đã bật)"
                                } else {
                                    "Mở quyền Truy cập thông báo cho VietMap HUD"
                                }
                            )
                        }
                    }
                }
            }

            // 2. Mirror Quality & Fullscreen Video Behavior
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Hiển thị & Phản chiếu lên xe",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MirrorQuality.entries.forEach { quality ->
                                FilterChip(
                                    selected = settings.mirrorQuality == quality,
                                    onClick = { onQualityChange(quality) },
                                    label = { Text(quality.label) },
                                    modifier = Modifier.testTag("quality_${quality.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenRotation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Tự xoay ngang khi phóng to video",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Tự xoay S24 Ultra sang 16:9 để tràn màn hình Yaris Cross",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.autoLandscapeVideo,
                                onCheckedChange = onAutoLandscapeChange,
                                modifier = Modifier.testTag("auto_landscape_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BrightnessHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column {
                                    Text(
                                        text = "Giữ màn hình luôn sáng khi chiếu",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Tránh S24 Ultra tự tắt màn hình làm đen màn hình xe",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.keepScreenOn,
                                onCheckedChange = onKeepScreenOnChange,
                                modifier = Modifier.testTag("keep_screen_on_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Giao diện tối (Dark Cockpit)",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Switch(
                                checked = settings.darkTheme,
                                onCheckedChange = onDarkThemeChange,
                                modifier = Modifier.testTag("dark_theme_switch")
                            )
                        }
                    }
                }
            }

            // 3. Quick Samsung App Settings Shortcuts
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsApplications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tối ưu VietMap Live & GPS trên S24 Ultra",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Mở nhanh cài đặt hệ thống Samsung để đảm bảo bong bóng VietMap Live luôn nổi và định vị GPS không bị xung đột.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = onOpenVietMapOverlaySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_vietmap_overlay_button")
                        ) {
                            Text("Quyền 'Xuất hiện trên cùng' của VietMap Live")
                        }

                        OutlinedButton(
                            onClick = onOpenVietMapSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_vietmap_info_button")
                        ) {
                            Text("Cài đặt VietMap Live (Vị trí: Luôn cho phép + Pin: Không hạn chế)")
                        }

                        OutlinedButton(
                            onClick = onOpenAndroidAutoSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_aa_info_button")
                        ) {
                            Text("Cài đặt Android Auto (Tắt quyền Vị trí nếu GPS đầu xe bị loạn)")
                        }
                    }
                }
            }

            // 4. Version, GitHub Auto-Update & Copyright Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        if (updateState is UpdateCheckState.UpdateAvailable) HudGreen else MaterialTheme.colorScheme.outline,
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = if (updateState is UpdateCheckState.UpdateAvailable) HudGreen else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Phiên bản & Cập nhật GitHub",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Đang cài: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · ${stringResource(R.string.github_repo_display)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        when (updateState) {
                            is UpdateCheckState.Idle -> {
                                Text(
                                    text = "Bấm kiểm tra để tìm bản APK mới nhất từ GitHub Releases của bạn.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is UpdateCheckState.Checking -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Đang kiểm tra phiên bản mới trên GitHub...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            is UpdateCheckState.UpToDate -> {
                                Text(
                                    text = "Bạn đang sử dụng phiên bản mới nhất (v${updateState.currentVersion}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudGreen
                                )
                            }
                            is UpdateCheckState.NoReleaseYet -> {
                                Text(
                                    text = "Chưa có bản Release trên GitHub. Sau khi bạn đẩy code mới lên nhánh main, GitHub Actions sẽ tự động tạo file APK và phát hành Release.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is UpdateCheckState.Error -> {
                                Text(
                                    text = updateState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudAmber
                                )
                            }
                            is UpdateCheckState.UpdateAvailable -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Đã có phiên bản mới: ${updateState.release.tagName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HudGreen
                                    )
                                    if (updateState.release.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = updateState.release.releaseNotes.take(260),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { onOpenUpdateUrl(updateState.release.bestUpdateUrl) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_update_now_button")
                                    ) {
                                        Text("Cập nhật bản ${updateState.release.tagName} ngay")
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCheckForUpdates,
                                enabled = updateState !is UpdateCheckState.Checking,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_check_update_button")
                            ) {
                                Text("Kiểm tra cập nhật")
                            }
                            OutlinedButton(
                                onClick = { onOpenUpdateUrl(GitHubUpdateChecker.RELEASES_PAGE_URL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_releases_button")
                            ) {
                                Text("Trang GitHub")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Author Copyright Section
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Thông tin bản quyền",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.copyright_owner),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(
                                onClick = onDialAuthor,
                                modifier = Modifier.testTag("settings_author_tel_button")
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

            // 5. Safety Reminder
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = HudAmber
                        )
                        Text(
                            text = "Lưu ý an toàn: Luôn tuân thủ biển báo tốc độ thực tế trên đường và chỉ xem YouTube/TV khi xe đã đỗ an toàn.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}
