package com.pocketrescue.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log
import me.jahnen.libaums.core.UsbMassStorageDevice

class UsbDriveManager(private val context: Context) {

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val ACTION_USB_PERMISSION = "com.pocketrescue.USB_PERMISSION"

    private var onPermissionGranted: ((UsbMassStorageDevice) -> Unit)? = null
    private var onPermissionDenied: (() -> Unit)? = null
    private var onError: ((String) -> Unit)? = null

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != ACTION_USB_PERMISSION) return

            synchronized(this) {
                val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)

                if (granted && device != null) {
                    try {
                        val massStorageDevices = UsbMassStorageDevice.getMassStorageDevices(context)
                        val match = massStorageDevices.firstOrNull { it.usbDevice == device }
                        if (match != null) {
                            match.init()
                            onPermissionGranted?.invoke(match)
                        } else {
                            onError?.invoke("Device granted permission but libaums couldn't match it to a mass-storage device.")
                        }
                    } catch (e: Throwable) {
                        Log.e("PocketRescue", "Error initializing USB mass storage device", e)
                        onError?.invoke("Failed to initialize drive: ${e.javaClass.simpleName} - ${e.message}")
                    }
                } else {
                    onPermissionDenied?.invoke()
                }
            }
        }
    }

    init {
        val filter = IntentFilter(ACTION_USB_PERMISSION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(permissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(permissionReceiver, filter)
        }
    }

    fun scanForDrives(): List<UsbMassStorageDevice> {
        return try {
            UsbMassStorageDevice.getMassStorageDevices(context).toList()
        } catch (e: Throwable) {
            Log.e("PocketRescue", "Error scanning for drives", e)
            emptyList()
        }
    }

    fun requestPermission(
        device: UsbMassStorageDevice,
        onGranted: (UsbMassStorageDevice) -> Unit,
        onDenied: () -> Unit,
        onErrorCallback: (String) -> Unit = {}
    ) {
        onPermissionGranted = onGranted
        onPermissionDenied = onDenied
        onError = onErrorCallback

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
                val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val permissionIntent = PendingIntent.getBroadcast(
            context, 0, intent, pendingIntentFlags
        )
        usbManager.requestPermission(device.usbDevice, permissionIntent)
    }

    fun unregister() {
        try {
            context.unregisterReceiver(permissionReceiver)
        } catch (e: IllegalArgumentException) {
            // already unregistered — safe to ignore
        }
    }
}

data class DriveInfo(
    val vendorId: Int,
    val productId: Int,
    val productName: String?,
    val reportedCapacityBytes: Long,
    val filesystemType: String,
    val freeSpaceBytes: Long,
    val usedSpaceBytes: Long
)

fun UsbMassStorageDevice.toDriveInfo(): DriveInfo {
    val partition = partitions.first()
    val fs = partition.fileSystem
    return DriveInfo(
        vendorId = usbDevice.vendorId,
        productId = usbDevice.productId,
        productName = usbDevice.productName,
        reportedCapacityBytes = fs.capacity,
        filesystemType = fs.type.toString(),
        freeSpaceBytes = fs.freeSpace,
        usedSpaceBytes = fs.capacity - fs.freeSpace
    )
}
