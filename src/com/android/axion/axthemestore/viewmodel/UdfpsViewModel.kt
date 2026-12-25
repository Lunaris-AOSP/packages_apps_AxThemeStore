/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.axion.axthemestore.viewmodel

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.axion.axthemestore.R
import com.android.axion.axthemestore.udfps.UdfpsConfig
import com.android.axion.axthemestore.udfps.UdfpsSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UdfpsUiState(
    val config: UdfpsConfig = UdfpsConfig(),
    val sensorRadius: Int? = null,
    val savingImage: Boolean = false,
    @StringRes val message: Int? = null,
)

class UdfpsViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = UdfpsSettings(application)
    private val _state = MutableStateFlow(UdfpsUiState())
    val state = _state.asStateFlow()

    private val settingsDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var refreshJob: Job? = null

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = refresh()
        }

    init {
        val uris =
            listOf(
                    Settings.System.UDFPS_ICON_TYPE,
                    Settings.System.UDFPS_CUSTOM_FP_ICON_PATH,
                    Settings.System.UDFPS_ICON_AOD,
                    Settings.System.UDFPS_ANIM_ENABLED,
                    Settings.System.UDFPS_ANIM_SIZE,
                    Settings.System.UDFPS_ANIM_OFFSET,
                )
                .map(Settings.System::getUriFor) +
                Settings.Secure.getUriFor(Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES)
        uris.forEach { application.contentResolver.registerContentObserver(it, false, observer) }
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob =
            viewModelScope.launch {
                try {
                    val (config, radius) =
                        withContext(settingsDispatcher) {
                            settings.load() to settings.sensorRadius()
                        }
                    _state.update { it.copy(config = config, sensorRadius = radius) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Could not read UDFPS settings", e)
                }
            }
    }

    fun setAnimationEnabled(enabled: Boolean) {
        _state.update { it.copy(config = it.config.copy(animationEnabled = enabled)) }
        write { settings.setAnimationEnabled(enabled) }
    }

    fun setAnimationSize(value: Int) {
        _state.update { it.copy(config = it.config.copy(animationSize = value)) }
        write { settings.setAnimationSize(value) }
    }

    fun setAnimationOffset(value: Int) {
        _state.update { it.copy(config = it.config.copy(animationOffset = value)) }
        write { settings.setAnimationOffset(value) }
    }

    fun resetAnimation() {
        val size = UdfpsSettings.DEFAULT_SIZE
        val offset = UdfpsSettings.DEFAULT_OFFSET
        _state.update {
            it.copy(config = it.config.copy(animationSize = size, animationOffset = offset))
        }
        write {
            settings.setAnimationSize(size)
            settings.setAnimationOffset(offset)
        }
    }

    fun setShowIconOnAod(show: Boolean) {
        _state.update { it.copy(config = it.config.copy(showIconOnAod = show)) }
        write { settings.setShowIconOnAod(show) }
    }

    fun removeCustomImage() = write { settings.removeCustomImage() }

    fun setCustomImage(uri: Uri) {
        if (_state.value.savingImage) return
        viewModelScope.launch {
            _state.update { it.copy(savingImage = true) }
            val message =
                try {
                    withContext(settingsDispatcher) { settings.setCustomImage(uri) }
                    R.string.udfps_image_applied
                } catch (e: CancellationException) {
                    throw e
                } catch (e: UdfpsSettings.ImageTooLargeException) {
                    R.string.udfps_image_too_large
                } catch (e: Exception) {
                    Log.e(TAG, "Could not apply the UDFPS image", e)
                    R.string.udfps_image_failed
                }
            _state.update { it.copy(savingImage = false, message = message) }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun write(block: () -> Unit) {
        refreshJob?.cancel()
        viewModelScope.launch {
            try {
                withContext(settingsDispatcher) { block() }
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not save UDFPS settings", e)
                _state.update { it.copy(message = R.string.udfps_save_failed) }
                refresh()
            }
        }
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
    }

    private companion object {
        const val TAG = "UdfpsViewModel"
    }
}
