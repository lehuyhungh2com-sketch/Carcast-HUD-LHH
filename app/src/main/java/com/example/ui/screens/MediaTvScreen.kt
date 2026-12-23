package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CarCastStateHolder
import com.example.media.WebViewMediaBridge
import com.example.model.AppSettings
import com.example.model.CarDisplayMode
import com.example.model.DEFAULT_MEDIA_CHANNELS
import com.example.model.ProjectionState
import kotlinx.coroutines.flow.collectLatest

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MediaTvScreen(
    projectionState: ProjectionState,
    settings: AppSettings,
    isFullscreenMode: Boolean,
    onSetFullscreenMode: (Boolean) -> Unit,
    onSelectUrl: (String) -> Unit,
    onPushToCarTvMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCustomUrlDialog by remember { mutableStateOf(false) }
    var customUrlInput by remember(settings.selectedMediaUrl) {
        mutableStateOf(settings.selectedMediaUrl)
    }

    // Holds the native HTML5 fullscreen video View returned by WebChromeClient.onShowCustomView
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val exitCustomVideo = remember {
        {
            customVideoView = null
            try {
                customVideoCallback?.onCustomViewHidden()
            } catch (_: Throwable) {
            }
            customVideoCallback = null
            onSetFullscreenMode(false)
        }
    }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            this@apply.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
            }
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        CarCastStateHolder.updateMediaTitle(title)
                    }
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    if (customVideoView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customVideoView = view
                    customVideoCallback = callback
                    onSetFullscreenMode(true)
                }

                override fun onHideCustomView() {
                    exitCustomVideo()
                }
            }
        }
    }

    // Activate Android MediaSession while built-in YouTube/TV player is open so Yaris Cross steering-wheel
    // Next/Previous/Play-Pause buttons skip YouTube videos and TV channels directly.
    DisposableEffect(webView) {
        CarCastStateHolder.setPhoneWebPlayerActive(context, active = true, title = "CarCast YouTube & TV")
        onDispose {
            CarCastStateHolder.setPhoneWebPlayerActive(context, active = false)
            exitCustomVideo()
            webView.destroy()
        }
    }

    LaunchedEffect(webView, settings.selectedMediaUrl) {
        CarCastStateHolder.mediaCommands.collectLatest { command ->
            // Only handle here when car isn't independently rendering its own CarWebView
            if (CarCastStateHolder.projectionState.value.carDisplayMode != CarDisplayMode.MEDIA_TV) {
                WebViewMediaBridge.handleCommand(
                    webView = webView,
                    command = command,
                    currentUrl = settings.selectedMediaUrl,
                    onSwitchChannelUrl = onSelectUrl
                )
            }
        }
    }

    // Intercept Back press to exit fullscreen video or go back inside WebView before leaving tab
    BackHandler(enabled = customVideoView != null || isFullscreenMode || webView.canGoBack()) {
        when {
            customVideoView != null -> exitCustomVideo()
            isFullscreenMode -> onSetFullscreenMode(false)
            webView.canGoBack() -> webView.goBack()
        }
    }

    val activeFullscreenVideo = customVideoView

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isFullscreenMode) 0.dp else 12.dp,
                    vertical = if (isFullscreenMode) 0.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isFullscreenMode) 0.dp else 8.dp)
        ) {
            if (!isFullscreenMode) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(DEFAULT_MEDIA_CHANNELS) { channel ->
                        FilterChip(
                            selected = settings.selectedMediaUrl == channel.url,
                            onClick = { onSelectUrl(channel.url) },
                            label = { Text(channel.name) },
                            modifier = Modifier.testTag("channel_${channel.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (webView.canGoBack()) webView.goBack() },
                            modifier = Modifier.testTag("webview_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Quay lại trang trước"
                            )
                        }
                        IconButton(
                            onClick = { webView.reload() },
                            modifier = Modifier.testTag("webview_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Tải lại trang"
                            )
                        }
                        IconButton(
                            onClick = { showCustomUrlDialog = true },
                            modifier = Modifier.testTag("webview_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = "Nhập link TV hoặc YouTube tùy chỉnh"
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { onSetFullscreenMode(true) },
                            modifier = Modifier.testTag("enter_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Full ngang")
                        }

                        OutlinedButton(
                            onClick = onPushToCarTvMode,
                            modifier = Modifier.testTag("push_car_tv_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                if (projectionState.carDisplayMode == CarDisplayMode.MEDIA_TV) {
                                    "TV xe"
                                } else {
                                    "Lên xe"
                                }
                            )
                        }
                    }
                }
            }

            // Main WebView container (fills 100% edge-to-edge in fullscreen mode)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(
                        if (isFullscreenMode) {
                            Modifier.background(Color.Black)
                        } else {
                            Modifier
                                .clip(MaterialTheme.shapes.medium)
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                        }
                    )
            ) {
                AndroidView(
                    factory = { webView },
                    update = { view ->
                        if (view.url != settings.selectedMediaUrl && view.tag != settings.selectedMediaUrl) {
                            view.tag = settings.selectedMediaUrl
                            view.loadUrl(settings.selectedMediaUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Native HTML5 Fullscreen Custom View overlay (triggered by YouTube / VTVgo fullscreen button)
        if (activeFullscreenVideo != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { activeFullscreenVideo },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Subtle floating Exit Fullscreen control when in manual or HTML5 fullscreen
        if (isFullscreenMode || activeFullscreenVideo != null) {
            IconButton(
                onClick = {
                    if (activeFullscreenVideo != null) {
                        exitCustomVideo()
                    } else {
                        onSetFullscreenMode(false)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("exit_fullscreen_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FullscreenExit,
                    contentDescription = "Thoát toàn màn hình",
                    tint = Color.White
                )
            }
        }
    }

    if (showCustomUrlDialog) {
        AlertDialog(
            onDismissRequest = { showCustomUrlDialog = false },
            title = { Text("Mở đường dẫn TV / YouTube") },
            text = {
                OutlinedTextField(
                    value = customUrlInput,
                    onValueChange = { customUrlInput = it },
                    label = { Text("URL trang web hoặc kênh TV") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_url_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectUrl(customUrlInput)
                        showCustomUrlDialog = false
                    },
                    modifier = Modifier.testTag("confirm_custom_url_button")
                ) {
                    Text("Mở")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomUrlDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}
