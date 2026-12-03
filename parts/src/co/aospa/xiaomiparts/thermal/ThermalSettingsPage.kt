/*
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.aospa.xiaomiparts.R
import co.aospa.xiaomiparts.thermal.ThermalViewModel.AppEntry
import com.android.settingslib.spa.framework.compose.rememberDrawablePainter
import com.android.settingslib.spa.framework.compose.rememberLazyListStateAndHideKeyboardWhenStartScroll
import com.android.settingslib.spa.framework.compose.thenIf
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsShape
import com.android.settingslib.spa.framework.theme.SettingsSize
import com.android.settingslib.spa.framework.theme.SettingsSpace
import com.android.settingslib.spa.framework.theme.isSpaExpressiveEnabled
import com.android.settingslib.spa.widget.dialog.AlertDialogButton
import com.android.settingslib.spa.widget.dialog.rememberAlertDialogPresenter
import com.android.settingslib.spa.widget.preference.MainSwitchPreference
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import com.android.settingslib.spa.widget.scaffold.MoreOptionsAction
import com.android.settingslib.spa.widget.scaffold.SearchScaffold
import com.android.settingslib.spa.widget.ui.LazyCategory
import com.android.settingslib.spa.widget.ui.SettingsTitle

/** Fixed width so the dropdowns line up; fits the longest profile label ("Navigation"). */
private val ProfileButtonWidth = 136.dp

/**
 * Thermal profiles page: a main switch, then every launcher app with a dropdown to pick its thermal
 * profile. The overflow menu resets all apps to their default profile.
 */
@Composable
fun ThermalSettingsPage(viewModel: ThermalViewModel) {
    val enabled by viewModel.enabled.collectAsState()
    val apps by viewModel.apps.collectAsState()

    val resetDialog =
        rememberAlertDialogPresenter(
            confirmButton =
                AlertDialogButton(stringResource(android.R.string.ok)) {
                    viewModel.resetProfiles()
                },
            dismissButton = AlertDialogButton(stringResource(android.R.string.cancel)),
            title = stringResource(R.string.thermal_reset),
            text = { Text(stringResource(R.string.thermal_reset_message)) },
        )

    SearchScaffold(
        title = stringResource(R.string.thermal_title),
        actions = {
            MoreOptionsAction {
                MenuItem(text = stringResource(R.string.thermal_reset)) { resetDialog.open() }
            }
        },
    ) { bottomPadding, searchQuery ->
        val header = @Composable { ThermalMainSwitch(enabled, viewModel::setEnabled) }
        val appList = apps
        when {
            !enabled -> HeaderOnly(bottomPadding, header)
            appList == null -> HeaderOnly(bottomPadding, header) { LoadingText() }
            else -> {
                val query = searchQuery().trim()
                val filtered =
                    remember(appList, query) {
                        if (query.isEmpty()) appList
                        else appList.filter { it.label.contains(query, ignoreCase = true) }
                    }
                ThermalAppList(filtered, bottomPadding, header, viewModel::setProfile)
            }
        }
    }
}

@Composable
private fun ThermalMainSwitch(enabled: Boolean, onSwitchChange: (Boolean) -> Unit) {
    val switchTitle = stringResource(R.string.thermal_enable)
    MainSwitchPreference(
        object : SwitchPreferenceModel {
            override val title = switchTitle
            override val checked = { enabled }
            override val onCheckedChange = onSwitchChange
        }
    )
}

/** Header (and optional content) laid out with the same insets the app list uses. */
@Composable
private fun HeaderOnly(
    bottomPadding: Dp,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit = {},
) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(bottom = bottomPadding)
                .thenIf(isSpaExpressiveEnabled) {
                    Modifier.padding(
                        start = SettingsSpace.small1,
                        top = SettingsSpace.extraSmall4,
                        end = SettingsSpace.small1,
                    )
                }
    ) {
        header()
        content()
    }
}

@Composable
private fun LoadingText() {
    Text(
        text = stringResource(R.string.thermal_loading),
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ThermalAppList(
    apps: List<AppEntry>,
    bottomPadding: Dp,
    header: @Composable () -> Unit,
    onProfileChange: (String, ThermalProfile) -> Unit,
) {
    val state = rememberLazyListStateAndHideKeyboardWhenStartScroll()
    if (isSpaExpressiveEnabled) {
        // Same rounded-card grouping Settings uses for its app lists.
        LazyCategory(
            count = apps.size,
            key = { apps[it].packageName },
            bottomPadding = bottomPadding,
            state = state,
            header = header,
        ) { index ->
            ThermalAppItem(apps[index], onProfileChange)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(contentType = "header") { header() }
            items(apps, key = { it.packageName }) { ThermalAppItem(it, onProfileChange) }
        }
    }
}

@Composable
private fun ThermalAppItem(app: AppEntry, onProfileChange: (String, ThermalProfile) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    // Read here: thenIf's factory lambda isn't @Composable.
    val surfaceBright = MaterialTheme.colorScheme.surfaceBright
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .thenIf(isSpaExpressiveEnabled) {
                    Modifier.heightIn(min = SettingsDimension.preferenceMinHeight)
                        .background(surfaceBright, SettingsShape.CornerExtraSmall2)
                }
                // Tapping anywhere on the row opens the dropdown, like the old Spinner row.
                .clickable { expanded = true }
                .padding(
                    start = SettingsDimension.itemPaddingStart,
                    end = SettingsDimension.itemPaddingEnd,
                    top = SettingsDimension.itemPaddingVertical,
                    bottom = SettingsDimension.itemPaddingVertical,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(SettingsSize.medium3), contentAlignment = Alignment.Center) {
            Image(
                painter = rememberDrawablePainter(app.icon),
                contentDescription = null,
                modifier = Modifier.size(SettingsDimension.appIconItemSize),
            )
        }
        Spacer(modifier = Modifier.width(SettingsSpace.extraSmall6))
        Box(modifier = Modifier.weight(1f)) { SettingsTitle(app.label) }
        Spacer(modifier = Modifier.width(SettingsSpace.extraSmall4))
        ProfileDropdown(
            selected = app.profile,
            expanded = expanded,
            onExpandedChange = { expanded = it },
            onSelect = { onProfileChange(app.packageName, it) },
        )
    }
}

@Composable
private fun ProfileDropdown(
    selected: ThermalProfile,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (ThermalProfile) -> Unit,
) {
    Box {
        OutlinedButton(
            onClick = { onExpandedChange(true) },
            modifier = Modifier.width(ProfileButtonWidth),
            contentPadding = PaddingValues(start = 12.dp, end = 4.dp),
        ) {
            Text(
                text = stringResource(selected.label),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(imageVector = Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            ThermalProfile.values().forEach { profile ->
                DropdownMenuItem(
                    text = { Text(stringResource(profile.label)) },
                    onClick = {
                        onExpandedChange(false)
                        if (profile != selected) onSelect(profile)
                    },
                    trailingIcon =
                        if (profile == selected) {
                            { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                        } else {
                            null
                        },
                )
            }
        }
    }
}
