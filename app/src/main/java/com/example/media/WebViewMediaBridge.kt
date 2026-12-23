package com.example.media

import android.webkit.WebView
import com.example.model.DEFAULT_MEDIA_CHANNELS
import com.example.model.MediaCommand

/**
 * Translates steering-wheel / car-screen media commands (Next, Previous, Play/Pause) into
 * reliable JavaScript playback actions for YouTube or channel switching for Vietnamese TV sites.
 */
object WebViewMediaBridge {

    fun handleCommand(
        webView: WebView,
        command: MediaCommand,
        currentUrl: String,
        onSwitchChannelUrl: (String) -> Unit
    ) {
        val url = (webView.url ?: currentUrl).lowercase()
        val isYouTube = url.contains("youtube.com") || url.contains("youtu.be")

        when (command) {
            MediaCommand.PLAY_PAUSE -> {
                webView.evaluateJavascript(JS_TOGGLE_PLAY_PAUSE, null)
            }

            MediaCommand.NEXT -> {
                if (isYouTube) {
                    webView.evaluateJavascript(JS_YOUTUBE_NEXT, null)
                } else {
                    val idx = DEFAULT_MEDIA_CHANNELS.indexOfFirst {
                        url.contains(it.url.removePrefix("https://").lowercase())
                    }
                    val nextChannel = if (idx >= 0) {
                        DEFAULT_MEDIA_CHANNELS[(idx + 1) % DEFAULT_MEDIA_CHANNELS.size]
                    } else {
                        DEFAULT_MEDIA_CHANNELS.first()
                    }
                    onSwitchChannelUrl(nextChannel.url)
                }
            }

            MediaCommand.PREVIOUS -> {
                if (isYouTube) {
                    webView.evaluateJavascript(JS_YOUTUBE_PREVIOUS) { result ->
                        if (result?.contains("HISTORY_BACK") == true && webView.canGoBack()) {
                            webView.goBack()
                        }
                    }
                } else {
                    val idx = DEFAULT_MEDIA_CHANNELS.indexOfFirst {
                        url.contains(it.url.removePrefix("https://").lowercase())
                    }
                    val prevChannel = if (idx >= 0) {
                        DEFAULT_MEDIA_CHANNELS[(idx - 1 + DEFAULT_MEDIA_CHANNELS.size) % DEFAULT_MEDIA_CHANNELS.size]
                    } else {
                        DEFAULT_MEDIA_CHANNELS.first()
                    }
                    onSwitchChannelUrl(prevChannel.url)
                }
            }

            MediaCommand.WEB_BACK -> {
                if (webView.canGoBack()) {
                    webView.goBack()
                }
            }
        }
    }

    private const val JS_TOGGLE_PLAY_PAUSE = """
        (function() {
            var v = document.querySelector('video');
            if (v) {
                if (v.paused) { v.play(); } else { v.pause(); }
                return 'TOGGLED';
            }
            var btn = document.querySelector('.ytp-play-button, button[aria-label*="Play"], button[aria-label*="Pause"], button[aria-label*="Phát"], button[aria-label*="Tạm dừng"]');
            if (btn) { btn.click(); return 'CLICKED'; }
            return 'NONE';
        })();
    """

    private const val JS_YOUTUBE_NEXT = """
        (function() {
            var nextBtn = document.querySelector('.ytp-next-button, button[aria-label*="Next"], button[aria-label*="Tiếp theo"], button[aria-label*="Bài tiếp"]');
            if (nextBtn && !nextBtn.disabled && nextBtn.offsetParent !== null) {
                nextBtn.click();
                return 'NEXT_BTN';
            }
            var autoplay = document.querySelector('ytm-compact-autoplay-renderer a[href*="/watch"], ytm-video-with-context-renderer a[href*="/watch"], a.compact-media-item-image[href*="/watch"]');
            if (autoplay) {
                autoplay.click();
                return 'NEXT_ITEM';
            }
            var v = document.querySelector('video');
            if (v && v.duration && isFinite(v.duration)) {
                v.currentTime = Math.max(0, v.duration - 0.5);
                return 'SEEK_END';
            }
            return 'NONE';
        })();
    """

    private const val JS_YOUTUBE_PREVIOUS = """
        (function() {
            var v = document.querySelector('video');
            if (v && v.currentTime > 4) {
                v.currentTime = 0;
                v.play();
                return 'RESTART';
            }
            var prevBtn = document.querySelector('.ytp-prev-button, button[aria-label*="Previous"], button[aria-label*="Trước"]');
            if (prevBtn && !prevBtn.disabled && prevBtn.offsetParent !== null) {
                prevBtn.click();
                return 'PREV_BTN';
            }
            return 'HISTORY_BACK';
        })();
    """
}
