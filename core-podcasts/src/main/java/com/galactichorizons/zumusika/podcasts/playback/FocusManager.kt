/*
 * Copyright Automattic / Pocket Casts (https://github.com/Automattic/pocket-casts-android)
 * Licensed under the Mozilla Public License Version 2.0 (MPL-2.0).
 * Adapted for Zunedroid (2026) with clean AudioDeviceCallback unregistration and
 * rock-solid manual resume after long pauses.
 */
package com.galactichorizons.zumusika.podcasts.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.getSystemService
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

class ZuneAudioFocusManager(
    context: Context,
    private val canDuckProvider: () -> Boolean,
    private val isSpeechContentProvider: () -> Boolean,
    private val focusChangeListener: FocusChangeListener,
    private val coroutineScope: CoroutineScope,
    private val mainThreadContext: CoroutineContext
) : AudioManager.OnAudioFocusChangeListener {

    private val audioManager: AudioManager? = context.getSystemService<AudioManager>()
    private var audioFocus: Int = AUDIO_NO_FOCUS_NO_DUCK
    private var timeFocusLost: Long = 0L
    private var deviceRemovedWhileFocusLost: Boolean = false
    private var pendingDuckLossJob: Job? = null
    private var lastFocusRequest: AudioFocusRequestCompat? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            for (device in removedDevices) {
                if (!isStandardDeviceType(device)) {
                    deviceRemovedWhileFocusLost = true
                }
            }
        }
    }

    init {
        audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    val isFocused: Boolean get() = audioFocus == AUDIO_FOCUSED
    val isLostTransient: Boolean
        get() = audioFocus == AUDIO_NO_FOCUS_NO_DUCK_TRANSIENT ||
            audioFocus == AUDIO_NO_FOCUS_CAN_DUCK_TRANSIENT

    /**
     * Always attempts a fresh request if we don't hold focus — guaranteed safe even
     * after pausing for 1–30+ minutes or losing focus permanently earlier.
     */
    fun tryToGetAudioFocus(forceRefresh: Boolean = false): Boolean {
        if (audioFocus == AUDIO_FOCUSED && !forceRefresh) return true
        val am = audioManager ?: run {
            audioFocus = AUDIO_FOCUSED
            return true
        }
        val req = buildAudioFocusRequest()
        lastFocusRequest = req
        val result = AudioManagerCompat.requestAudioFocus(am, req)
        return if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            audioFocus = AUDIO_FOCUSED
            deviceRemovedWhileFocusLost = false
            true
        } else {
            focusChangeListener.onFocusRequestFailed()
            false
        }
    }

    fun giveUpAudioFocus() {
        pendingDuckLossJob?.cancel()
        pendingDuckLossJob = null
        val am = audioManager ?: run {
            audioFocus = AUDIO_NO_FOCUS_NO_DUCK
            return
        }
        val req = lastFocusRequest ?: buildAudioFocusRequest()
        AudioManagerCompat.abandonAudioFocusRequest(am, req)
        audioFocus = AUDIO_NO_FOCUS_NO_DUCK
    }

    fun release() {
        giveUpAudioFocus()
        audioManager?.unregisterAudioDeviceCallback(deviceCallback)
    }

    private fun buildAudioFocusRequest(): AudioFocusRequestCompat {
        val contentType = if (isSpeechContentProvider()) {
            AudioAttributesCompat.CONTENT_TYPE_SPEECH
        } else {
            AudioAttributesCompat.CONTENT_TYPE_MUSIC
        }
        val attributes = AudioAttributesCompat.Builder()
            .setContentType(contentType)
            .setUsage(AudioAttributesCompat.USAGE_MEDIA)
            .build()
        return AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
            .setWillPauseWhenDucked(isSpeechContentProvider())
            .setOnAudioFocusChangeListener(this)
            .setAudioAttributes(attributes)
            .build()
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE -> {
                pendingDuckLossJob?.cancel()
                pendingDuckLossJob = null
                val shouldResume = (isLostTransient || System.currentTimeMillis() < timeFocusLost + 120_000L) &&
                    !deviceRemovedWhileFocusLost
                audioFocus = AUDIO_FOCUSED
                focusChangeListener.onFocusGain(shouldResume)
            }

            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val prev = audioFocus
                audioFocus = when {
                    focusChange == AudioManager.AUDIOFOCUS_LOSS -> AUDIO_NO_FOCUS_NO_DUCK
                    prev == AUDIO_FOCUSED && focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> AUDIO_NO_FOCUS_NO_DUCK_TRANSIENT
                    prev == AUDIO_FOCUSED && focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> AUDIO_NO_FOCUS_CAN_DUCK_TRANSIENT
                    else -> audioFocus
                }
                timeFocusLost = System.currentTimeMillis()
                deviceRemovedWhileFocusLost = false

                if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK && prev == AUDIO_FOCUSED) {
                    pendingDuckLossJob?.cancel()
                    pendingDuckLossJob = coroutineScope.launch(mainThreadContext) {
                        delay(DUCK_LOSS_DELAY_MS)
                        focusChangeListener.onFocusLoss(
                            shouldDuck = canDuckProvider(),
                            transientLoss = isLostTransient
                        )
                    }
                } else {
                    focusChangeListener.onFocusLoss(
                        shouldDuck = false,
                        transientLoss = isLostTransient
                    )
                }
            }
        }
    }

    private fun isStandardDeviceType(device: AudioDeviceInfo): Boolean =
        device.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ||
            device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC ||
            device.type == AudioDeviceInfo.TYPE_TELEPHONY

    interface FocusChangeListener {
        fun onFocusGain(shouldResume: Boolean)
        fun onFocusLoss(shouldDuck: Boolean, transientLoss: Boolean)
        fun onFocusRequestFailed()
    }

    companion object {
        private const val AUDIO_NO_FOCUS_NO_DUCK = 0
        private const val AUDIO_NO_FOCUS_NO_DUCK_TRANSIENT = 1
        private const val AUDIO_NO_FOCUS_CAN_DUCK_TRANSIENT = 2
        private const val AUDIO_FOCUSED = 3
        private const val DUCK_LOSS_DELAY_MS = 200L
    }
}
