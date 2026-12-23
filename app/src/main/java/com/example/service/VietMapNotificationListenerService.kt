package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.example.data.CarCastStateHolder
import com.example.model.VietMapHudData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Listens to active background notifications from VietMap Live (`vn.vietmap.live`),
 * including both standard Notification extras and custom RemoteViews layouts,
 * so CarCast HUD can render real-time speed-limit & camera bubbles on the Yaris Cross display.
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
        val notification = sbn.notification ?: return
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val ticker = notification.tickerText?.toString()?.trim().orEmpty()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        // Also safely extract text from custom RemoteViews (commonly used by VietMap Live HUD notifications)
        val remoteTexts = extractRemoteViewsTexts(notification)

        val allTokens = (listOf(title, text, bigText, subText, infoText, ticker) + textLines + remoteTexts)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val combined = allTokens.joinToString(" · ")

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
            title = title.ifBlank { allTokens.firstOrNull().orEmpty() },
            body = listOf(text, bigText, subText, infoText, remoteTexts.joinToString(" · "))
                .firstOrNull { it.isNotBlank() }
                .orEmpty(),
            combined = combined,
            tokens = allTokens
        )
        CarCastStateHolder.updateVietMapHud(parsed)
    }

    @Suppress("DEPRECATION")
    private fun extractRemoteViewsTexts(notification: Notification): List<String> {
        val views = listOfNotNull(
            notification.bigContentView,
            notification.contentView,
            notification.headsUpContentView
        )
        if (views.isEmpty()) return emptyList()
        val collected = mutableListOf<String>()
        val dummyParent = FrameLayout(applicationContext)
        for (rv in views) {
            extractFromSingleRemoteView(rv, dummyParent, collected)
        }
        return collected.distinct()
    }

    private fun extractFromSingleRemoteView(
        remoteViews: RemoteViews,
        parent: ViewGroup,
        out: MutableList<String>
    ) {
        runCatching {
            val inflated = remoteViews.apply(applicationContext, parent)
            collectTextViews(inflated, out)
        }
    }

    private fun collectTextViews(view: View?, out: MutableList<String>) {
        if (view == null) return
        if (view is TextView) {
            val t = view.text?.toString()?.trim().orEmpty()
            if (t.isNotBlank()) out.add(t)
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectTextViews(view.getChildAt(i), out)
            }
        }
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

    private val standardVnSpeedLimits = setOf(30, 40, 50, 60, 70, 80, 90, 100, 110, 120)

    private val speedLimitRegex = Regex(
        pattern = "(?:giới hạn|tốc độ tối đa|limit|max|biển báo)\\D{0,10}(\\d{2,3})\\s*(?:km/h|kmh)?",
        option = RegexOption.IGNORE_CASE
    )
    private val anyKmhRegex = Regex(
        pattern = "\\b(\\d{1,3})\\s*km/h\\b",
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
        "vượt đèn đỏ" to "Camera vượt đèn đỏ",
        "camera" to "Cảnh báo Camera",
        "khu dân cư" to "Khu dân cư",
        "ra khỏi khu dân cư" to "Hết khu dân cư",
        "cấm vượt" to "Biển cấm vượt",
        "trạm thu phí" to "Trạm thu phí",
        "giảm tốc" to "Chú ý giảm tốc",
        "vượt quá tốc độ" to "Vượt quá tốc độ",
        "tốc độ giới hạn" to "Giới hạn tốc độ"
    )

    fun parse(
        title: String,
        body: String,
        combined: String,
        tokens: List<String> = emptyList()
    ): VietMapHudData {
        val lower = combined.lowercase(Locale("vi", "VN"))

        val explicitLimit = speedLimitRegex.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val kmhMatches = anyKmhRegex.findAll(combined)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .filter { it in 0..160 }
            .toList()

        // Standalone numeric tokens like "60" or "80" from VietMap Live RemoteViews / floating bubble
        val standaloneNumbers = tokens
            .mapNotNull { token -> token.trim().toIntOrNull() }
            .filter { it in 0..160 }

        val standaloneLimit = standaloneNumbers.firstOrNull { it in standardVnSpeedLimits }

        val speedLimit = explicitLimit
            ?: kmhMatches.firstOrNull { it in standardVnSpeedLimits }
            ?: standaloneLimit

        val currentSpeed = kmhMatches.firstOrNull { it != speedLimit }
            ?: standaloneNumbers.firstOrNull { it != speedLimit && it in 0..150 }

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
