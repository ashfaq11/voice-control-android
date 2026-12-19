package com.voicecontrol.app

/** Turns a spoken phrase into a [Command], or null when it is not a known command. */
object CommandParser {

    fun parse(spoken: String): Command? {
        val t = spoken.lowercase().trim().replace(Regex("[.,!?]"), "")
            .removePrefix("please ").removePrefix("hey phone ").trim()
        if (t.isEmpty()) return null

        exact(t)?.let { return it }

        prefixed(t, "open ", "launch ", "start ")?.let { return Command.OpenApp(it) }
        prefixed(t, "type ", "write ", "enter text ")?.let { return Command.TypeText(it) }
        // Recognizers often hear "tap" as "tab"/"top" and "click" as "quick"/"clique".
        prefixed(
            t, "click on ", "click ", "tap on ", "tap ", "tab ", "tep ", "quick ", "clique ",
            "press ", "select ", "choose ", "play ",
        )?.let {
            val label = it.removePrefix("the ").trim()
            return if (label in CENTER_WORDS) Command.TapCenter else Command.Tap(label)
        }
        if (t.startsWith("call ") || t.startsWith("dial ")) {
            val digits = t.substringAfter(' ').filter { it.isDigit() }
            return Command.Dial(digits.ifEmpty { null })
        }

        return null
    }

    private fun exact(t: String): Command? {
        return when (t) {
            "home", "go home", "home screen" -> Command.Home
            "back", "go back" -> Command.Back
            "recent", "recents", "recent apps", "show recent apps", "overview" -> Command.Recents
            "notifications", "open notifications", "show notifications" -> Command.Notifications
            "quick settings", "open quick settings", "settings panel" -> Command.QuickSettings
            "lock", "lock phone", "lock screen", "lock the phone" -> Command.LockScreen
            "screenshot", "take screenshot", "take a screenshot" -> Command.Screenshot
            "scroll down", "down", "page down" -> Command.ScrollDown
            "scroll up", "up", "page up" -> Command.ScrollUp
            "swipe left", "next", "next page" -> Command.SwipeLeft
            "swipe right", "previous", "previous page" -> Command.SwipeRight
            "zoom in" -> Command.ZoomIn
            "zoom out" -> Command.ZoomOut
            "long press", "long press center" -> Command.LongPressCenter
            "read screen", "what is on screen", "what's on screen", "what is on the screen" -> Command.ReadScreen
            "volume up", "louder", "increase volume" -> Command.VolumeUp
            "volume down", "quieter", "decrease volume" -> Command.VolumeDown
            "mute", "silent" -> Command.Mute
            "unmute" -> Command.Unmute
            "flashlight on", "torch on", "turn on flashlight", "turn on torch" -> Command.Flashlight(true)
            "flashlight off", "torch off", "turn off flashlight", "turn off torch" -> Command.Flashlight(false)
            "wifi", "wi-fi", "wi fi", "open wifi" -> Command.OpenWifiPanel
            "bluetooth", "open bluetooth" -> Command.OpenBluetoothSettings
            "dialer", "open dialer" -> Command.Dial(null)
            else -> null
        }
    }

    private val CENTER_WORDS = setOf("center", "centre", "screen", "here")

    private fun prefixed(t: String, vararg prefixes: String): String? {
        for (p in prefixes) {
            if (t.startsWith(p)) return t.removePrefix(p).trim().ifEmpty { null }
        }
        return null
    }
}
