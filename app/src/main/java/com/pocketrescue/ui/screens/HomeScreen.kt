package com.pocketrescue.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.mjdev.libaums.UsbMassStorageDevice
import com.pocketrescue.usb.DriveInfo
import com.pocketrescue.usb.UsbDriveManager
import com.pocketrescue.usb.toDriveInfo

/**
 * Step 1 of the build order: prove OTG detection + permission flow works
 * on the real device before any module logic is written.
 *
 * Covers spec section 2 (Permission & Connection Flow) and the
 * Drive Info half of section 3.1.
 */
@Composable
fun HomeScreen(onDriveReady: (UsbMassStorageDevice, DriveInfo) -> Unit) {
    val context = LocalContext.current
    val driveManager = remember { UsbDriveManager(context) }

    var status by remember { mutableStateOf("No drive connected") }
    var isScanning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { driveManager.unregister() }
    }

    fun connect() {
        errorMessage = null
        isScanning = true
        status = "Looking for a connected drive…"

        val drives = driveManager.scanForDrives()
        if (drives.isEmpty()) {
            isScanning = false
            status = "No drive detected"
            errorMessage = "Plug in your OTG adapter + flash drive, then tap Connect again."
            return
        }

        // V1 assumption: one drive at a time. If more than one mass-storage
        // device is attached, we take the first and surface a note — a
        // multi-drive selector can be added later if it's ever needed.
        val device = drives.first()

        driveManager.requestPermission(
            device = device,
            onGranted = { massStorageDevice ->
                try {
                    val info = massStorageDevice.toDriveInfo()
                    status = "Connected: ${info.productName ?: "Unknown drive"}"
                    isScanning = false
                    onDriveReady(massStorageDevice, info)
                } catch (e: Exception) {
                    isScanning = false
                    status = "Drive connected but couldn't be read"
                    errorMessage = "The filesystem may be corrupted or unsupported (try FAT32). ${e.message}"
                }
            },
            onDenied = {
                isScanning = false
                status = "Permission denied"
                errorMessage = "Pocket Rescue needs USB permission to read the drive. Reconnect and allow access."
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Usb,
            contentDescription = null,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text("Pocket Rescue", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(status, style = MaterialTheme.typography.bodyLarge)

        errorMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(24.dp))

        if (isScanning) {
            CircularProgressIndicator()
        } else {
            Button(onClick = { connect() }) {
                Text("Connect Drive")
            }
        }
    }
}
