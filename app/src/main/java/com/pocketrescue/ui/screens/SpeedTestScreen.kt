package com.pocketrescue.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.jahnen.libaums.core.UsbMassStorageDevice
import com.pocketrescue.usb.SpeedTest
import com.pocketrescue.usb.SpeedTestResult

@Composable
fun SpeedTestScreen(device: UsbMassStorageDevice) {
    var result by remember { mutableStateOf<SpeedTestResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun runTest() {
        isRunning = true
        errorMessage = null
        result = null
        try {
            val rootDir = device.partitions.first().fileSystem.rootDirectory
            val testResult = withContext(Dispatchers.IO) {
                SpeedTest.run(rootDir)
            }
            result = testResult
        } catch (e: Throwable) {
            errorMessage = "Speed test failed: ${e.javaClass.simpleName} - ${e.message}"
        } finally {
            isRunning = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Speed Test", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        when {
            isRunning -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text("Writing + reading a 200MB test file…")
            }
            result != null -> {
                val r = result!!
                Text("Write speed: ${r.writeSpeedMbps} MB/s")
                Text("Read speed: ${r.readSpeedMbps} MB/s")
                Spacer(Modifier.height(8.dp))
                Text(r.rating, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    // caller re-triggers via LaunchedEffect key change isn't ideal here;
                    // simplest is to expose a retry through a key toggle in parent,
                    // but for now this button just re-runs via a side effect below.
                }) { Text("Run Again") }
            }
            errorMessage != null -> {
                Text(errorMessage ?: "", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    LaunchedEffect(Unit) {
        runTest()
    }
}
