package com.pocketrescue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import me.jahnen.libaums.core.UsbMassStorageDevice
import com.pocketrescue.ui.screens.DriveInfoScreen
import com.pocketrescue.ui.screens.HomeScreen
import com.pocketrescue.ui.screens.UsbDebugScreen
import com.pocketrescue.ui.theme.PocketRescueTheme
import com.pocketrescue.usb.DriveInfo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PocketRescueTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var connectedDrive by remember {
                        mutableStateOf<Pair<UsbMassStorageDevice, DriveInfo>?>(null)
                    }
                    var showDebug by remember { mutableStateOf(false) }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            when {
                                showDebug -> UsbDebugScreen()
                                connectedDrive != null -> DriveInfoScreen(info = connectedDrive!!.second)
                                else -> HomeScreen(onDriveReady = { device, info ->
                                    connectedDrive = device to info
                                })
                            }
                        }
                        TextButton(onClick = { showDebug = !showDebug }) {
                            Text(if (showDebug) "Back" else "Show Raw USB Debug Info")
                        }
                    }
                }
            }
        }
    }
}
