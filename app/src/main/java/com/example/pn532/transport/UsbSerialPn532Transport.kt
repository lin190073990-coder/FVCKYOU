package com.example.pn532.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * 基于 USB OTG + usb-serial-for-android 的 PN532 串口传输层
 * 依赖（app/build.gradle.kts）：
 *   implementation("com.github.mik3y:usb-serial-for-android:3.7.0")
 * PN532 HSU 模式默认波特率一般为 115200，部分模块可拨码调整，按实际硬件为准
 */
class UsbSerialPn532Transport(
    private val context: Context,
    private val baudRate: Int = 115200
) : Pn532Transport {

    private var port: UsbSerialPort? = null
    override val isConnected: Boolean get() = port?.isOpen == true

    override suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val availableDrivers: List<UsbSerialDriver> =
            UsbSerialProber.getDefaultProber().findAllDrivers(manager)
        val driver = availableDrivers.firstOrNull() ?: return@withContext false

        if (!manager.hasPermission(driver.device)) {
            val granted = requestPermission(manager, driver.device)
            if (!granted) return@withContext false
        }

        val connection = manager.openDevice(driver.device) ?: return@withContext false
        val usbPort = driver.ports[0]
        usbPort.open(connection)
        usbPort.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        port = usbPort
        true
    }

    private suspend fun requestPermission(manager: UsbManager, device: UsbDevice): Boolean =
        suspendCancellableCoroutine { cont ->
            val action = "com.example.pn532.USB_PERMISSION"
            val pendingIntent = PendingIntent.getBroadcast(
                context, 0, Intent(action), PendingIntent.FLAG_MUTABLE
            )
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    context.unregisterReceiver(this)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (cont.isActive) cont.resume(granted)
                }
            }
            context.registerReceiver(receiver, IntentFilter(action))
            manager.requestPermission(device, pendingIntent)
        }

    override suspend fun write(data: ByteArray) = withContext(Dispatchers.IO) {
        val p = port ?: error("串口未连接")
        p.write(data, 1000)
        Unit
    }

    override suspend fun read(timeoutMs: Int): ByteArray = withContext(Dispatchers.IO) {
        val buffer = ByteArray(1024)
        val len = port?.read(buffer, timeoutMs) ?: 0
        buffer.copyOf(len)
    }

    override fun disconnect() {
        port?.close()
        port = null
    }
}
