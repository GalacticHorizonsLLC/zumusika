package com.galactichorizons.zumusika.podcasts.repository

import android.content.Context
import android.content.SharedPreferences
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PodcastPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("zumusika_podcast_prefs", Context.MODE_PRIVATE)

    private val _skipBackSecs = MutableStateFlow(prefs.getInt(KEY_SKIP_BACK, 10))
    val skipBackSecs: StateFlow<Int> = _skipBackSecs.asStateFlow()

    private val _skipForwardSecs = MutableStateFlow(prefs.getInt(KEY_SKIP_FWD, 30))
    val skipForwardSecs: StateFlow<Int> = _skipForwardSecs.asStateFlow()

    private val _defaultSpeed = MutableStateFlow(prefs.getFloat(KEY_SPEED, 1.0f))
    val defaultSpeed: StateFlow<Float> = _defaultSpeed.asStateFlow()

    private val _defaultTrimSilence = MutableStateFlow(
        TrimSilenceMode.entries.getOrElse(prefs.getInt(KEY_TRIM, 0)) { TrimSilenceMode.OFF }
    )
    val defaultTrimSilence: StateFlow<TrimSilenceMode> = _defaultTrimSilence.asStateFlow()

    private val _volumeBoost = MutableStateFlow(prefs.getBoolean(KEY_VOLUME_BOOST, false))
    val volumeBoost: StateFlow<Boolean> = _volumeBoost.asStateFlow()

    private val _intelligentResumeRewind = MutableStateFlow(prefs.getBoolean(KEY_INTELLIGENT_RESUME, true))
    val intelligentResumeRewind: StateFlow<Boolean> = _intelligentResumeRewind.asStateFlow()

    private val _duckOnNotifications = MutableStateFlow(prefs.getBoolean(KEY_DUCK, true))
    val duckOnNotifications: StateFlow<Boolean> = _duckOnNotifications.asStateFlow()

    fun setSkipBackSecs(secs: Int) {
        val c = secs.coerceIn(5, 60)
        prefs.edit().putInt(KEY_SKIP_BACK, c).apply()
        _skipBackSecs.value = c
    }

    fun setSkipForwardSecs(secs: Int) {
        val c = secs.coerceIn(10, 120)
        prefs.edit().putInt(KEY_SKIP_FWD, c).apply()
        _skipForwardSecs.value = c
    }

    fun setDefaultSpeed(speed: Float) {
        val c = speed.coerceIn(0.5f, 3.0f)
        prefs.edit().putFloat(KEY_SPEED, c).apply()
        _defaultSpeed.value = c
    }

    fun setDefaultTrimSilence(mode: TrimSilenceMode) {
        prefs.edit().putInt(KEY_TRIM, mode.ordinal).apply()
        _defaultTrimSilence.value = mode
    }

    fun setVolumeBoost(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLUME_BOOST, enabled).apply()
        _volumeBoost.value = enabled
    }

    fun setIntelligentResumeRewind(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INTELLIGENT_RESUME, enabled).apply()
        _intelligentResumeRewind.value = enabled
    }

    fun setDuckOnNotifications(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DUCK, enabled).apply()
        _duckOnNotifications.value = enabled
    }

    companion object {
        private const val KEY_SKIP_BACK = "skip_back_secs"
        private const val KEY_SKIP_FWD = "skip_fwd_secs"
        private const val KEY_SPEED = "default_speed"
        private const val KEY_TRIM = "default_trim_silence"
        private const val KEY_VOLUME_BOOST = "volume_boost"
        private const val KEY_INTELLIGENT_RESUME = "intelligent_resume"
        private const val KEY_DUCK = "duck_notifications"
    }
}
