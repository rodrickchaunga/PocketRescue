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
import com.pocketrescue.usb.FakeCapacityResult
import com.pocketrescue.usb.FakeCapacityTest

@Composable
fun FakeCapacityScreen(device: UsbMassStorageDevice) {
    var result by remember { mutableStateOf<FakeCapacityResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var progressGb by remember { mutableStateOf(0.0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var runTrigger by remember { mutableStateOf(0) }

    suspend fun runTest() {
        isRunning = true
        errorMessage = null
        result = null
        progressGb = 0.0
        try {
            val fs = device.partitions.first().fileSystem
            val rootDir = fs.rootDirectory
            val testResult = withContext(Dispatchers.IO) {
                FakeCapacityTest.run(rootDir, fs) { gb -> progressGb = gb }
            }
            result = testResult
        } catch (e: Throwable) {
            errorMessage = "Test failed: ${e.javaClass.simpleName} - ${e.message}"
        } finally {
            isRunning = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Fake Capacity Test", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        when {
            isRunning -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text("Verified so far: ${"%.2f".format(progressGb)} GB")
                Spacer(Modifier.height(4.dp))
                Text(
                    "This writes and verifies test data across your free space. " +
                    "Don't unplug the drive until this finishes.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            result != null -> {
                val r = result!!
                Text("Reported capacity: ${r.reportedCapacityGb} GB")
                Text("Verified real capacity: ${r.verifiedRealGb} GB")
                Spacer(Modifier.height(8.dp))
                Text(
                    if (r.isFake) "⚠️ Likely FAKE CAPACITY drive" else "✅ Capacity looks genuine",
                    style = MaterialTheme.typography.titleMedium
                )
                r.failedAtGb?.let {
                    Spacer(Modifier.height(4.dp))
                    Text("Data integrity failed at approximately $it GB")
                }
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
