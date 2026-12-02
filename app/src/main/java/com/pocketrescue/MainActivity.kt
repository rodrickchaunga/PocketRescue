package com.pocketrescue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.github.mjdev.libaums.UsbMassStorageDevice
import com.pocketrescue.ui.screens.DriveInfoScreen
import com.pocketrescue.ui.screens.HomeScreen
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

                    val drive = connectedDrive
                    if (drive == null) {
                        HomeScreen(onDriveReady = { device, info ->
                            connectedDrive = device to info
                        })
                    } else {
                        DriveInfoScreen(info = drive.second)
                    }
                }
            }
        }
    }
}
