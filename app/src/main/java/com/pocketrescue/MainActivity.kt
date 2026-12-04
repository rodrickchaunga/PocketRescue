package com.pocketrescue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.jahnen.libaums.core.UsbMassStorageDevice
import com.pocketrescue.ui.screens.BadSectorScanScreen
import com.pocketrescue.ui.screens.DriveInfoScreen
import com.pocketrescue.ui.screens.FakeCapacityScreen
import com.pocketrescue.ui.screens.HomeScreen
import com.pocketrescue.ui.screens.SpeedTestScreen
import com.pocketrescue.ui.screens.UsbDebugScreen
import com.pocketrescue.ui.theme.PocketRescueTheme
import com.pocketrescue.usb.DriveInfo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLogger.install(this)

        setContent {
            PocketRescueTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var connectedDrive by remember {
                        mutableStateOf<Pair<UsbMassStorageDevice, DriveInfo>?>(null)
                    }
                    var screen by remember { mutableStateOf("home") }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            when (screen) {
                                "debug" -> UsbDebugScreen()
                                "crash" -> {
                                    val crashText = CrashLogger.readLastCrash(this@MainActivity)
                                        ?: "No crash log found yet."
                                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                        Text(crashText)
                                    }
                                }
                                "speedtest" -> {
                                    connectedDrive?.let { (device, _) ->
                                        SpeedTestScreen(device = device)
                                    }
                                }
                                "badsector" -> {
                                    connectedDrive?.let { (device, _) ->
                                        BadSectorScanScreen(device = device)
                                    }
                                }
                                "fakecapacity" -> {
                                    connectedDrive?.let { (device, _) ->
                                        FakeCapacityScreen(device = device)
                                    }
                                }
                                else -> {
                                    val drive = connectedDrive
                                    if (drive != null) {
                                        DriveInfoScreen(
                                            info = drive.second,
                                            onRunSpeedTest = { screen = "speedtest" }
                                        )
                                    } else {
                                        HomeScreen(onDriveReady = { device, info ->
                                            connectedDrive = device to info
                                        })
                                    }
                                }
                            }
                        }
                        Row {
                            TextButton(onClick = {
                                screen = if (screen == "debug") "home" else "debug"
                            }) {
                                Text(if (screen == "debug") "Back" else "Raw USB Debug")
                            }
                            TextButton(onClick = {
                                screen = if (screen == "crash") "home" else "crash"
                            }) {
                                Text(if (screen == "crash") "Back" else "View Last Crash")
                            }
                            if (connectedDrive != null && screen != "debug" && screen != "crash") {
                                TextButton(onClick = {
                                    screen = if (screen == "badsector") "home" else "badsector"
                                }) {
                                    Text(if (screen == "badsector") "Back" else "Bad Sector Scan")
                                }
                                TextButton(onClick = {
                                    screen = if (screen == "fakecapacity") "home" else "fakecapacity"
                                }) {
                                    Text(if (screen == "fakecapacity") "Back" else "Fake Capacity Test")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
