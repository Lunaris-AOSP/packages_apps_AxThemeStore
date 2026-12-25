/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.axion.axthemestore.udfps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Shader
import android.hardware.fingerprint.FingerprintManager
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import java.io.File
import java.io.IOException
import org.json.JSONObject

data class UdfpsConfig(
    val iconPackage: String? = null,
    val animationPackage: String? = null,
    val customImagePath: String? = null,
    val showIconOnAod: Boolean = false,
    val animationEnabled: Boolean = true,
    val animationSize: Int = UdfpsSettings.DEFAULT_SIZE,
    val animationOffset: Int = UdfpsSettings.DEFAULT_OFFSET,
) {
    val hasCustomIcon: Boolean
        get() = customImagePath != null || iconPackage != null
}

class UdfpsSettings(private val context: Context) {
    private val resolver = context.contentResolver

    fun sensorRadius(): Int? =
        context
            .getSystemService(FingerprintManager::class.java)
            ?.sensorPropertiesInternal
            ?.firstOrNull { it.isAnyUdfpsType }
            ?.location
            ?.sensorRadius

    fun load(): UdfpsConfig {
        val overlays =
            Settings.Secure.getString(
                    resolver,
                    Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                )
                ?.let { runCatching { JSONObject(it) }.getOrNull() }
        val custom =
            Settings.System.getString(resolver, Settings.System.UDFPS_CUSTOM_FP_ICON_PATH)
                ?.takeIf {
                    it.isNotEmpty() && getInt(Settings.System.UDFPS_ICON_TYPE, 0) == TYPE_CUSTOM
                }
        return UdfpsConfig(
            iconPackage = overlays?.optString(CATEGORY_ICON)?.ifEmpty { null },
            animationPackage = overlays?.optString(CATEGORY_ANIMATION)?.ifEmpty { null },
            customImagePath = custom,
            showIconOnAod = getInt(Settings.System.UDFPS_ICON_AOD, 0) != 0,
            animationEnabled = getInt(Settings.System.UDFPS_ANIM_ENABLED, 1) != 0,
            animationSize =
                getInt(Settings.System.UDFPS_ANIM_SIZE, DEFAULT_SIZE).coerceIn(SIZE_RANGE),
            animationOffset =
                getInt(Settings.System.UDFPS_ANIM_OFFSET, DEFAULT_OFFSET).coerceIn(OFFSET_RANGE),
        )
    }

    fun setAnimationEnabled(enabled: Boolean) {
        Settings.System.putInt(resolver, Settings.System.UDFPS_ANIM_ENABLED, if (enabled) 1 else 0)
    }

    fun setAnimationSize(value: Int) {
        Settings.System.putInt(resolver, Settings.System.UDFPS_ANIM_SIZE, value)
    }

    fun setAnimationOffset(value: Int) {
        Settings.System.putInt(resolver, Settings.System.UDFPS_ANIM_OFFSET, value)
    }

    fun setShowIconOnAod(show: Boolean) {
        Settings.System.putInt(resolver, Settings.System.UDFPS_ICON_AOD, if (show) 1 else 0)
    }

    fun setCustomImage(uri: Uri) {
        var animated = false
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _
                ->
                animated = info.isAnimated
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val shortest = minOf(info.size.width, info.size.height)
                if (shortest > IMAGE_SIZE) {
                    val scale = IMAGE_SIZE.toFloat() / shortest
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(IMAGE_SIZE),
                        (info.size.height * scale).toInt().coerceAtLeast(IMAGE_SIZE),
                    )
                }
            }
        if (!IMAGE_DIR.isDirectory && !IMAGE_DIR.mkdirs()) throw IOException("No $IMAGE_DIR")
        val extension =
            when {
                !animated -> "png"
                resolver.getType(uri)?.contains("webp") == true -> "webp"
                else -> "gif"
            }
        val file = File(IMAGE_DIR, "$IMAGE_PREFIX${System.currentTimeMillis()}.$extension")
        try {
            if (animated) copyLimited(uri, file)
            else file.outputStream().use { circle(bitmap).compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        Settings.System.putString(
            resolver,
            Settings.System.UDFPS_CUSTOM_FP_ICON_PATH,
            file.absolutePath,
        )
        Settings.System.putInt(resolver, Settings.System.UDFPS_ICON_TYPE, TYPE_CUSTOM)
        deleteImages(except = file)
    }

    fun removeCustomImage() {
        Settings.System.putInt(resolver, Settings.System.UDFPS_ICON_TYPE, TYPE_THEME)
        Settings.System.putString(resolver, Settings.System.UDFPS_CUSTOM_FP_ICON_PATH, null)
        deleteImages(except = null)
    }

    private fun copyLimited(uri: Uri, file: File) {
        val input = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        input.use {
            file.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_IMAGE_BYTES) throw ImageTooLargeException()
                    output.write(buffer, 0, read)
                }
            }
        }
    }

    private fun circle(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val square =
            Bitmap.createBitmap(
                source,
                (source.width - size) / 2,
                (source.height - size) / 2,
                size,
                size,
            )
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
        Canvas(output).drawCircle(size / 2f, size / 2f, size / 2f, paint)
        return output
    }

    private fun deleteImages(except: File?) {
        IMAGE_DIR.listFiles { file -> file.name.startsWith(IMAGE_PREFIX) && file != except }
            ?.forEach { it.delete() }
    }

    private fun getInt(name: String, default: Int) = Settings.System.getInt(resolver, name, default)

    class ImageTooLargeException : IOException()

    companion object {
        const val CATEGORY_ICON = "android.theme.customization.udfps_icon"
        const val CATEGORY_ANIMATION = "android.theme.customization.udfps_animation"

        const val DEFAULT_SIZE = 50
        const val DEFAULT_OFFSET = 0
        val SIZE_RANGE = 10..100
        val OFFSET_RANGE = -50..50

        private const val TYPE_THEME = 0
        private const val TYPE_CUSTOM = 1
        private const val IMAGE_SIZE = 400
        private const val MAX_IMAGE_BYTES = 2L * 1024 * 1024
        private const val IMAGE_PREFIX = "UDFPS_CUSTOM_ICON_"
        private val IMAGE_DIR =
            File(Environment.getExternalStorageDirectory(), "Lunaris-OS/udfps_custom_icon")
    }
}
