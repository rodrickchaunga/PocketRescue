package com.pocketrescue.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pocketrescue.usb.DriveInfo
import kotlin.math.roundToInt

@Composable
fun DriveInfoScreen(info: DriveInfo) {
    val capacityGb = info.reportedCapacityBytes / 1_000_000_000.0
    val freeGb = info.freeSpaceBytes / 1_000_000_000.0
    val usedGb = info.usedSpaceBytes / 1_000_000_000.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("Drive Info", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        InfoRow("Vendor ID", "0x${info.vendorId.toString(16)}")
        InfoRow("Product ID", "0x${info.productId.toString(16)}")
        InfoRow("Name", info.productName ?: "Unknown")
        InfoRow("Filesystem", info.filesystemType)
        InfoRow("Reported capacity", "${capacityGb.roundTo(2)} GB")
        InfoRow("Used", "${usedGb.roundTo(2)} GB")
        InfoRow("Free", "${freeGb.roundTo(2)} GB")

        Spacer(Modifier.height(24.dp))
        Text(
            "Next: run the Speed Test, Fake Capacity Test, Bad Sector Scan, " +
                "or Shortcut Cleaner from the menu below.",
            style = MaterialTheme.typography.bodySmall
        )

        // TODO (build order step 2 onward): wire up navigation to
        // SpeedTestScreen, FakeCapacityScreen, BadSectorScanScreen,
        // ShortcutCleanerScreen per the spec's build order.
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Double.roundTo(decimals: Int): Double {
    val factor = Math.pow(10.0, decimals.toDouble())
    return (this * factor).roundToInt() / factor
}
