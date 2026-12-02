package com.pocketrescue.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.github.mjdev.libaums.UsbMassStorageDevice

/**
 * Wraps libaums + Android's UsbManager permission flow into one place.
 *
 * Usage from a Composable / ViewModel:
 *   val driveManager = remember { UsbDriveManager(context) }
 *   driveManager.scanForDrives { device -> driveManager.requestPermission(device) }
 */
class UsbDriveManager(private val context: Context) {

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val ACTION_USB_PERMISSION = "com.pocketrescue.USB_PERMISSION"

    private var onPermissionGranted: ((UsbMassStorageDevice) -> Unit)? = null
    private var onPermissionDenied: (() -> Unit)? = null

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != ACTION_USB_PERMISSION) return

            synchronized(this) {
                val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)

                if (granted && device != null) {
                    val massStorageDevices = UsbMassStorageDevice.getMassStorageDevices(context)
                    val match = massStorageDevices.firstOrNull { it.usbDevice == device }
                    if (match != null) {
                        match.init() // opens the device + mounts the first partition's filesystem
                        onPermissionGranted?.invoke(match)
                    } else {
                        onPermissionDenied?.invoke()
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

    /** Returns all mass-storage-class devices currently plugged in (permission not yet granted). */
    fun scanForDrives(): List<UsbMassStorageDevice> {
        return UsbMassStorageDevice.getMassStorageDevices(context).toList()
    }

    /** Triggers the system "Allow app to access USB device?" dialog. */
    fun requestPermission(
        device: UsbMassStorageDevice,
        onGranted: (UsbMassStorageDevice) -> Unit,
        onDenied: () -> Unit
    ) {
        onPermissionGranted = onGranted
        onPermissionDenied = onDenied

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val permissionIntent = PendingIntent.getBroadcast(
            context, 0, Intent(ACTION_USB_PERMISSION), pendingIntentFlags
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

/**
 * Basic info pulled straight from the USB descriptor + mounted filesystem.
 * Used by the Drive Info screen (spec section 3.1).
 */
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
        reportedCapacityBytes = blockDevice.blocks * blockDevice.blockSize,
        filesystemType = fs.type.toString(),
        freeSpaceBytes = fs.freeSpace,
        usedSpaceBytes = fs.capacity - fs.freeSpace
    )
}
