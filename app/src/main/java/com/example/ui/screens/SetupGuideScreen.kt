package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HudAmber
import com.example.ui.theme.HudGreen

@Composable
fun SetupGuideScreen(
    hasNotificationPermission: Boolean,
    hasAudioPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    isNotifListenerEnabled: Boolean,
    isCarConnected: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenVietMapSettings: () -> Unit,
    onOpenAndroidAutoSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
            // 1. System Checklist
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Kiểm tra nhanh (Samsung S24 Ultra)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        ChecklistRow(
                            label = "Quyền Thông báo (Giữ dịch vụ phản chiếu chạy ổn định)",
                            ready = hasNotificationPermission
                        )
                        ChecklistRow(
                            label = "Quyền Micro (Ra lệnh giọng nói tiếng Việt trên màn xe)",
                            ready = hasAudioPermission
                        )
                        ChecklistRow(
                            label = "Truy cập thông báo (Đọc HUD tốc độ & camera VietMap Live)",
                            ready = isNotifListenerEnabled
                        )
                        ChecklistRow(
                            label = "Dịch vụ Trợ năng (Chạm điều khiển hai chiều từ màn hình Yaris Cross)",
                            ready = isAccessibilityEnabled
                        )
                        ChecklistRow(
                            label = "Kết nối Android Auto tới Toyota Yaris Cross",
                            ready = isCarConnected
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grant_permissions_button")
                            ) {
                                Text("Quyền Thông báo")
                            }
                            Button(
                                onClick = onRequestAudioPermission,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grant_audio_permission_button")
                            ) {
                                Text("Quyền Micro")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenNotificationListenerSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("guide_open_notif_listener")
                            ) {
                                Text("Đọc HUD VietMap")
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.testTag("open_app_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Mở hạn chế S24")
                            }
                        }
                    }
                }
            }

            // 2. Fix GPS Conflict on Toyota Yaris Cross + S24 Ultra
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
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Khắc phục lỗi loạn GPS khi chạy Google Maps + VietMap Live",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        StepText(
                            step = "1",
                            title = "Dùng Bộ 1 chạm 'Maps + VietMap' thay vì chia đôi One UI",
                            detail = "Bấm combo 'Maps + VietMap' để mở VietMap Live nền (hiện bong bóng nổi) và Google Maps toàn màn hình — ổn định GPS tuyệt đối trên S24 Ultra."
                        )
                        StepText(
                            step = "2",
                            title = "Cho phép VietMap Live định vị nền & không tối ưu pin",
                            detail = "Vào Thông tin ứng dụng VietMap Live → Quyền → Vị trí chọn 'Luôn cho phép' và mục Pin chọn 'Không hạn chế'."
                        )
                        StepText(
                            step = "3",
                            title = "Tránh xung đột GPS đầu xe Yaris Cross (nếu vẫn nhảy vị trí)",
                            detail = "Vào Cài đặt S24 Ultra → Ứng dụng → Android Auto → Quyền → Vị trí → chọn 'Không cho phép' để dùng thẳng chip GPS của S24 Ultra."
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenVietMapSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("guide_open_vietmap_settings")
                            ) {
                                Text("Mở Cài đặt VietMap")
                            }
                            OutlinedButton(
                                onClick = onOpenAndroidAutoSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("guide_open_aa_settings")
                            ) {
                                Text("Mở Cài đặt AA")
                            }
                        }
                    }
                }
            }

            // 3. How to use Voice, DuoScreen & VietMap HUD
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
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Mẹo dùng Giọng nói, DuoScreen & Tắt màn hình OLED",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        StepText(
                            step = "1",
                            title = "Ra lệnh giọng nói tiếng Việt trên màn hình xe",
                            detail = "Chạm biểu tượng Micro trên thanh Dock hoặc góc trên màn xe và nói: \"Chỉ đường đi sân bay Nội Bài\", \"Mở YouTube nhạc acoustic\", \"Mở VTVgo\", \"Bật chia đôi\", \"Tắt màn hình điện thoại\"."
                        )
                        StepText(
                            step = "2",
                            title = "Tắt màn hình OLED S24 Ultra chống nóng & lưu ảnh",
                            detail = "Khi đang ở chế độ Trang chủ Buồng lái hoặc TV/YouTube xe, bấm 'Tắt màn ĐT' để phủ nền đen thuần OLED trên S24 Ultra (chạm đúp để bật sáng lại). Khi đang phản chiếu S24, máy sẽ hạ độ sáng xuống mức tối thiểu mà không làm đen màn xe."
                        )
                        StepText(
                            step = "3",
                            title = "Đọc tốc độ & camera VietMap Live trên DuoScreen",
                            detail = "Bật quyền Truy cập thông báo cho 'CarCast HUD – Đọc HUD VietMap Live' và cho VietMap Live chạy nền — biển giới hạn tốc độ & cảnh báo camera sẽ tự hiện ở góc DuoScreen và Trang chủ."
                        )
                    }
                }
            }

            // 4. Samsung S24 Ultra Auto Blocker & Android Auto setup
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
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Lưu ý Samsung S24 Ultra & Yaris Cross 2024",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        StepText(
                            step = "1",
                            title = "Tắt Trình chặn tự động (Auto Blocker)",
                            detail = "Vào Cài đặt S24 Ultra → Bảo mật và riêng tư → Trình chặn tự động → Tắt để kết nối cáp USB dữ liệu ổn định."
                        )
                        StepText(
                            step = "2",
                            title = "Bật Nguồn không xác định trên Android Auto",
                            detail = "Android Auto → chạm 10 lần vào Phiên bản → Cài đặt nhà phát triển → bật Nguồn không xác định."
                        )
                        StepText(
                            step = "3",
                            title = "Mở khóa 'Cài đặt bị hạn chế' cho Trợ năng & Truy cập thông báo",
                            detail = "Vì cài file APK cá nhân trên Android 14–16, hãy bấm 'Mở hạn chế S24' → dấu 3 chấm góc trên phải → 'Cho phép cài đặt bị hạn chế', sau đó mới bật Trợ năng và Truy cập thông báo."
                        )
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guide_open_accessibility_settings")
                        ) {
                            Text("Mở Cài đặt Trợ năng (Hỗ trợ)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    label: String,
    ready: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (ready) HudGreen else HudAmber,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun StepText(
    step: String,
    title: String,
    detail: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "Bước $step: $title",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
