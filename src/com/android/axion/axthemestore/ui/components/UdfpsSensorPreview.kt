/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.axion.axthemestore.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.util.DisplayUtils
import android.view.WindowManager
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.axion.axthemestore.udfps.UdfpsConfig
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SYSTEMUI = "com.android.systemui"
private const val FALLBACK_ANIMATION_DP = 280f
private const val FALLBACK_RADIUS_DP = 32f
private const val GLOW_RING_SCALE = 1.5f

private class SensorIcon(val drawable: Drawable, val scale: Float = 1f)

@Composable
fun UdfpsSensorPreview(
    config: UdfpsConfig,
    sensorRadius: Int?,
    aod: Boolean,
    playing: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val screenWidth = remember(window) { screenWidth(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val onPressed by rememberUpdatedState(onPressedChange)
    val displayScale = remember(window) { displayScale(context) }
    val defaultSize =
        remember(density) {
            systemUiDimen(context, "udfps_animation_size")
                ?: with(density) { FALLBACK_ANIMATION_DP.dp.toPx() }
        }
    val defaultOffset =
        remember(density) { systemUiDimen(context, "udfps_animation_offset") ?: 0f }
    val icon by
        produceState<SensorIcon?>(null, config.iconPackage, config.customImagePath) {
            value = withContext(Dispatchers.IO) { loadIcon(context, config) }
        }
    var frame by remember(config.animationPackage) { mutableStateOf<ImageBitmap?>(null) }

    BoxWithConstraints(
        modifier.clipToBounds().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val scale = (with(density) { maxWidth.toPx() } / screenWidth).coerceAtMost(1f)
        val radius =
            sensorRadius?.let { it * displayScale }
                ?: with(density) { FALLBACK_RADIUS_DP.dp.toPx() }
        val iconSize = radius * 2 * scale
        val animationSize = defaultSize * (0.5f + config.animationSize / 100f) * scale
        val animationOffset =
            (defaultOffset + config.animationOffset * density.density) * scale
        val decodeSize = (defaultSize * 1.5f * scale).roundToInt()

        LaunchedEffect(config.animationPackage, playing, decodeSize, lifecycleOwner) {
            val overlay = config.animationPackage
            if (!playing || overlay == null) {
                frame = null
                return@LaunchedEffect
            }
            val frames =
                withContext(Dispatchers.IO) {
                    runCatching { loadUdfpsFrames(context, overlay, decodeSize) }.getOrNull()
                } ?: return@LaunchedEffect
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                playUdfpsFrames(frames, context.display.refreshRate) { frame = it }
            }
        }

        Box(
            Modifier.fillMaxSize().drawBehind {
                val current = frame ?: return@drawBehind
                val side = animationSize.roundToInt()
                drawImage(
                    current,
                    dstOffset =
                        IntOffset(
                            ((size.width - animationSize) / 2).roundToInt(),
                            ((size.height - animationSize) / 2 + animationOffset).roundToInt(),
                        ),
                    dstSize = IntSize(side, side),
                    filterQuality = FilterQuality.Low,
                )
            }
        )
        val iconDp = with(density) { iconSize.toDp() }
        val current = icon
        when {
            aod && !(config.showIconOnAod && config.hasCustomIcon) ->
                Icon(
                    Icons.Default.Fingerprint,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.requiredSize(iconDp * 0.6f),
                )
            current != null ->
                AndroidView(
                    factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_XY } },
                    update = { view ->
                        if (view.drawable !== current.drawable) {
                            view.setImageDrawable(current.drawable)
                            (current.drawable as? AnimatedImageDrawable)?.start()
                        }
                    },
                    modifier = Modifier.requiredSize(iconDp * current.scale),
                )
        }
        Box(
            Modifier.requiredSize(iconDp).clip(CircleShape).pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressed(true)
                        try {
                            awaitRelease()
                        } finally {
                            onPressed(false)
                        }
                    }
                )
            }
        )
    }
}

private fun screenWidth(context: Context): Int {
    val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
    return minOf(bounds.width(), bounds.height()).coerceAtLeast(1)
}

private fun displayScale(context: Context): Float =
    runCatching { DisplayUtils.getScaleFactor(context) }.getOrDefault(1f)

private fun systemUiDimen(context: Context, name: String): Float? =
    runCatching {
            val resources = context.packageManager.getResourcesForApplication(SYSTEMUI)
            val id = resources.getIdentifier(name, "dimen", SYSTEMUI)
            if (id != 0) resources.getDimension(id) else null
        }
        .getOrNull()

private fun loadIcon(context: Context, config: UdfpsConfig): SensorIcon? {
    config.customImagePath?.let { path ->
        runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(File(path))) }
            .getOrNull()
            ?.let {
                (it as? AnimatedImageDrawable)?.repeatCount =
                    AnimatedImageDrawable.REPEAT_INFINITE
                return SensorIcon(it)
            }
    }
    val theme = config.iconPackage?.let { loadDrawable(context, it, "udfps_icon") }
    if (theme != null) return SensorIcon(theme)
    return loadDrawable(context, SYSTEMUI, "udfps_glow_ring")?.let {
        SensorIcon(it, GLOW_RING_SCALE)
    }
}

private fun loadDrawable(context: Context, packageName: String, name: String): Drawable? =
    runCatching {
            val resources = context.packageManager.getResourcesForApplication(packageName)
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) resources.getDrawable(id, null) else null
        }
        .getOrNull()
