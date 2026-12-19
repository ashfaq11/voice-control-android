package com.voicecontrol.app

/** Everything the app can do when you speak. */
sealed interface Command {
    data object Home : Command
    data object Back : Command
    data object Recents : Command
    data object Notifications : Command
    data object QuickSettings : Command
    data object LockScreen : Command
    data object Screenshot : Command
    data object ScrollDown : Command
    data object ScrollUp : Command
    data object SwipeLeft : Command
    data object SwipeRight : Command
    data object ZoomIn : Command
    data object ZoomOut : Command
    data object ReadScreen : Command
    data object TapCenter : Command
    data object LongPressCenter : Command
    data class Tap(val label: String) : Command
    data class OpenApp(val name: String) : Command
    data class TypeText(val text: String) : Command
    data object VolumeUp : Command
    data object VolumeDown : Command
    data object Mute : Command
    data object Unmute : Command
    data class Flashlight(val on: Boolean) : Command
    data class Dial(val number: String?) : Command
    data object OpenWifiPanel : Command
    data object OpenBluetoothSettings : Command
}
