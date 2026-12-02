package com.geely.online.service

import android.graphics.Bitmap

internal enum class WarningSource { OHU, YANDEX, TWO_GIS, CAMERA }

internal data class CameraWarning(val type: Int, val direction: Int, val speedLimit: Int)

internal data class DashboardWarning(
    val source: WarningSource,
    val distanceMeters: Int?,
    val label: String = "",
    val maneuver: OhuNavigationManeuver? = null,
    val image: Bitmap? = null,
    val camera: CameraWarning? = null,
) {
    // Movement changes the distance but does not normally introduce a different maneuver.
    val identity get() = listOf(source, label, maneuver?.arrow, maneuver?.left, maneuver?.exitNumber)

    fun roundedForDisplay(): DashboardWarning {
        val rounded = distanceMeters?.let(NavigationDistance::rounded)
        return copy(distanceMeters = rounded, maneuver = maneuver?.copy(distanceMeters = rounded ?: 0))
    }
}

internal class DashboardWarningQueue {
    private data class Entry(val warning: DashboardWarning, val receivedAt: Long)
    private val entries = mutableMapOf<WarningSource, Entry>()

    fun update(source: WarningSource, warning: DashboardWarning?, now: Long) {
        if (warning == null) entries.remove(source) else entries[source] = Entry(warning, now)
    }

    fun clear() = entries.clear()

    fun prune(now: Long, settings: DashboardWarningSettings) {
        entries.entries.removeAll { (source, entry) ->
            expiresAt(entry, settings) <= now || when (source) {
                WarningSource.CAMERA -> !settings.camerasEnabled
                else -> !settings.maneuversEnabled ||
                    entry.warning.distanceMeters?.let { it > settings.distanceMeters } != false
            }
        }
    }

    fun current(ohuPlayingSource: Boolean): DashboardWarning? {
        return entries[WarningSource.CAMERA]?.warning
            ?: entries[WarningSource.OHU]?.warning?.takeIf { ohuPlayingSource }
            ?: entries.values.filter { it.warning.source in LOCAL_NAVIGATORS }
                .maxByOrNull { it.receivedAt }?.warning
    }

    fun nextExpiry(settings: DashboardWarningSettings): Long? =
        entries.values.minOfOrNull { expiresAt(it, settings) }

    private fun expiresAt(entry: Entry, settings: DashboardWarningSettings): Long {
        val seconds = if (entry.warning.source == WarningSource.CAMERA) settings.cameraSeconds
            else settings.maneuverSeconds
        return entry.receivedAt + seconds * 1000L
    }

    private companion object {
        val LOCAL_NAVIGATORS = setOf(WarningSource.YANDEX, WarningSource.TWO_GIS)
    }
}
