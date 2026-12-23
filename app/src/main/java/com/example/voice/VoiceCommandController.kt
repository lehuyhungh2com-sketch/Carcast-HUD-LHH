package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.CarCastPreferencesRepository
import com.example.data.CarCastStateHolder
import com.example.model.CarDisplayMode
import com.example.model.DEFAULT_MEDIA_CHANNELS
import com.example.model.MediaCommand
import com.example.model.VoiceAssistantState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

/**
 * Hands-free Vietnamese voice command engine powered by Android's built-in SpeechRecognizer (`vi-VN`).
 * Works from both the Yaris Cross car screen (Dock / ActionStrip) and the Samsung S24 Ultra phone UI.
 */
object VoiceCommandController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var speechRecognizer: SpeechRecognizer? = null
    private var appContext: Context? = null

    fun hasAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun toggleListening(context: Context): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        if (CarCastStateHolder.voiceState.value.isListening) {
            stopListening()
            return true
        }
        return startListening(ctx)
    }

    fun startListening(context: Context): Boolean {
        val ctx = context.applicationContext
        appContext = ctx

        if (!hasAudioPermission(ctx)) {
            CarCastStateHolder.updateVoiceState(
                VoiceAssistantState(
                    isListening = false,
                    errorMessage = "Chưa có quyền Micro. Mở CarCast HUD trên S24 Ultra để cấp quyền Micro.",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            return false
        }

        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            CarCastStateHolder.updateVoiceState(
                VoiceAssistantState(
                    isListening = false,
                    errorMessage = "Thiết bị chưa bật dịch vụ nhận diện giọng nói Google/Samsung.",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            return false
        }

        mainHandler.post {
            destroyRecognizerLocked()
            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        CarCastStateHolder.updateVoiceState(
                            VoiceAssistantState(
                                isListening = true,
                                partialTranscript = "Đang nghe lệnh tiếng Việt...",
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    }

                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Lỗi thu âm Micro."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Thiếu quyền Micro trên S24 Ultra."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Kiểm tra kết nối mạng 4G/5G để nhận giọng nói."
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Không nghe rõ lệnh. Hãy chạm Micro và thử lại."
                            else -> "Không nhận diện được giọng nói (mã $error)."
                        }
                        CarCastStateHolder.updateVoiceState(
                            VoiceAssistantState(
                                isListening = false,
                                errorMessage = msg,
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                        destroyRecognizerLocked()
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        destroyRecognizerLocked()
                        if (spoken.isBlank()) {
                            CarCastStateHolder.updateVoiceState(
                                VoiceAssistantState(
                                    isListening = false,
                                    errorMessage = "Chưa nghe thấy nội dung lệnh.",
                                    updatedAtMs = System.currentTimeMillis()
                                )
                            )
                            return
                        }
                        val summary = executeVietnameseCommand(ctx, spoken)
                        CarCastStateHolder.updateVoiceState(
                            VoiceAssistantState(
                                isListening = false,
                                partialTranscript = spoken,
                                lastCommandSummary = summary,
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            CarCastStateHolder.updateVoiceState(
                                CarCastStateHolder.voiceState.value.copy(
                                    isListening = true,
                                    partialTranscript = partial,
                                    updatedAtMs = System.currentTimeMillis()
                                )
                            )
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                recognizer.startListening(intent)
            } catch (t: Throwable) {
                CarCastStateHolder.updateVoiceState(
                    VoiceAssistantState(
                        isListening = false,
                        errorMessage = "Không khởi động được Micro: ${t.localizedMessage}",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        return true
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Throwable) {
            }
            destroyRecognizerLocked()
            CarCastStateHolder.updateVoiceState(
                CarCastStateHolder.voiceState.value.copy(
                    isListening = false,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun destroyRecognizerLocked() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
        }
        speechRecognizer = null
    }

    private fun executeVietnameseCommand(context: Context, rawText: String): String {
        val text = rawText.trim()
        val lower = text.lowercase(Locale("vi", "VN"))
        val prefsRepo = CarCastPreferencesRepository(context)

        // 1. Navigation commands -> Google Maps turn-by-turn
        val navPrefixes = listOf(
            "chỉ đường đi ", "chỉ đường đến ", "chỉ đường tới ", "chỉ đường ",
            "dẫn đường đi ", "dẫn đường đến ", "dẫn đường tới ", "dẫn đường ",
            "mở google maps đi ", "mở google maps đến ", "mở bản đồ đi ", "đi đến ", "đi tới "
        )
        val matchedNavPrefix = navPrefixes.firstOrNull { lower.contains(it) }
        if (matchedNavPrefix != null) {
            val idx = lower.indexOf(matchedNavPrefix) + matchedNavPrefix.length
            val destination = text.substring(idx).trim()
            if (destination.isNotBlank()) {
                launchGoogleMapsNavigation(context, destination)
                if (CarCastStateHolder.projectionState.value.isMirroringActive) {
                    CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MIRROR_PHONE)
                }
                return "Dẫn đường Google Maps: $destination"
            }
        }

        // 2. Open VietMap Live directly
        if (lower.contains("vietmap") || lower.contains("việt map") || lower.contains("việt máp")) {
            val launched = launchPackage(context, "vn.vietmap.live")
            if (launched && CarCastStateHolder.projectionState.value.isMirroringActive) {
                CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MIRROR_PHONE)
            }
            return if (launched) "Đã mở VietMap Live" else "Chưa cài đặt VietMap Live trên S24 Ultra"
        }

        // 3. Open Google Maps directly
        if (lower.contains("google map") || lower.contains("bản đồ")) {
            val launched = launchPackage(context, "com.google.android.apps.maps")
            if (launched && CarCastStateHolder.projectionState.value.isMirroringActive) {
                CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MIRROR_PHONE)
            }
            return if (launched) "Đã mở Google Maps" else "Chưa cài đặt Google Maps"
        }

        // 4. Built-in TV channels
        val channelMatch = when {
            lower.contains("vtv") -> DEFAULT_MEDIA_CHANNELS.firstOrNull { it.id == "vtvgo" }
            lower.contains("tv360") || lower.contains("tv 360") -> DEFAULT_MEDIA_CHANNELS.firstOrNull { it.id == "tv360" }
            lower.contains("fpt") -> DEFAULT_MEDIA_CHANNELS.firstOrNull { it.id == "fptplay" }
            lower.contains("htv") -> DEFAULT_MEDIA_CHANNELS.firstOrNull { it.id == "htv" }
            lower.contains("youtube music") -> DEFAULT_MEDIA_CHANNELS.firstOrNull { it.id == "ytmusic" }
            else -> null
        }
        if (channelMatch != null) {
            scope.launch { prefsRepo.updateSelectedMediaUrl(channelMatch.url) }
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
            return "Đang mở ${channelMatch.name} trên màn hình xe"
        }

        // 5. YouTube search or open YouTube
        val ytKeywords = listOf("youtube", "du túp", "phát nhạc", "mở nhạc", "xem video", "tìm video", "mở bài")
        if (ytKeywords.any { lower.contains(it) }) {
            var query = text
            val stripPhrases = listOf(
                "mở youtube tìm", "mở youtube", "tìm trên youtube", "tìm youtube",
                "xem youtube", "youtube", "phát nhạc", "mở nhạc", "xem video", "tìm video", "mở bài"
            )
            for (phrase in stripPhrases) {
                val pos = query.lowercase(Locale("vi", "VN")).indexOf(phrase)
                if (pos >= 0) {
                    query = query.removeRange(pos, pos + phrase.length).trim()
                }
            }
            val targetUrl = if (query.isNotBlank()) {
                val encoded = URLEncoder.encode(query, "UTF-8")
                "https://m.youtube.com/results?search_query=$encoded"
            } else {
                "https://m.youtube.com"
            }
            scope.launch { prefsRepo.updateSelectedMediaUrl(targetUrl) }
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
            return if (query.isNotBlank()) "Tìm YouTube: $query" else "Đã mở YouTube trên màn xe"
        }

        // 6. Phone screen OLED blackout
        if (lower.contains("tắt màn") || lower.contains("tối màn")) {
            CarCastStateHolder.setPhoneBlackout(true)
            return "Đã bật chế độ Tối / Tắt màn hình S24 Ultra"
        }
        if (lower.contains("sáng màn") || lower.contains("bật màn")) {
            CarCastStateHolder.setPhoneBlackout(false)
            return "Đã bật sáng lại màn hình S24 Ultra"
        }

        // 7. DuoScreen toggle
        if (lower.contains("chia đôi") || lower.contains("duo") || lower.contains("chia màn")) {
            scope.launch { prefsRepo.updateDuoScreenEnabled(true) }
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
            return "Đã bật chế độ chia 2 khung DuoScreen"
        }
        if (lower.contains("toàn màn")) {
            scope.launch { prefsRepo.updateDuoScreenEnabled(false) }
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
            return "Đã mở rộng toàn màn hình TV/YouTube"
        }

        // 8. Cockpit Home / Mirror Mode
        if (lower.contains("trang chủ") || lower.contains("buồng lái") || lower.contains("xế yêu")) {
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.COCKPIT_HOME)
            return "Về Trang chủ Buồng lái Yaris Cross"
        }
        if (lower.contains("phản chiếu") || lower.contains("chiếu điện thoại")) {
            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MIRROR_PHONE)
            return "Đã chuyển sang chế độ Chiếu S24 Ultra"
        }

        // 9. Media transport controls
        if (lower.contains("qua bài") || lower.contains("bài tiếp") || lower.contains("kế tiếp")) {
            CarCastStateHolder.dispatchMediaCommand(context, MediaCommand.NEXT)
            return "Chuyển bài tiếp theo"
        }
        if (lower.contains("bài trước") || lower.contains("quay lại bài")) {
            CarCastStateHolder.dispatchMediaCommand(context, MediaCommand.PREVIOUS)
            return "Quay lại bài trước"
        }
        if (lower.contains("tạm dừng") || lower.contains("dừng nhạc") || lower.contains("tiếp tục phát")) {
            CarCastStateHolder.dispatchMediaCommand(context, MediaCommand.PLAY_PAUSE)
            return "Đã phát / tạm dừng"
        }

        // Fallback: search on YouTube
        val encoded = URLEncoder.encode(text, "UTF-8")
        scope.launch {
            prefsRepo.updateSelectedMediaUrl("https://m.youtube.com/results?search_query=$encoded")
        }
        CarCastStateHolder.setCarDisplayMode(CarDisplayMode.MEDIA_TV)
        return "Tìm trên YouTube: $text"
    }

    private fun launchGoogleMapsNavigation(context: Context, destination: String) {
        val encoded = Uri.encode(destination)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(navIntent) }.isSuccess
        if (!opened) {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(geoIntent) }
        }
    }

    private fun launchPackage(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
