package com.geely.online.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MediaSessionNotificationListenerService : NotificationListenerService() {
    private val pipeline = MediaSessionPipeline.get()
    private var navigationSettingsJob: Job? = null
    private var navigationReceiverRegistered = false
    private val navigationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != OhuNavigationManeuver.ACTION) return
            pipeline.onOhuNavigationUpdate(
                OhuNavigationManeuver.from(
                    type = intent.getIntExtra("next_event_type", 0),
                    side = intent.getIntExtra("turn_side", 3),
                    turnNumber = intent.getIntExtra("turn_number", -1),
                    distanceMeters = intent.getIntExtra("distance_meters", -1)
                )
            )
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
        if (navigationSettingsJob == null) {
            navigationSettingsJob = CoroutineScope(Dispatchers.Main.immediate).launch {
                settingsDataStore.data
                    .map { it[AppSettingKeys.OHU_NAVIGATION_ARTWORK] ?: false }
                    .distinctUntilChanged()
                    .collect(::setNavigationEnabled)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AppLogger.log { "NLS: onListenerDisconnected" }
        stopNavigation()
        pipeline.releaseSessionsListener()
    }

    override fun onDestroy() {
        stopNavigation()
        super.onDestroy()
    }

    private fun stopNavigation() {
        navigationSettingsJob?.cancel()
        navigationSettingsJob = null
        setNavigationEnabled(false)
    }

    private fun setNavigationEnabled(enabled: Boolean) {
        if (enabled && !navigationReceiverRegistered) {
            ContextCompat.registerReceiver(
                this, navigationReceiver, IntentFilter(OhuNavigationManeuver.ACTION),
                ContextCompat.RECEIVER_EXPORTED
            )
            navigationReceiverRegistered = true
        } else if (!enabled && navigationReceiverRegistered) {
            unregisterReceiver(navigationReceiver)
            navigationReceiverRegistered = false
        }
        pipeline.setOhuNavigationEnabled(enabled)
    }
}
