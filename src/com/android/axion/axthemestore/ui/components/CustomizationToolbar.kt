/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axthemestore.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.axion.axthemestore.R

enum class StoreSection(
    val route: String,
    val icon: ImageVector,
    @StringRes val label: Int,
    @StringRes val description: Int,
) {
    UI("themes", Icons.Default.Palette, R.string.store_tab_ui, R.string.store_ui_customization),
    FONTS(
        "fonts",
        Icons.Default.TextFields,
        R.string.store_tab_fonts,
        R.string.store_font_customization,
    ),
    UDFPS(
        "udfps",
        Icons.Default.Fingerprint,
        R.string.store_tab_udfps,
        R.string.store_udfps_customization,
    ),
}

@Composable
fun CustomizationToolbar(
    sections: List<StoreSection>,
    selected: StoreSection,
    onSelect: (StoreSection) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val width = 112.dp * sections.size * fontScale.coerceIn(1f, 1.3f)
    val showIcons = sections.size < 3 || fontScale <= 1.3f
    HorizontalFloatingToolbar(
        expanded = true,
        shape = CircleShape,
        contentPadding = PaddingValues(6.dp),
        expandedShadowElevation = 6.dp,
        colors =
            FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                toolbarContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        BoxWithConstraints(Modifier.widthIn(max = width).width(width).height(48.dp)) {
            val itemWidth = maxWidth / sections.size
            val offset by
                animateDpAsState(
                    itemWidth * sections.indexOf(selected).coerceAtLeast(0),
                    MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "customization tab",
                )
            Box(
                Modifier.offset(x = offset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                sections.forEach { section ->
                    val isSelected = section == selected
                    val color by
                        animateColorAsState(
                            if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "customization icon",
                        )
                    val description =
                        stringResource(section.description)
                    Row(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(
                                isSelected,
                                role = Role.Tab,
                                onClick = { onSelect(section) },
                            )
                            .semantics { contentDescription = description },
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showIcons) {
                            Icon(section.icon, null, Modifier.size(22.dp), tint = color)
                        }
                        Text(
                            stringResource(section.label),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = color,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            }
        }
    }
}
