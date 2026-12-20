/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.axion.axthemestore.ui.components

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

internal class UdfpsFrames(
    private val resources: Resources,
    private val ids: List<Int>,
    private val durations: List<Int>,
    size: Int,
) {
    val count = ids.size
    private val sampleSize: Int
    private val buffers = arrayOfNulls<Bitmap>(3)
    private var next = 0

    init {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, ids[0], options)
        var sample = 1
        while (max(options.outWidth, options.outHeight) / (sample * 2) >= size) sample *= 2
        sampleSize = sample
    }

    fun timeline(interval: Float): FloatArray {
        val times = FloatArray(count + 1)
        for (i in 0 until count) {
            times[i + 1] = times[i] + ceil(max(durations[i], 1) / interval) * interval
        }
        return times
    }

    fun decode(index: Int): Bitmap? {
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inScaled = false
                inMutable = true
                inBitmap = buffers[next]
            }
        val frame =
            try {
                BitmapFactory.decodeResource(resources, ids[index], options)
            } catch (e: IllegalArgumentException) {
                options.inBitmap = null
                BitmapFactory.decodeResource(resources, ids[index], options)
            } ?: return null
        buffers[next] = frame
        next = (next + 1) % buffers.size
        return frame
    }
}

internal suspend fun playUdfpsFrames(
    frames: UdfpsFrames,
    refreshRate: Float,
    onFrame: (ImageBitmap) -> Unit,
) {
    val times = frames.timeline(1000f / max(refreshRate, 1f))
    val length = times.last()
    val start = SystemClock.uptimeMillis()
    var shown = -1L
    while (true) {
        val elapsed = SystemClock.uptimeMillis() - start
        val loop = (elapsed / length).toLong()
        val position = elapsed - loop * length
        var index = 0
        while (index + 1 < frames.count && times[index + 1] <= position) index++
        val sequence = loop * frames.count + index
        if (sequence != shown) {
            shown = sequence
            withContext(Dispatchers.IO) { frames.decode(index) }?.let { onFrame(it.asImageBitmap()) }
        }
        val next = start + (loop * length + times[index + 1]).toLong()
        delay(max(next - SystemClock.uptimeMillis(), 1L))
    }
}

@Composable
fun UdfpsPreview(
    packageName: String,
    isAnimation: Boolean,
    isInstalled: Boolean,
    previewUrl: String?,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val size = with(LocalDensity.current) { (if (animate) 192.dp else 120.dp).roundToPx() }
    val fromCatalog = !isInstalled || (isAnimation && !animate && previewUrl != null)
    var image by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    var unavailable by remember(packageName) { mutableStateOf(false) }

    LaunchedEffect(packageName, fromCatalog, animate, size, lifecycleOwner) {
        image = null
        unavailable = false
        if (fromCatalog) return@LaunchedEffect
        if (!isAnimation) {
            image =
                withContext(Dispatchers.IO) {
                        runCatching { loadUdfpsIcon(context, packageName, size) }.getOrNull()
                    }
                    ?.asImageBitmap()
            unavailable = image == null
            return@LaunchedEffect
        }
        val frames =
            withContext(Dispatchers.IO) {
                runCatching { loadUdfpsFrames(context, packageName, size) }.getOrNull()
            }
        if (frames == null) {
            unavailable = true
        } else if (!animate) {
            image =
                withContext(Dispatchers.IO) { frames.decode(frames.count / 2) }?.asImageBitmap()
            unavailable = image == null
        } else {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                playUdfpsFrames(frames, context.display.refreshRate) { image = it }
            }
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxHeight()
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                .clip(CircleShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val current = image
            val showCatalog = fromCatalog || unavailable
            if (current != null) {
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else if (showCatalog && previewUrl != null) {
                AsyncNetworkImage(
                    url = previewUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    loadingColor = Color.Black,
                    errorContent = { UdfpsPlaceholder() },
                )
            } else if (showCatalog) {
                UdfpsPlaceholder()
            }
        }
    }
}

@Composable
private fun UdfpsPlaceholder() {
    Icon(
        Icons.Default.Fingerprint,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.fillMaxSize(0.6f),
    )
}

private fun loadUdfpsIcon(context: Context, packageName: String, size: Int): Bitmap? {
    val resources = context.packageManager.getResourcesForApplication(packageName)
    val id = resources.getIdentifier("udfps_icon", "drawable", packageName)
    if (id == 0) return null
    val drawable = resources.getDrawable(id, null)
    val width = drawable.intrinsicWidth
    val height = drawable.intrinsicHeight
    if (width <= 0 || height <= 0) return drawable.toBitmap(size, size)
    val scale = size.toFloat() / max(width, height)
    return drawable.toBitmap(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
    )
}

internal fun loadUdfpsFrames(context: Context, packageName: String, size: Int): UdfpsFrames? {
    val resources = context.packageManager.getResourcesForApplication(packageName)
    val id = resources.getIdentifier("udfps_animation", "drawable", packageName)
    if (id == 0) return null
    val ids = mutableListOf<Int>()
    val durations = mutableListOf<Int>()
    resources.getXml(id).use { parser ->
        var type = parser.next()
        while (type != XmlPullParser.END_DOCUMENT) {
            if (type == XmlPullParser.START_TAG && parser.name == "item") {
                val frame = parser.getAttributeResourceValue(ANDROID_NS, "drawable", 0)
                if (frame != 0) {
                    ids += frame
                    durations += parser.getAttributeIntValue(ANDROID_NS, "duration", 0)
                }
            }
            type = parser.next()
        }
    }
    return if (ids.isEmpty()) null else UdfpsFrames(resources, ids, durations, size)
}
