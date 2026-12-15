package com.geely.online.service

import androidx.datastore.preferences.core.Preferences
import kotlin.math.roundToInt

internal data class WarningValueRange(val min: Int, val max: Int, val sliderStep: Int) {
    val steps = (max - min) / sliderStep - 1

    fun sliderValue(position: Float): Int =
        (min + ((position - min) / sliderStep).roundToInt() * sliderStep).coerceIn(min, max)

    fun enteredValue(text: String, previous: Int): Int =
        text.toIntOrNull()?.coerceIn(min, max) ?: previous

    fun read(value: Int?, default: Int): Int = value?.takeIf { it in min..max } ?: default
}

internal data class DashboardWarningSettings(
    val maneuversEnabled: Boolean = false,
    val distanceMeters: Int = DEFAULT_DISTANCE_METERS,
    val maneuverSeconds: Int = DEFAULT_MANEUVER_SECONDS,
    val navigationSound: Boolean = false,
    val camerasEnabled: Boolean = false,
    val cameraSeconds: Int = DEFAULT_CAMERA_SECONDS,
    val showMeters: Boolean = true,
) {
    companion object {
        const val DEFAULT_DISTANCE_METERS = 500
        const val DEFAULT_MANEUVER_SECONDS = 10
        const val DEFAULT_CAMERA_SECONDS = 5

        val distanceRange = WarningValueRange(min = 100, max = 2000, sliderStep = 10)
        val timeRange = WarningValueRange(min = 3, max = 30, sliderStep = 1)

        fun from(prefs: Preferences) = DashboardWarningSettings(
            maneuversEnabled = prefs[AppSettingKeys.OHU_NAVIGATION_ARTWORK] ?: false,
            distanceMeters = distanceRange.read(prefs[AppSettingKeys.NAVIGATION_WARNING_DISTANCE], DEFAULT_DISTANCE_METERS),
            maneuverSeconds = timeRange.read(prefs[AppSettingKeys.NAVIGATION_WARNING_SECONDS], DEFAULT_MANEUVER_SECONDS),
            navigationSound = prefs[AppSettingKeys.NAVIGATION_WARNING_SOUND] ?: false,
            showMeters = prefs[AppSettingKeys.DASHBOARD_SHOW_METERS] ?: true,
            camerasEnabled = prefs[AppSettingKeys.CAMERA_WARNINGS] ?: false,
            cameraSeconds = timeRange.read(prefs[AppSettingKeys.CAMERA_WARNING_SECONDS], DEFAULT_CAMERA_SECONDS),
        )
    }
}
