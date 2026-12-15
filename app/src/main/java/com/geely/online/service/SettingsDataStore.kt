package com.geely.online.service

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

object AppSettingKeys {
    val NAVIGATION_WARNING_DISTANCE = intPreferencesKey("navigation_hud_distance_meters")
    val NAVIGATION_WARNING_SECONDS = intPreferencesKey("navigation_hud_timeout_seconds")
    val NAVIGATION_WARNING_SOUND = booleanPreferencesKey("navigation_hud_sound_enabled")
    val DASHBOARD_SHOW_METERS = booleanPreferencesKey("dashboard_show_meters")
    val CAMERA_WARNINGS = booleanPreferencesKey("camera_hud_enabled")
    val CAMERA_WARNING_SECONDS = intPreferencesKey("camera_hud_timeout_seconds")
    // This key is shared by OHU and native maneuvers to preserve the installed user's choice.
    val OHU_NAVIGATION_ARTWORK = booleanPreferencesKey("ohu_navigation_artwork")
    val LOGS_ENABLED = booleanPreferencesKey("logs_enabled")
    val DISPLAY_AS_APP_SOURCE_KEY = stringPreferencesKey("display_as_app_source_key")
    val DISPLAY_LIKE_INSTEAD_OF_PREVIOUS = booleanPreferencesKey("display_like_instead_of_previous")
    val LIKE_MODE = intPreferencesKey("like_mode")
}
