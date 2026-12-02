package com.geely.online.service

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geely.online.service.ui.RenderSwitcher
import com.geely.online.service.ui.theme.AppTheme
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
internal fun DashboardWarningSettingsContent() {
    val context = LocalContext.current.applicationContext
    val store = context.settingsDataStore
    val scope = rememberCoroutineScope()
    val settings by remember(store) { store.data.map { DashboardWarningSettings.from(it) } }
        .collectAsStateWithLifecycle(initialValue = DashboardWarningSettings())
    val row = Modifier.padding(horizontal = 20.dp)

    fun <T> update(key: Preferences.Key<T>, value: T) {
        scope.launch { store.edit { it[key] = value } }
    }

    RenderSwitcher(
        modifier = row,
        title = stringResource(R.string.ohu_nav_artwork_title),
        subtitle = stringResource(R.string.ohu_nav_artwork_summary),
        value = settings.maneuversEnabled,
        groupDivider = false,
        onChange = { update(AppSettingKeys.OHU_NAVIGATION_ARTWORK, it) }
    )

    if (settings.maneuversEnabled) {
        WarningValueSetting(row, R.string.dashboard_distance_title, R.string.dashboard_distance_summary,
            R.string.ohu_nav_distance, settings.distanceMeters, DashboardWarningSettings.distanceOptions) {
            update(AppSettingKeys.NAVIGATION_WARNING_DISTANCE, it)
        }
        WarningValueSetting(row, R.string.dashboard_maneuver_time_title, R.string.dashboard_maneuver_time_summary,
            R.string.dashboard_seconds, settings.maneuverSeconds, DashboardWarningSettings.timeOptions) {
            update(AppSettingKeys.NAVIGATION_WARNING_SECONDS, it)
        }
        RenderSwitcher(
            modifier = row,
            title = stringResource(R.string.dashboard_sound_title),
            subtitle = stringResource(R.string.dashboard_sound_summary),
            value = settings.navigationSound,
            groupDivider = false,
            onChange = { update(AppSettingKeys.NAVIGATION_WARNING_SOUND, it) }
        )
    }

    RenderSwitcher(
        modifier = row,
        title = stringResource(R.string.dashboard_cameras_title),
        subtitle = stringResource(R.string.dashboard_cameras_summary),
        value = settings.camerasEnabled,
        groupDivider = false,
        onChange = { update(AppSettingKeys.CAMERA_WARNINGS, it) }
    )
    if (settings.camerasEnabled) {
        WarningValueSetting(row, R.string.dashboard_camera_time_title, R.string.dashboard_camera_time_summary,
            R.string.dashboard_seconds, settings.cameraSeconds, DashboardWarningSettings.timeOptions) {
            update(AppSettingKeys.CAMERA_WARNING_SECONDS, it)
        }
    }
}

@Composable
private fun WarningValueSetting(
    modifier: Modifier,
    title: Int,
    description: Int,
    format: Int,
    value: Int,
    options: List<Int>,
    onChange: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = AppTheme.typography.screenTitle,
                color = AppTheme.colors.contentPrimary)
            Text(stringResource(description), style = AppTheme.typography.dialogSubtitle,
                color = AppTheme.colors.contentPrimary.copy(alpha = .65f))
        }
        Button(onClick = { open = true }) { Text(stringResource(format, value)) }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(title)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 296.dp)) {
                    items(options) { option ->
                        TextButton(onClick = {
                            onChange(option)
                            open = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(format, option))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}
