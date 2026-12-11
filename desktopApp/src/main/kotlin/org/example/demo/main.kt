package org.example.demo

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.io.path.Path
import kotlin.io.path.readText

fun readConfigFile(filePath: String): String {
    val path = Path(filePath)

    return path.readText()
}

// Main.kt
fun main() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val configPathStr = System.getProperty("oasis.config.path") ?: "./config.json"
    val config = Json.decodeFromString<Config>(readConfigFile(configPathStr))

    val accounts = mapOf("Default" to Account(config, appScope))
    val appState = AppState(accounts, appScope) {
        UUID.randomUUID().toString()
    }

    // Kick off network connections off the UI thread
    appScope.launch {
        for ((_, account) in accounts) {
            account.connect()
        }
    }

    application {
        Window(onCloseRequest = ::exitApplication, title = "Oasis") {
            App(appState)
        }
    }
}