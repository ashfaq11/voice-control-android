package com.voicecontrol.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Screen() } }
    }
}

private val COMMANDS = listOf(
    "System" to "go home · back · recent apps · notifications · quick settings · lock phone · take screenshot",
    "Gestures" to "scroll down / up · swipe left / right · zoom in / out · tap center · long press",
    "Screen" to "click <text on screen> · type <words> · open <app name>",
    "Device" to "volume up / down · mute · unmute · flashlight on / off · call <number> · wifi · bluetooth",
)

@Composable
private fun Screen() {
    val ctx = LocalContext.current
    val listening by VoiceState.listening.collectAsStateWithLifecycle()
    val heard by VoiceState.heard.collectAsStateWithLifecycle()
    val result by VoiceState.result.collectAsStateWithLifecycle()
    var micOk by remember { mutableStateOf(hasMic(ctx)) }
    var a11yOk by remember { mutableStateOf(accessibilityEnabled(ctx)) }

    // Settings are changed outside the app, so re-check whenever we come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        micOk = hasMic(ctx)
        a11yOk = accessibilityEnabled(ctx)
    }

    val askPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { micOk = hasMic(ctx) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Voice Control", style = MaterialTheme.typography.headlineMedium)

        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. Microphone", style = MaterialTheme.typography.titleMedium)
            if (micOk) Text("Allowed") else Button(onClick = {
                askPermissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
            }) { Text("Allow microphone") }

            Text("2. Control the phone", style = MaterialTheme.typography.titleMedium)
            if (a11yOk) Text("Accessibility service is on") else {
                Text("Android needs you to switch this on once: find Voice Control and turn it on.")
                Button(onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("Open accessibility settings") }
            }
        } }

        Card { Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Switch(checked = listening, enabled = micOk, onCheckedChange = { on ->
                val i = Intent(ctx, VoiceListenerService::class.java)
                if (on) ContextCompat.startForegroundService(ctx, i)
                else ctx.startService(i.setAction(VoiceListenerService.ACTION_STOP))
            })
            Text(if (listening) "Listening for commands" else "Tap to start listening")
        } }

        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Heard: ${heard.ifEmpty { "-" }}")
            Text("Result: ${result.ifEmpty { "-" }}")
        } }

        Text("Say", style = MaterialTheme.typography.titleMedium)
        COMMANDS.forEach { (title, body) ->
            Card { Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body)
            } }
        }
        OutlinedButton(onClick = {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }) { Text("Accessibility settings") }
    }
}

private fun hasMic(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private fun accessibilityEnabled(ctx: Context): Boolean {
    val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    return am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == ctx.packageName }
}
