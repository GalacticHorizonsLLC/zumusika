/*
 * Copyright Automattic / Pocket Casts (https://github.com/Automattic/pocket-casts-android)
 * Licensed under the Mozilla Public License Version 2.0 (MPL-2.0).
 * Adapted for Zunedroid (2026).
 */
package com.galactichorizons.zumusika.podcasts.playback

import android.os.SystemClock
import android.view.KeyEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class MediaEvent {
    SingleTap,
    DoubleTap,
    TripleTap
}

/**
 * Ported from Pocket Casts' MediaEventQueue + MediaButtonEventHandler.
 *
 * CRITICAL reliability fix for paused earbud resume:
 * While playing, toggle keys wait in a short window so double/triple taps work.
 * While PAUSED, the phone may re-enter Doze during that window — and a toggle tap
 * can only mean PLAY — so [onImmediatePlay] executes IMMEDIATELY on the caller's stack!
 */
class MediaEventQueue(
    private val scopeProvider: () -> CoroutineScope,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime
) {
    private var singleTapJob: SingleTapJob? = null
    private var multiTapWindowEndsAt = Long.MIN_VALUE
    private val stateMutex = Mutex()
    private val scope: CoroutineScope get() = scopeProvider()

    private val isMultiTapWindowOpen get() = elapsedRealtime() <= multiTapWindowEndsAt

    suspend fun consumeEvent(
        event: MediaEvent,
        onImmediateSingleTap: (() -> Boolean)? = null
    ): MediaEvent? = when (event) {
        MediaEvent.SingleTap -> handleSingleTapEvent(onImmediateSingleTap)
        MediaEvent.DoubleTap, MediaEvent.TripleTap -> handleMultiTapEvent(event)
    }

    private suspend fun handleSingleTapEvent(onImmediateSingleTap: (() -> Boolean)?): MediaEvent? {
        val newSingleTapJob = stateMutex.withLock {
            val currentSingleTapJob = singleTapJob
            when {
                isMultiTapWindowOpen -> null
                currentSingleTapJob?.isActive == true -> {
                    currentSingleTapJob.incrementTaps()
                    null
                }
                else -> SingleTapJob(scope).also { singleTapJob = it }
            }
        } ?: return null

        val immediateTapHandled = try {
            onImmediateSingleTap?.invoke() == true
        } catch (e: Exception) {
            withContext(NonCancellable) {
                stateMutex.withLock {
                    if (singleTapJob === newSingleTapJob) {
                        singleTapJob = null
                        newSingleTapJob.cancel()
                    }
                }
            }
            throw e
        }
        newSingleTapJob.await()
        return stateMutex.withLock {
            newSingleTapJob.event().takeUnless {
                it == MediaEvent.SingleTap && immediateTapHandled
            }
        }
    }

    private suspend fun handleMultiTapEvent(event: MediaEvent): MediaEvent = stateMutex.withLock {
        multiTapWindowEndsAt = elapsedRealtime() + MULTI_TAP_WINDOW_MS
        event
    }

    private class SingleTapJob(scope: CoroutineScope) {
        private var counter = 1
        private val job = scope.launch { delay(SINGLE_TAP_WINDOW_MS) }
        val isActive get() = job.isActive
        suspend fun await() = job.join()
        fun cancel() = job.cancel()
        fun incrementTaps() { counter++ }
        fun event() = when (counter) {
            1 -> MediaEvent.SingleTap
            2 -> MediaEvent.DoubleTap
            else -> MediaEvent.TripleTap
        }
    }

    private companion object {
        const val MULTI_TAP_WINDOW_MS = 250L
        const val SINGLE_TAP_WINDOW_MS = 500L
    }
}

class MediaButtonEventHandler(
    private val scopeProvider: () -> CoroutineScope,
    private val onImmediatePlay: () -> Unit,
    private val onMediaEvent: (MediaEvent) -> Unit,
    private val isPlaying: () -> Boolean,
    private val onError: (Exception) -> Unit = {}
) {
    private val mediaEventQueue = MediaEventQueue(scopeProvider)
    private val scope: CoroutineScope get() = scopeProvider()

    fun handle(keyEvent: KeyEvent): Boolean {
        if (keyEvent.action != KeyEvent.ACTION_DOWN) return false

        val inputEvent = when (keyEvent.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> MediaEvent.SingleTap
            KeyEvent.KEYCODE_MEDIA_NEXT -> MediaEvent.DoubleTap
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MediaEvent.TripleTap
            else -> null
        } ?: return false

        val resolvesToImmediatePlay = when (keyEvent.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> true
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> !isPlaying()
            else -> false
        }
        val immediateHandler = if (resolvesToImmediatePlay) ::handleImmediatePlay else null

        dispatch {
            mediaEventQueue.consumeEvent(
                event = inputEvent,
                onImmediateSingleTap = immediateHandler
            )
        }
        return true
    }

    private fun dispatch(resolveEvent: suspend () -> MediaEvent?) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                coroutineContext.ensureActive()
                val outputEvent = resolveEvent()
                if (outputEvent != null) {
                    onMediaEvent(outputEvent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    private fun handleImmediatePlay(): Boolean {
        return try {
            onImmediatePlay()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e)
            false
        }
    }
}
