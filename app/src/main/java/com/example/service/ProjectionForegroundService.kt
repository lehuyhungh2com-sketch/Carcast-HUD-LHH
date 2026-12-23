package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CarCastStateHolder
import kotlin.math.roundToInt

/**
 * Lightweight ForegroundService dedicated solely to MediaProjection.
 * Does NOT request GPS/Location so VietMap Live and Google Maps never suffer GPS contention.
 */
class ProjectionForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_MIRROR -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    CarCastStateHolder.setError("Chưa được cấp quyền phản chiếu màn hình.")
                    stopSelf()
                    return START_NOT_STICKY
                }

                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    0
                }

                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    buildNotification(),
                    fgsType
                )

                startMediaProjection(resultCode, resultData)
            }

            ACTION_STOP_MIRROR -> {
                stopMirrorAndFinish()
            }
        }
        return START_NOT_STICKY
    }

    private fun startMediaProjection(resultCode: Int, resultData: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = manager.getMediaProjection(resultCode, resultData)
        if (projection == null) {
            CarCastStateHolder.setError("Hệ thống từ chối tạo phiên MediaProjection.")
            stopSelf()
            return
        }

        val (width, height, dpi) = computeMirrorDimensions()
        CarCastStateHolder.attachMediaProjection(projection, width, height, dpi)
    }

    private fun computeMirrorDimensions(): Triple<Int, Int, Int> {
        val qualityMaxH = CarCastStateHolder.appSettings.value.mirrorQuality.maxHeight
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val dpi = metrics.densityDpi.coerceIn(160, 420)

        val carW = CarCastStateHolder.projectionState.value.carSurfaceWidth.takeIf { it > 100 } ?: 1280
        val carH = CarCastStateHolder.projectionState.value.carSurfaceHeight.takeIf { it > 100 } ?: 720
        val targetH = carH.coerceAtMost(qualityMaxH).coerceAtLeast(360)
        val aspect = carW.toFloat() / carH.toFloat()
        val targetW = (targetH * aspect).roundToInt().coerceAtLeast(640)
        val evenW = if (targetW % 2 == 0) targetW else targetW + 1
        val evenH = if (targetH % 2 == 0) targetH else targetH + 1
        return Triple(evenW, evenH, dpi)
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, ProjectionForegroundService::class.java).apply {
                action = ACTION_STOP_MIRROR
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_hud_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text_mirroring))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Dừng chiếu", stopIntent)
            .build()
    }

    private fun stopMirrorAndFinish() {
        CarCastStateHolder.stopMediaProjection()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        CarCastStateHolder.stopMediaProjection()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "carcast_projection_channel"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_START_MIRROR = "com.example.action.START_MIRROR"
        const val ACTION_STOP_MIRROR = "com.example.action.STOP_MIRROR"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        fun startMirror(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ProjectionForegroundService::class.java).apply {
                action = ACTION_START_MIRROR
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopMirror(context: Context) {
            val intent = Intent(context, ProjectionForegroundService::class.java).apply {
                action = ACTION_STOP_MIRROR
            }
            context.startService(intent)
        }
    }
}
