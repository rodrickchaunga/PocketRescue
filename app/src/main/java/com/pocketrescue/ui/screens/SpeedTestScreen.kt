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
    var runTrigger by remember { mutableStateOf(0) }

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
                Button(onClick = { runTrigger++ }) { Text("Run Again") }
            }
            errorMessage != null -> {
                Text(errorMessage ?: "", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { runTrigger++ }) { Text("Retry") }
            }
        }
    }

    LaunchedEffect(runTrigger) {
        runTest()
    }
}
