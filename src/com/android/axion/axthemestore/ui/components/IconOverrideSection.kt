/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axthemestore.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.compose.preferences.ExpressiveSwitch

@Composable
fun IconOverrideSection(viewModel: ThemeStoreViewModel, modifier: Modifier = Modifier) {
    val overrides by viewModel.iconOverrides.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StoreSectionHeading(
            stringResource(R.string.icon_override_title),
            Modifier.padding(horizontal = 4.dp),
        )
        Text(
            stringResource(R.string.icon_override_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
        )
        IconOverrideRow(
            category = "wifi",
            title = stringResource(R.string.override_wifi_icon),
            summary = stringResource(R.string.override_wifi_icon_summary),
            checked = overrides.wifi,
            shape = storeGroupedShape(0, 2),
            onCheckedChange = { viewModel.setIconOverrides(overrides.copy(wifi = it)) },
        )
        IconOverrideRow(
            category = "signal",
            title = stringResource(R.string.override_signal_icon),
            summary = stringResource(R.string.override_signal_icon_summary),
            checked = overrides.signal,
            shape = storeGroupedShape(1, 2),
            onCheckedChange = { viewModel.setIconOverrides(overrides.copy(signal = it)) },
        )
    }
}

@Composable
private fun IconOverrideRow(
    category: String,
    title: String,
    summary: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceBright) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(storeCategoryIcon(category), null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressiveSwitch(checked = checked, onCheckedChange = null)
        }
    }
}
