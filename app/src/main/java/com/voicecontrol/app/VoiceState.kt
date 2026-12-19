package com.voicecontrol.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the screen shows: whether we are listening, what was heard, what happened. */
object VoiceState {
    private val _listening = MutableStateFlow(false)
    private val _heard = MutableStateFlow("")
    private val _result = MutableStateFlow("")
    private val _accessibilityOn = MutableStateFlow(false)

    val listening: StateFlow<Boolean> = _listening
    val heard: StateFlow<String> = _heard
    val result: StateFlow<String> = _result
    val accessibilityOn: StateFlow<Boolean> = _accessibilityOn

    fun setListening(v: Boolean) { _listening.value = v }
    fun setHeard(v: String) { _heard.value = v }
    fun setResult(v: String) { _result.value = v }
    fun setAccessibilityOn(v: Boolean) { _accessibilityOn.value = v }
}
