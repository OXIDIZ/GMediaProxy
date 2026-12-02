package com.geely.online.service

import androidx.datastore.preferences.core.Preferences

internal data class DashboardWarningSettings(
    val maneuversEnabled: Boolean = false,
    val distanceMeters: Int = 500,
    val maneuverSeconds: Int = 10,
    val navigationSound: Boolean = false,
    val camerasEnabled: Boolean = false,
    val cameraSeconds: Int = 5,
) {
    companion object {
        val distanceOptions = listOf(50, 100, 150, 200, 300, 400, 500, 750, 1000, 1500, 2000)
        val timeOptions = (1..30).toList()

        fun from(prefs: Preferences) = DashboardWarningSettings(
            maneuversEnabled = prefs[AppSettingKeys.OHU_NAVIGATION_ARTWORK] ?: false,
            distanceMeters = prefs[AppSettingKeys.NAVIGATION_WARNING_DISTANCE]
                ?.takeIf { it in distanceOptions } ?: 500,
            maneuverSeconds = prefs[AppSettingKeys.NAVIGATION_WARNING_SECONDS]
                ?.takeIf { it in timeOptions } ?: 10,
            navigationSound = prefs[AppSettingKeys.NAVIGATION_WARNING_SOUND] ?: false,
            camerasEnabled = prefs[AppSettingKeys.CAMERA_WARNINGS] ?: false,
            cameraSeconds = prefs[AppSettingKeys.CAMERA_WARNING_SECONDS]
                ?.takeIf { it in timeOptions } ?: 5,
        )
    }
}
