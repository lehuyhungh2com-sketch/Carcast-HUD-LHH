package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.CarCastStateHolder
import com.example.model.VietMapHudData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Listens to active background notifications from VietMap Live (`vn.vietmap.live`)
 * so CarCast HUD can render real-time speed-limit & camera alerts inside the
 * Yaris Cross Cockpit Home and DuoScreen / TV-Web modes without polling GPS.
 */
class VietMapNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        scanActiveVietMapNotifications()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!isVietMapPackage(sbn.packageName)) return
        parseAndPublish(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!isVietMapPackage(sbn.packageName)) return
        val hasRemaining = runCatching {
            activeNotifications?.any { isVietMapPackage(it.packageName) && it.key != sbn.key } == true
        }.getOrDefault(false)
        if (!hasRemaining) {
            CarCastStateHolder.updateVietMapHud(VietMapHudData(isLive = false))
        } else {
            scanActiveVietMapNotifications()
        }
    }

    private fun scanActiveVietMapNotifications() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val match = active.firstOrNull { isVietMapPackage(it.packageName) }
        if (match != null) {
            parseAndPublish(match)
        } else {
            CarCastStateHolder.updateVietMapHud(VietMapHudData(isLive = false))
        }
    }

    private fun parseAndPublish(sbn: StatusBarNotification) {
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val combined = listOf(title, text, bigText, subText, infoText, textLines.joinToString(" · "))
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")

        if (combined.isBlank()) {
            CarCastStateHolder.updateVietMapHud(
                VietMapHudData(
                    roadOrNavText = "VietMap Live đang chạy nền",
                    isLive = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            return
        }

        val parsed = VietMapNotificationParser.parse(
            title = title,
            body = listOf(text, bigText, subText, infoText).firstOrNull { it.isNotBlank() }.orEmpty(),
            combined = combined
        )
        CarCastStateHolder.updateVietMapHud(parsed)
    }

    private fun isVietMapPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase(Locale.ROOT)
        return lower == "vn.vietmap.live" || lower.contains("vietmap")
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, VietMapNotificationListenerService::class.java)
            val flattened = target.flattenToString()
            val shortFlattened = target.flattenToShortString()
            return enabledListeners.split(':').any { entry ->
                entry.equals(flattened, ignoreCase = true) ||
                    entry.equals(shortFlattened, ignoreCase = true) ||
                    entry.contains(VietMapNotificationListenerService::class.java.simpleName)
            }
        }
    }
}

object VietMapNotificationParser {

    private val speedLimitRegex = Regex(
        pattern = "(?:giới hạn|tốc độ tối đa|limit|max|biển báo)\\D{0,10}(\\d{2,3})\\s*(?:km/h|kmh)?",
        option = RegexOption.IGNORE_CASE
    )
    private val anyKmhRegex = Regex(
        pattern = "\\b(\\d{2,3})\\s*km/h\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val distanceRegex = Regex(
        pattern = "\\b(\\d+(?:[.,]\\d+)?\\s*(?:km|m))\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val alertKeywords = listOf(
        "camera phạt nguội" to "Camera phạt nguội",
        "phạt nguội" to "Camera phạt nguội",
        "camera tốc độ" to "Camera tốc độ",
        "camera đèn đỏ" to "Camera vượt đèn đỏ",
        "camera" to "Cảnh báo Camera",
        "khu dân cư" to "Khu dân cư",
        "cấm vượt" to "Biển cấm vượt",
        "trạm thu phí" to "Trạm thu phí",
        "giảm tốc" to "Chú ý giảm tốc",
        "vượt quá tốc độ" to "Vượt quá tốc độ"
    )

    fun parse(title: String, body: String, combined: String): VietMapHudData {
        val lower = combined.lowercase(Locale("vi", "VN"))

        val explicitLimit = speedLimitRegex.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val kmhMatches = anyKmhRegex.findAll(combined)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .filter { it in 20..140 }
            .toList()

        val speedLimit = explicitLimit
            ?: kmhMatches.firstOrNull { it % 10 == 0 && it in 30..120 }
            ?: kmhMatches.firstOrNull()

        val currentSpeed = if (kmhMatches.size >= 2) {
            kmhMatches.firstOrNull { it != speedLimit }
        } else {
            null
        }

        val detectedAlert = alertKeywords.firstOrNull { (key, _) -> lower.contains(key) }?.second
        val distance = distanceRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()

        val roadText = when {
            body.isNotBlank() && body != title -> body
            title.isNotBlank() -> title
            else -> combined
        }.take(68)

        return VietMapHudData(
            speedLimitKmh = speedLimit,
            currentSpeedKmh = currentSpeed,
            alertText = detectedAlert,
            distanceText = distance,
            roadOrNavText = roadText,
            rawTitle = title,
            rawText = body,
            isLive = true,
            updatedAtMs = System.currentTimeMillis()
        )
    }
}
