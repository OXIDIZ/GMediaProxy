package com.geely.online.service

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MediaSessionNotificationListenerService : NotificationListenerService() {
    private val pipeline = MediaSessionPipeline.get()
    private var settingsJob: Job? = null
    private var settings = DashboardWarningSettings()
    private var receiverRegistered = false
    private var twoGisNotification: String? = null
    private var yandexImage: Bitmap? = null
    private var yandexRoad = ""
    private val warningReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                OhuNavigationManeuver.ACTION -> receiveOhu(intent)
                YANDEX_MANEUVER -> if (settings.maneuversEnabled) {
                    yandexImage = IntentCompat.getParcelableExtra(intent, "maneuver_bitmap", Bitmap::class.java)
                }
                YANDEX_NEXT_STREET -> if (settings.maneuversEnabled) {
                    yandexRoad = intent.getStringExtra("next_street").orEmpty().trim()
                }
                YANDEX_NEXT_DISTANCE -> receiveYandexDistance(intent)
                CAMERA_CHANGED -> receiveCamera(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppLogger.log { "NLS: onCreate" }
        pipeline.start(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        AppLogger.log { "NLS: onListenerConnected" }
        pipeline.start(this)
        pipeline.refresh()
        if (settingsJob == null) {
            settingsJob = CoroutineScope(Dispatchers.Main.immediate).launch {
                settingsDataStore.data
                    .map { DashboardWarningSettings.from(it) }
                    .distinctUntilChanged()
                    .collect(::applyWarningSettings)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AppLogger.log { "NLS: onListenerDisconnected" }
        stopWarnings()
        pipeline.releaseSessionsListener()
    }

    override fun onDestroy() {
        stopWarnings()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!settings.maneuversEnabled || sbn.packageName != TWO_GIS_PACKAGE) return
        val notification = sbn.notification
        val text = notification.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val distance = NavigationDistance.meters(text) ?: return
        twoGisNotification = sbn.key
        val artwork = runCatching { notification.getLargeIcon()?.loadDrawable(this)?.toWarningBitmap() }
            .getOrNull()
        pipeline.onDashboardWarning(WarningSource.TWO_GIS, DashboardWarning(
            WarningSource.TWO_GIS, distance, NavigationDistance.road(text), image = artwork
        ))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == TWO_GIS_PACKAGE && sbn.key == twoGisNotification) {
            twoGisNotification = null
            pipeline.onDashboardWarning(WarningSource.TWO_GIS, null)
        }
    }

    private fun receiveOhu(intent: Intent) {
        if (!settings.maneuversEnabled) return
        val maneuver = OhuNavigationManeuver.from(
            type = intent.getIntExtra("next_event_type", 0),
            side = intent.getIntExtra("turn_side", 3),
            turnNumber = intent.getIntExtra("turn_number", -1),
            distanceMeters = intent.getIntExtra("distance_meters", -1)
        )
        pipeline.onDashboardWarning(WarningSource.OHU, maneuver?.let {
            DashboardWarning(WarningSource.OHU, it.distanceMeters,
                intent.getStringExtra("road").orEmpty(), maneuver = it)
        })
    }

    private fun receiveYandexDistance(intent: Intent) {
        if (!settings.maneuversEnabled) return
        val distance = NavigationDistance.meters(intent.getStringExtra("next_text").orEmpty())
        val image = yandexImage
        val warning = if (distance != null) {
            DashboardWarning(WarningSource.YANDEX, distance, yandexRoad, image = image)
        } else null
        if (distance == null) {
            yandexImage = null
            yandexRoad = ""
        }
        pipeline.onDashboardWarning(WarningSource.YANDEX, warning)
    }

    private fun receiveCamera(intent: Intent) {
        if (!settings.camerasEnabled) return
        val warning = if (intent.getBooleanExtra("hasCamera", false)) {
            DashboardWarning(
                source = WarningSource.CAMERA,
                distanceMeters = intent.getIntExtra("distance", -1).takeIf { it >= 0 },
                camera = CameraWarning(
                    type = intent.getIntExtra("camType", 0),
                    direction = intent.getIntExtra("camFlag", 0),
                    speedLimit = intent.getIntExtra("limit1", 0).coerceIn(0, 999)
                )
            )
        } else null
        pipeline.onDashboardWarning(WarningSource.CAMERA, warning)
    }

    private fun stopWarnings() {
        settingsJob?.cancel()
        settingsJob = null
        applyWarningSettings(DashboardWarningSettings())
    }

    private fun applyWarningSettings(newSettings: DashboardWarningSettings) {
        settings = newSettings
        if (!settings.maneuversEnabled) {
            yandexImage = null
            yandexRoad = ""
            twoGisNotification = null
        }
        val shouldListen = settings.maneuversEnabled || settings.camerasEnabled
        if (shouldListen && !receiverRegistered) {
            val filter = IntentFilter(OhuNavigationManeuver.ACTION).apply {
                addAction(YANDEX_MANEUVER)
                addAction(YANDEX_NEXT_STREET)
                addAction(YANDEX_NEXT_DISTANCE)
                addAction(CAMERA_CHANGED)
            }
            ContextCompat.registerReceiver(this, warningReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        } else if (!shouldListen && receiverRegistered) {
            unregisterReceiver(warningReceiver)
            receiverRegistered = false
        }
        pipeline.applyDashboardWarningSettings(newSettings)
    }

    private fun Drawable.toWarningBitmap(): Bitmap {
        val width = intrinsicWidth.coerceAtLeast(1)
        val height = intrinsicHeight.coerceAtLeast(1)
        val scale = 160f / maxOf(width, height)
        return toBitmap((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }

    private companion object {
        const val TWO_GIS_PACKAGE = "ru.dublgis.dgismobile"
        const val YANDEX_MANEUVER = "com.yandex.MANEUVER"
        const val YANDEX_NEXT_STREET = "com.yandex.NEXTSTREET"
        const val YANDEX_NEXT_DISTANCE = "com.yandex.NIXT"
        const val CAMERA_CHANGED = "air.strelkasd.CAMERA_INFO_CHANGED"
    }
}
