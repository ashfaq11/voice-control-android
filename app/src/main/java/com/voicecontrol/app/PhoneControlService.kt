package com.voicecontrol.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The part that actually drives the phone: system buttons, gestures, tapping
 * by on-screen text, typing, and launching apps. Android only lets an
 * accessibility service do this, and the user must switch it on in Settings.
 */
class PhoneControlService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
        VoiceState.setAccessibilityOn(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        VoiceState.setAccessibilityOn(false)
        return super.onUnbind(intent)
    }

    private val w get() = resources.displayMetrics.widthPixels.toFloat()
    private val h get() = resources.displayMetrics.heightPixels.toFloat()

    /** Runs one command. Returns a short message for the screen. */
    fun run(cmd: Command): String = when (cmd) {
        Command.Home -> global(GLOBAL_ACTION_HOME, "Home")
        Command.Back -> global(GLOBAL_ACTION_BACK, "Back")
        Command.Recents -> global(GLOBAL_ACTION_RECENTS, "Recent apps")
        Command.Notifications -> global(GLOBAL_ACTION_NOTIFICATIONS, "Notifications")
        Command.QuickSettings -> global(GLOBAL_ACTION_QUICK_SETTINGS, "Quick settings")
        Command.LockScreen -> global(GLOBAL_ACTION_LOCK_SCREEN, "Locked")
        Command.Screenshot -> global(GLOBAL_ACTION_TAKE_SCREENSHOT, "Screenshot")
        // Content moves up when you scroll down, so the finger goes bottom to top.
        Command.ScrollDown -> swipe(w / 2, h * 0.7f, w / 2, h * 0.3f, "Scrolled down")
        Command.ScrollUp -> swipe(w / 2, h * 0.3f, w / 2, h * 0.7f, "Scrolled up")
        Command.SwipeLeft -> swipe(w * 0.8f, h / 2, w * 0.2f, h / 2, "Swiped left")
        Command.SwipeRight -> swipe(w * 0.2f, h / 2, w * 0.8f, h / 2, "Swiped right")
        Command.ZoomIn -> pinch(zoomIn = true)
        Command.ZoomOut -> pinch(zoomIn = false)
        Command.ReadScreen -> readScreen()
        Command.TapCenter -> tapAt(w / 2, h / 2, 50, "Tapped")
        Command.LongPressCenter -> tapAt(w / 2, h / 2, 800, "Long pressed")
        is Command.Tap -> tapLabel(cmd.label)
        is Command.OpenApp -> openApp(cmd.name)
        is Command.TypeText -> typeText(cmd.text)
        else -> "Not handled here"
    }

    private fun global(action: Int, ok: String) =
        if (performGlobalAction(action)) ok else "Android refused: $ok"

    private fun stroke(path: Path, start: Long, duration: Long) =
        GestureDescription.StrokeDescription(path, start, duration)

    private fun dispatch(g: GestureDescription, ok: String): String =
        if (dispatchGesture(g, null, null)) ok else "Gesture failed"

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ok: String): String {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return dispatch(GestureDescription.Builder().addStroke(stroke(p, 0, 350)).build(), ok)
    }

    private fun tapAt(x: Float, y: Float, ms: Long, ok: String): String {
        val p = Path().apply { moveTo(x, y); lineTo(x + 1f, y + 1f) }
        return dispatch(GestureDescription.Builder().addStroke(stroke(p, 0, ms)).build(), ok)
    }

    private fun pinch(zoomIn: Boolean): String {
        val cx = w / 2
        val cy = h / 2
        val near = w * 0.08f
        val far = w * 0.30f
        val (a, b) = if (zoomIn) near to far else far to near
        val left = Path().apply { moveTo(cx - a, cy); lineTo(cx - b, cy) }
        val right = Path().apply { moveTo(cx + a, cy); lineTo(cx + b, cy) }
        val g = GestureDescription.Builder()
            .addStroke(stroke(left, 0, 400))
            .addStroke(stroke(right, 0, 400))
            .build()
        return dispatch(g, if (zoomIn) "Zoomed in" else "Zoomed out")
    }

    private fun tapLabel(label: String): String {
        val node = findByText(label)
            ?: return "Could not find \"$label\" (read ${visibleLabels().size} items). Say \"read screen\" to see them"
        // Prefer the clickable parent's box: it is the real touch target.
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) target = target.parent
        val box = Rect().also { (target ?: node).getBoundsInScreen(it) }
        val onScreen = !box.isEmpty && box.centerX() in 0..w.toInt() && box.centerY() in 0..h.toInt()
        // A real touch works in custom views (YouTube, Flutter) where ACTION_CLICK silently does nothing.
        if (onScreen && tapAt(box.exactCenterX(), box.exactCenterY(), 60, "ok") == "ok") {
            return "Tapped $label"
        }
        if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "Clicked $label"
        return "Found \"$label\" but could not press it"
    }

    private fun visibleLabels(): List<String> {
        val roots = windows.mapNotNull { it.root }.ifEmpty { listOfNotNull(rootInActiveWindow) }
        val out = mutableListOf<String>()
        for (root in roots) {
            val q = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
            while (q.isNotEmpty()) {
                val n = q.removeFirst()
                val text = (n.text ?: n.contentDescription)?.toString()?.trim()
                if (!text.isNullOrEmpty() && n.isVisibleToUser) out += text.take(40)
                for (i in 0 until n.childCount) n.getChild(i)?.let(q::add)
            }
        }
        return out
    }

    private fun readScreen(): String {
        val l = visibleLabels()
        return if (l.isEmpty()) "Screen has no readable text" else "Screen: " + l.take(12).joinToString(" | ")
    }

    private fun norm(s: CharSequence?): String =
        (s?.toString() ?: "").lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /**
     * Finds the visible node whose text or content description contains most of the spoken words.
     * Lists like YouTube's keep a video's title in the description ("Title - 3 minutes - Channel"),
     * and speech recognition often gets one word wrong, so an exact phrase match is too strict.
     */
    private fun findByText(label: String): AccessibilityNodeInfo? {
        val words = norm(label).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val roots = windows.mapNotNull { it.root }.ifEmpty { listOfNotNull(rootInActiveWindow) }
        var best: AccessibilityNodeInfo? = null
        var bestScore = 0.0
        var bestLen = Int.MAX_VALUE
        for (root in roots) {
            val q = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
            while (q.isNotEmpty()) {
                val n = q.removeFirst()
                val hay = norm("${n.text ?: ""} ${n.contentDescription ?: ""}")
                if (hay.isNotEmpty()) {
                    val hits = words.count { hay.contains(it) }
                    val score = hits.toDouble() / words.size
                    val rank = score + (if (n.isVisibleToUser) 1.0 else 0.0)
                    if (score >= 0.6 && (rank > bestScore || (rank == bestScore && hay.length < bestLen))) {
                        best = n; bestScore = rank; bestLen = hay.length
                    }
                }
                for (i in 0 until n.childCount) n.getChild(i)?.let(q::add)
            }
        }
        return best
    }

    private fun typeText(text: String): String {
        val root = rootInActiveWindow ?: return "Cannot read the screen"
        val field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return "No text box is selected"
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) "Typed" else "Could not type"
    }

    private fun openApp(name: String): String {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val best = apps.filter { it.loadLabel(pm).toString().lowercase().contains(name) }
            .minByOrNull { it.loadLabel(pm).length } ?: return "No app called \"$name\""
        val intent = pm.getLaunchIntentForPackage(best.activityInfo.packageName)
            ?: return "Cannot open \"$name\""
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Opened ${best.loadLabel(pm)}"
    }

    companion object {
        @Volatile var instance: PhoneControlService? = null
    }
}
