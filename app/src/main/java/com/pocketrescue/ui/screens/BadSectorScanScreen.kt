package com.pocketrescue.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.jahnen.libaums.core.UsbMassStorageDevice
import com.pocketrescue.usb.BadSectorScan
import com.pocketrescue.usb.BadSectorScanResult

@Composable
fun BadSectorScanScreen(device: UsbMassStorageDevice) {
    var result by remember { mutableStateOf<BadSectorScanResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var runTrigger by remember { mutableStateOf(0) }

    suspend fun runScan() {
        isRunning = true
        errorMessage = null
        result = null
        try {
                        val fs = device.partitions.first().fileSystem
            val rootDir = fs.rootDirectory
            val scanResult = withContext(Dispatchers.IO) {
                BadSectorScan.run(rootDir, fs) { msg -> progressText = msg }
            }
            result = scanResult
        } catch (e: Throwable) {
            errorMessage = "Scan failed: ${e.javaClass.simpleName} - ${e.message}"
        } finally {
            isRunning = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Bad Sector Scan", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        when {
            isRunning -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text(progressText, style = MaterialTheme.typography.bodySmall)
                }
            }
            result != null -> {
                val r = result!!
                Text("Health: ${r.healthPercent}%", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("Files scanned: ${r.filesScanned}")
                Text("Bad files found: ${r.badFiles.size}")
                Text("Free space tested: ${r.freeSpaceBytesScanned / (1024 * 1024)} MB")
                Text("Free space errors: ${r.freeSpaceErrors}")

                if (r.badFiles.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Unreadable files:", style = MaterialTheme.typography.titleSmall)
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(r.badFiles) { path ->
                            Text(path, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(onClick = { runTrigger++ }) { Text("Scan Again") }
            }
            errorMessage != null -> {
                Text(errorMessage ?: "", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { runTrigger++ }) { Text("Retry") }
            }
        }
    }

    LaunchedEffect(runTrigger) {
        runScan()
    }
}
