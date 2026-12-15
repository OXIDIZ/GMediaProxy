package com.geely.online.service

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
            R.string.dashboard_meter_unit, settings.distanceMeters, DashboardWarningSettings.distanceRange,
            DashboardWarningSettings.DEFAULT_DISTANCE_METERS) {
            update(AppSettingKeys.NAVIGATION_WARNING_DISTANCE, it)
        }
        WarningValueSetting(row, R.string.dashboard_maneuver_time_title, R.string.dashboard_maneuver_time_summary,
            R.string.dashboard_second_unit, settings.maneuverSeconds, DashboardWarningSettings.timeRange,
            DashboardWarningSettings.DEFAULT_MANEUVER_SECONDS) {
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
            R.string.dashboard_second_unit, settings.cameraSeconds, DashboardWarningSettings.timeRange,
            DashboardWarningSettings.DEFAULT_CAMERA_SECONDS) {
            update(AppSettingKeys.CAMERA_WARNING_SECONDS, it)
        }
    }

    RenderSwitcher(
        modifier = row,
        title = stringResource(R.string.dashboard_show_meters_title),
        subtitle = stringResource(R.string.dashboard_show_meters_summary),
        value = settings.showMeters,
        groupDivider = false,
        onChange = { update(AppSettingKeys.DASHBOARD_SHOW_METERS, it) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WarningValueSetting(
    modifier: Modifier,
    title: Int,
    description: Int,
    unit: Int,
    value: Int,
    range: WarningValueRange,
    default: Int,
    onChange: (Int) -> Unit
) {
    val label = stringResource(title)
    val unitLabel = stringResource(unit)
    val focusManager = LocalFocusManager.current
    val accent = AppTheme.colors.contentAccent
    val textColor = AppTheme.colors.contentPrimary
    var selected by remember(value) { mutableIntStateOf(value) }
    var draft by remember(value) { mutableStateOf(value.toString()) }
    var fieldFocused by remember { mutableStateOf(false) }

    fun setValue(next: Int) {
        selected = next
        draft = next.toString()
    }

    fun commitDraft() {
        setValue(range.enteredValue(draft, selected))
        if (selected != value) onChange(selected)
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(label, style = AppTheme.typography.screenTitle, color = textColor)
        Text(
            stringResource(description), style = AppTheme.typography.dialogSubtitle,
            color = textColor.copy(alpha = .65f)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val sliderColors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = AppTheme.colors.surfaceMenu,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
            Slider(
                value = selected.toFloat(),
                onValueChange = { position ->
                    val next = range.sliderValue(position)
                    if (fieldFocused) {
                        fieldFocused = false
                        focusManager.clearFocus()
                    }
                    setValue(next)
                },
                onValueChangeFinished = { if (selected != value) onChange(selected) },
                valueRange = range.min.toFloat()..range.max.toFloat(),
                steps = range.steps,
                modifier = Modifier.weight(1f).semantics { contentDescription = "$label, $unitLabel" },
                colors = sliderColors,
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        modifier = Modifier.height(8.dp),
                        colors = sliderColors,
                        drawStopIndicator = null,
                        drawTick = { _, _ -> }
                    )
                }
            )
            BasicTextField(
                value = draft,
                onValueChange = { input ->
                    if (input.length <= range.max.toString().length && input.all { it in '0'..'9' }) {
                        draft = input
                    }
                },
                modifier = Modifier
                    .width(76.dp)
                    .height(48.dp)
                    .border(1.dp, if (fieldFocused) accent else AppTheme.colors.sliderPassive, RoundedCornerShape(8.dp))
                    .onFocusChanged { state ->
                        val wasFocused = fieldFocused
                        fieldFocused = state.isFocused
                        if (wasFocused && !state.isFocused) commitDraft()
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter)
                        ) {
                            focusManager.clearFocus()
                            true
                        } else false
                    }
                    .semantics { contentDescription = "$label, $unitLabel" },
                singleLine = true,
                textStyle = AppTheme.typography.screenTitle.copy(color = textColor, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                decorationBox = { input ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { input() }
                }
            )
            Text(
                unitLabel,
                modifier = Modifier.width(16.dp),
                style = AppTheme.typography.dialogSubtitle,
                color = textColor,
                textAlign = TextAlign.Center
            )
            OutlinedIconButton(onClick = {
                fieldFocused = false
                focusManager.clearFocus()
                setValue(default)
                onChange(default)
            }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.dashboard_reset_value, label, default, unitLabel),
                    tint = accent
                )
            }
        }
    }
}
