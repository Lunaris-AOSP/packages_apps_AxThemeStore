/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.android.axion.axthemestore.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.data.model.StandardComponents
import com.android.axion.axthemestore.data.model.Theme
import com.android.axion.axthemestore.data.model.ThemeInstallState
import com.android.axion.axthemestore.ui.components.*
import com.android.axion.axthemestore.udfps.UdfpsSettings
import com.android.axion.axthemestore.viewmodel.ThemeStoreViewModel
import com.android.axion.axthemestore.viewmodel.UdfpsUiState
import com.android.axion.axthemestore.viewmodel.UdfpsViewModel
import com.android.axion.compose.preferences.ExpressiveSwitch
import kotlin.math.roundToInt

@Composable
fun UdfpsCustomizationScreen(
    viewModel: UdfpsViewModel,
    storeViewModel: ThemeStoreViewModel,
    onThemeClick: (Theme) -> Unit,
    bottomPadding: Dp = 100.dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val storeState by storeViewModel.uiState.collectAsStateWithLifecycle()
    val themeStates by storeViewModel.themeStates.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    var animations by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val gridState = rememberLazyGridState()
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbar = remember { SnackbarHostState() }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::setCustomImage)
        }
    val category =
        if (animations) StandardComponents.UDFPS_ANIMATION else StandardComponents.UDFPS_ICON
    val themes =
        remember(storeState.themes, category, query) {
            storeState.themes.filter {
                it.category == category && it.name.contains(query.trim(), ignoreCase = true)
            }
        }
    val message = state.message?.let { stringResource(it) }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = bottomPadding)) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StoreEmblem(Icons.Default.Fingerprint, Modifier.size(36.dp))
                Text(
                    stringResource(R.string.store_tab_udfps),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                IconButton(
                    enabled = !storeState.isLoading,
                    onClick = { storeViewModel.loadThemes(forceRefresh = true) },
                ) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.refresh))
                }
            }
            LazyVerticalGrid(
                columns =
                    GridCells.Adaptive(148.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "intro", span = { GridItemSpan(maxLineSpan) }) { UdfpsIntro() }
                item(key = "preview", span = { GridItemSpan(maxLineSpan) }) {
                    SensorCard(
                        state,
                        onSizeChange = viewModel::setAnimationSize,
                        onOffsetChange = viewModel::setAnimationOffset,
                        onReset = viewModel::resetAnimation,
                    )
                }
                item(key = "options", span = { GridItemSpan(maxLineSpan) }) {
                    UdfpsOptions(
                        state,
                        onPickImage = {
                            keyboard?.hide()
                            picker.launch(arrayOf("image/*"))
                        },
                        onRemoveImage = viewModel::removeCustomImage,
                        onShowOnAodChange = viewModel::setShowIconOnAod,
                        onAnimationEnabledChange = viewModel::setAnimationEnabled,
                        onRemoveIcon = {
                            storeViewModel.clearCategoryTheme(UdfpsSettings.CATEGORY_ICON)
                        },
                        onRemoveAnimation = {
                            storeViewModel.clearCategoryTheme(UdfpsSettings.CATEGORY_ANIMATION)
                        },
                    )
                }
                item(key = "sources", span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.selectableGroup(),
                        ) {
                            FilterChip(
                                selected = !animations,
                                onClick = { animations = false },
                                label = { Text(stringResource(R.string.udfps_icons)) },
                                leadingIcon = {
                                    Icon(Icons.Default.Fingerprint, null, Modifier.size(18.dp))
                                },
                            )
                            FilterChip(
                                selected = animations,
                                onClick = { animations = true },
                                label = { Text(stringResource(R.string.udfps_animations)) },
                                leadingIcon = {
                                    Icon(Icons.Default.Animation, null, Modifier.size(18.dp))
                                },
                            )
                        }
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            placeholder = {
                                Text(
                                    stringResource(
                                        if (animations) R.string.udfps_search_animations
                                        else R.string.udfps_search_icons
                                    )
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = {
                                if (query.isNotEmpty())
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Close, stringResource(R.string.clear))
                                    }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        )
                        Text(
                            pluralStringResource(R.plurals.theme_count, themes.size, themes.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                items(themes, key = { it.id }, contentType = { "theme" }) { theme ->
                    ThemeCard(
                        theme,
                        themeStates[theme.id] ?: ThemeInstallState.NotInstalled,
                        onClick = {
                            keyboard?.hide()
                            onThemeClick(theme)
                        },
                    )
                }
                if (themes.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (storeState.isLoading) {
                                LoadingIndicator(Modifier.size(56.dp))
                            } else {
                                StoreEmblem(Icons.Default.Fingerprint, Modifier.size(72.dp))
                                Text(
                                    storeState.error.takeIf { query.isBlank() }
                                        ?: stringResource(R.string.udfps_no_themes),
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                )
                                if (query.isBlank()) {
                                    FilledTonalButton(
                                        onClick = { storeViewModel.loadThemes(forceRefresh = true) }
                                    ) {
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UdfpsIntro() {
    Column(
        Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.udfps_headline),
            style = MaterialTheme.typography.displayMediumEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.udfps_intro),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SensorCard(
    state: UdfpsUiState,
    onSizeChange: (Int) -> Unit,
    onOffsetChange: (Int) -> Unit,
    onReset: () -> Unit,
) {
    val config = state.config
    val hasAnimation = config.animationEnabled && config.animationPackage != null
    var aod by rememberSaveable { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var playToggled by rememberSaveable { mutableStateOf(false) }
    var size by remember(config.animationSize) { mutableFloatStateOf(config.animationSize.toFloat()) }
    var offset by
        remember(config.animationOffset) { mutableFloatStateOf(config.animationOffset.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    val previewDescription = stringResource(R.string.udfps_preview_description)

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.padding(6.dp)) {
            Box(
                Modifier.fillMaxWidth().height(280.dp).clip(MaterialTheme.shapes.extraLarge)
            ) {
                UdfpsSensorPreview(
                    config =
                        config.copy(
                            animationSize = size.roundToInt(),
                            animationOffset = offset.roundToInt(),
                        ),
                    sensorRadius = state.sensorRadius,
                    aod = aod,
                    playing = hasAnimation && (pressed || playToggled || dragging),
                    onPressedChange = { pressed = it },
                    modifier =
                        Modifier.fillMaxSize().semantics { contentDescription = previewDescription },
                )
                if (hasAnimation) {
                    Text(
                        stringResource(R.string.udfps_hold_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.TopCenter).padding(16.dp),
                    )
                    FilledTonalIconToggleButton(
                        checked = playToggled,
                        onCheckedChange = { playToggled = it },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    ) {
                        Icon(
                            if (playToggled) Icons.Default.Stop else Icons.Default.PlayArrow,
                            stringResource(R.string.udfps_play),
                        )
                    }
                }
            }
            Column(
                Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !aod,
                        onClick = { aod = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) {
                        Text(stringResource(R.string.udfps_lock_screen), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = aod,
                        onClick = { aod = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) {
                        Text(stringResource(R.string.udfps_aod), maxLines = 1)
                    }
                }
                val offsetValue = offset.roundToInt()
                UdfpsSlider(
                    label = stringResource(R.string.udfps_size),
                    valueLabel = stringResource(R.string.udfps_percent, size.roundToInt() + 50),
                    value = size,
                    range = UdfpsSettings.SIZE_RANGE,
                    enabled = hasAnimation,
                    onValueChange = {
                        dragging = true
                        size = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        onSizeChange(size.roundToInt())
                    },
                )
                UdfpsSlider(
                    label = stringResource(R.string.udfps_position),
                    valueLabel =
                        if (offsetValue == 0) stringResource(R.string.udfps_centered)
                        else stringResource(R.string.udfps_dp, offsetValue),
                    value = offset,
                    range = UdfpsSettings.OFFSET_RANGE,
                    enabled = hasAnimation,
                    onValueChange = {
                        dragging = true
                        offset = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        onOffsetChange(offset.roundToInt())
                    },
                )
                if (!hasAnimation) {
                    Text(
                        stringResource(
                            if (config.animationEnabled) R.string.udfps_need_animation
                            else R.string.udfps_animation_off
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (
                    config.animationSize != UdfpsSettings.DEFAULT_SIZE ||
                        config.animationOffset != UdfpsSettings.DEFAULT_OFFSET
                ) {
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.udfps_reset_animation))
                    }
                }
            }
        }
    }
}

@Composable
private fun UdfpsSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: IntRange,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(Modifier.alpha(if (enabled) 1f else 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            enabled = enabled,
            modifier =
                Modifier.semantics {
                    contentDescription = label
                    stateDescription = valueLabel
                },
        )
    }
}

@Composable
private fun UdfpsOptions(
    state: UdfpsUiState,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onShowOnAodChange: (Boolean) -> Unit,
    onAnimationEnabledChange: (Boolean) -> Unit,
    onRemoveIcon: () -> Unit,
    onRemoveAnimation: () -> Unit,
) {
    val config = state.config
    val hasImage = config.customImagePath != null
    val canRemoveIcon = !hasImage && config.iconPackage != null
    val canRemoveAnimation = config.animationPackage != null
    val count = 3 + listOf(hasImage, canRemoveIcon, canRemoveAnimation).count { it }
    var index = 0
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        UdfpsActionRow(
            stringResource(R.string.udfps_custom_image),
            stringResource(
                if (hasImage) R.string.udfps_custom_image_active
                else R.string.udfps_custom_image_summary
            ),
            Icons.Default.AddPhotoAlternate,
            storeGroupedShape(index++, count),
            enabled = !state.savingImage,
            loading = state.savingImage,
            onClick = onPickImage,
        )
        if (hasImage) {
            UdfpsActionRow(
                stringResource(R.string.udfps_remove_image),
                null,
                Icons.Default.DeleteOutline,
                storeGroupedShape(index++, count),
                enabled = !state.savingImage,
                onClick = onRemoveImage,
            )
        }
        UdfpsSwitchRow(
            stringResource(R.string.udfps_show_on_aod),
            stringResource(
                if (config.hasCustomIcon) R.string.udfps_show_on_aod_summary
                else R.string.udfps_show_on_aod_unavailable
            ),
            Icons.Default.Nightlight,
            storeGroupedShape(index++, count),
            checked = config.showIconOnAod,
            enabled = config.hasCustomIcon,
            onCheckedChange = onShowOnAodChange,
        )
        UdfpsSwitchRow(
            stringResource(R.string.udfps_animation_enabled),
            stringResource(R.string.udfps_animation_enabled_summary),
            Icons.Default.Animation,
            storeGroupedShape(index++, count),
            checked = config.animationEnabled,
            onCheckedChange = onAnimationEnabledChange,
        )
        if (canRemoveIcon) {
            UdfpsActionRow(
                stringResource(R.string.udfps_default_icon),
                null,
                Icons.Default.Restore,
                storeGroupedShape(index++, count),
                onClick = onRemoveIcon,
            )
        }
        if (canRemoveAnimation) {
            UdfpsActionRow(
                stringResource(R.string.udfps_default_animation),
                null,
                Icons.Default.Restore,
                storeGroupedShape(index, count),
                onClick = onRemoveAnimation,
            )
        }
    }
}

@Composable
private fun UdfpsSwitchRow(
    title: String,
    summary: String,
    icon: ImageVector,
    shape: Shape,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceBright) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .alpha(if (enabled) 1f else 0.6f)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UdfpsRowContent(title, summary, icon)
            ExpressiveSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
private fun UdfpsActionRow(
    title: String,
    summary: String?,
    icon: ImageVector,
    shape: Shape,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UdfpsRowContent(title, summary, icon)
            if (loading) LoadingIndicator(Modifier.size(24.dp))
            else Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RowScope.UdfpsRowContent(title: String, summary: String?, icon: ImageVector) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (summary != null) {
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
