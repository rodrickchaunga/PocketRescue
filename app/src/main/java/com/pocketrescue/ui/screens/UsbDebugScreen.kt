package com.pocketrescue.ui.screens

import android.content.Context
import android.hardware.usb.UsbManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun UsbDebugScreen() {
    val context = LocalContext.current
    val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    val deviceList = usbManager.deviceList.values.toList()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Raw USB Debug", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Devices found: ${deviceList.size}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))

        if (deviceList.isEmpty()) {
            Text("Android's UsbManager reports NO devices at all. " +
                 "This points to the OTG adapter, cable, or OS-level USB handling " +
                 "rather than anything in the app.")
        }

        LazyColumn {
            items(deviceList) { device ->
                Column(modifier = Modifier.padding(bottom = 16.dp)) {
                    Text("Device: ${device.deviceName}", style = MaterialTheme.typography.titleMedium)
                    Text("Vendor ID: 0x${device.vendorId.toString(16)}  Product ID: 0x${device.productId.toString(16)}")
                    Text("Product name: ${device.productName ?: "unknown"}")
                    Text("Interface count: ${device.interfaceCount}")
                    for (i in 0 until device.interfaceCount) {
                        val intf = device.getInterface(i)
                        Text(
                            "  Interface $i — class: ${intf.interfaceClass}, " +
                            "subclass: ${intf.interfaceSubclass}, " +
                            "protocol: ${intf.interfaceProtocol}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        if (device.interfaceCount > 0 &&
                            (0 until device.interfaceCount).any {
                                device.getInterface(it).interfaceClass == 8 &&
                                device.getInterface(it).interfaceSubclass == 6
                            }
                        ) "✅ Matches mass-storage class (8/6)"
                        else "❌ Does NOT match mass-storage class 8/6",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
