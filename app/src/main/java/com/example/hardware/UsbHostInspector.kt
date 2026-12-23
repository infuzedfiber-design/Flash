package com.example.hardware

import android.content.Context
import android.hardware.usb.UsbManager
import com.example.model.UsbSerialDeviceInfo

object UsbHostInspector {

    fun scanAttachedDevices(context: Context): List<UsbSerialDeviceInfo> {
        val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return manager.deviceList.values.map { device ->
            val vid = device.vendorId
            val pid = device.productId
            UsbSerialDeviceInfo(
                deviceName = device.deviceName,
                vendorIdHex = "0x%04X".format(vid),
                productIdHex = "0x%04X".format(pid),
                manufacturer = device.manufacturerName ?: "Unknown vendor",
                product = device.productName ?: "USB Device",
                chipFamily = classifyUsbChip(vid, pid),
                interfaceCount = device.interfaceCount,
                hasPermission = manager.hasPermission(device)
            )
        }.sortedBy { it.deviceName }
    }

    private fun classifyUsbChip(vid: Int, pid: Int): String = when (vid) {
        0x1A86 -> when (pid) {
            0x5512, 0x5523 -> "WCH CH341A SPI / UART"
            0x7523 -> "WCH CH340 USB-TTL UART"
            else -> "WCH CH34x Serial/SPI"
        }
        0x10C4 -> "Silicon Labs CP210x UART"
        0x0403 -> "FTDI FT232R/FT2232 UART"
        0x067B -> "Prolific PL2303 USB-TTL"
        0x2341, 0x2E8A -> "CDC ACM Microcontroller"
        else -> "Generic USB Host Device"
    }
}
