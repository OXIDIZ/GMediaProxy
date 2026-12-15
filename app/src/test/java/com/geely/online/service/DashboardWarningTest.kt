package com.geely.online.service

import androidx.datastore.preferences.core.preferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardWarningTest {
    private val ohu = DashboardWarning(WarningSource.OHU, 780)
    private val yandex = DashboardWarning(WarningSource.YANDEX, 200)
    private val camera = DashboardWarning(WarningSource.CAMERA, 125)
    private val settings = DashboardWarningSettings(
        maneuversEnabled = true, distanceMeters = 1000, maneuverSeconds = 15,
        camerasEnabled = true, cameraSeconds = 3
    )

    @Test
    fun meterUnitDefaultsToVisibleAndCanBeHidden() {
        assertTrue(DashboardWarningSettings.from(preferencesOf()).showMeters)
        val hidden = preferencesOf(AppSettingKeys.DASHBOARD_SHOW_METERS to false)
        assertEquals(false, DashboardWarningSettings.from(hidden).showMeters)
    }

    @Test
    fun chosenDistanceAndTimeoutApplyToManeuvers() {
        val queue = DashboardWarningQueue()
        queue.update(WarningSource.OHU, ohu, 1000)
        queue.prune(1000, settings.copy(distanceMeters = 500))
        assertNull(queue.current(true))

        queue.update(WarningSource.OHU, ohu, 1000)
        queue.prune(15999, settings)
        assertEquals(ohu, queue.current(true))
        assertEquals(16_000L, queue.nextExpiry(settings))
        queue.prune(16000, settings)
        assertNull(queue.current(true))
    }

    @Test
    fun refreshedCameraTemporarilyTakesPriorityAndReturnsToNavigation() {
        val queue = DashboardWarningQueue()
        queue.update(WarningSource.OHU, ohu, 1000)
        queue.update(WarningSource.YANDEX, yandex, 1500)
        queue.update(WarningSource.CAMERA, camera, 2000)
        queue.update(WarningSource.CAMERA, camera, 3000)
        queue.prune(5999, settings)
        assertEquals(camera, queue.current(true))
        queue.prune(6000, settings)
        assertEquals(ohu, queue.current(true))
        assertEquals(yandex, queue.current(false))
        queue.update(WarningSource.OHU, null, 6000)
        assertEquals(yandex, queue.current(true))
        queue.clear()
        assertNull(queue.current(true))
    }

    @Test
    fun turningOffOneTypeKeepsTheOtherAndLegacySwitchSurvivesUpgrade() {
        val queue = DashboardWarningQueue()
        queue.update(WarningSource.YANDEX, yandex, 1000)
        queue.update(WarningSource.CAMERA, camera, 1000)
        queue.prune(1000, settings.copy(maneuversEnabled = false))
        assertEquals(camera, queue.current(true))
        queue.prune(1000, settings.copy(camerasEnabled = false))
        assertNull(queue.current(true))

        val restored = DashboardWarningSettings.from(preferencesOf(AppSettingKeys.OHU_NAVIGATION_ARTWORK to true))
        assertTrue(restored.maneuversEnabled)
        assertEquals(500, restored.distanceMeters)
        assertEquals(10, restored.maneuverSeconds)
        assertEquals(5, restored.cameraSeconds)
    }

    @Test
    fun nativeNavigatorDistancesUseUnitsAndKeepRoadNames() {
        assertEquals(1200, NavigationDistance.meters("1,2 км — Проспект"))
        assertEquals(300, NavigationDistance.meters("300\u00a0м — 2-я улица"))
        assertEquals(750, NavigationDistance.meters("In 0.75 km"))
        assertEquals("2-я улица", NavigationDistance.road("300 м — 2-я улица"))
        assertEquals("2-я улица", NavigationDistance.road("300м—2-я улица"))
        assertNull(NavigationDistance.meters("Маршрут завершён"))
        assertNull(NavigationDistance.meters("70 мин"))
    }
    @Test
    fun distanceSliderUsesTenMetersAndKeyboardAcceptsTheExactValue() {
        val distance = DashboardWarningSettings.distanceRange
        assertEquals(189, distance.steps)
        assertEquals(510, distance.sliderValue(507f))
        assertEquals(2000, distance.sliderValue(2100f))
        assertEquals(735, distance.enteredValue("735", 500))
        assertEquals(100, distance.enteredValue("9", 500))
        assertEquals(500, distance.enteredValue("", 500))
    }

    @Test
    fun finerSettingsSurviveReloadWithoutLosingExistingPresets() {
        val settings = DashboardWarningSettings.from(preferencesOf(
            AppSettingKeys.NAVIGATION_WARNING_DISTANCE to 735,
            AppSettingKeys.NAVIGATION_WARNING_SECONDS to 12,
            AppSettingKeys.CAMERA_WARNING_SECONDS to 7
        ))
        assertEquals(735, settings.distanceMeters)
        assertEquals(12, settings.maneuverSeconds)
        assertEquals(7, settings.cameraSeconds)
        assertEquals(11, DashboardWarningSettings.timeRange.sliderValue(10.7f))
    }

}
