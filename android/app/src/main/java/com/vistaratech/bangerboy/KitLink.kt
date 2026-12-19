package com.vistaratech.bangerboy

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/** The name people see for the hardware. The firmware uses the same one (DEVICE_NAME). */
const val KIT = "Banger kit v2"

/** The bytes sent to the kit. They match firmware/bangerboy/bangerboy.ino. */
object KitMessage {
    const val EVENT_ON_OFF = 1
    const val EVENT_PONG = 2

    private fun bytes(op: Int, vararg numbers: Int) = ByteArray(1 + numbers.size * 2).also { out ->
        out[0] = op.toByte()
        numbers.forEachIndexed { i, n ->
            val v = n.coerceIn(0, 65535)
            out[1 + i * 2] = v.toByte()
            out[2 + i * 2] = (v shr 8).toByte()
        }
    }

    fun fire(delayMs: Int, onMs: Int, periodMs: Int, count: Int) = bytes(1, delayMs, onMs, periodMs, count)

    /** Finish after [count] shots. 0 turns the kit off at once. */
    fun stop(count: Int) = bytes(2, count)
    fun alive() = bytes(3)
    fun ping(token: Int) = byteArrayOf(4, token.toByte())
}

/** The Bluetooth link to the kit. Everything here runs on the main thread. */
@SuppressLint("MissingPermission") // rememberConnect() asks for the permissions before it calls connect().
class KitLink(private val context: Context) {
    enum class Status { Idle, Searching, Connecting, Connected, Reconnecting }

    var status by mutableStateOf(Status.Idle)
        private set
    var error by mutableStateOf<String?>(null)
    var latencyMs by mutableStateOf<Float?>(null)
        private set

    /** Follows the real kit: it reports every on and off. */
    var isOn by mutableStateOf(false)
        private set

    private val main = Handler(Looper.getMainLooper())
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var gatt: BluetoothGatt? = null
    private var device: BluetoothDevice? = null
    private var command: BluetoothGattCharacteristic? = null
    private val queue = ArrayDeque<ByteArray>()
    private var writing = false
    private var retry = 0
    private val pings = HashMap<Int, Long>()
    private val roundTrips = ArrayDeque<Float>()
    private var token = 0

    // ---------- Finding the kit ----------

    private var best: ScanResult? = null

    private val found = object : ScanCallback() {
        override fun onScanResult(type: Int, result: ScanResult) {
            main.post {
                if (status != Status.Searching) return@post
                // With more than one kit switched on, take the closest one.
                if (best == null) main.postDelayed(useBest, PICK_MS)
                if (result.rssi > (best?.rssi ?: Int.MIN_VALUE)) best = result
            }
        }

        override fun onScanFailed(code: Int) {
            main.post {
                if (status == Status.Searching) fail("Could not search for $KIT. Turn Bluetooth off and on.")
            }
        }
    }

    private val useBest: Runnable = Runnable {
        stopSearch()
        device = best?.device
        retry = 0
        open(Status.Connecting)
    }

    private val notFound = Runnable { fail("$KIT not found. Check that it has power and is close by.") }

    fun connect() {
        if (status != Status.Idle) return
        error = null
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
            ?: return fail("Turn on Bluetooth, then connect again.")
        best = null
        status = Status.Searching
        scanner.startScan(
            listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE)).build()),
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
            found,
        )
        main.postDelayed(notFound, SEARCH_MS)
    }

    private fun stopSearch() {
        main.removeCallbacks(notFound)
        main.removeCallbacks(useBest)
        if (status == Status.Searching) runCatching { adapter?.bluetoothLeScanner?.stopScan(found) }
    }

    fun disconnect() {
        stopSearch()
        close()
        status = Status.Idle
    }

    private fun fail(message: String) {
        disconnect()
        error = message
    }

    // ---------- Connecting ----------

    private val tooSlow = Runnable { dropped() }
    private val reopen = Runnable { open(status) }

    private fun open(step: Status) {
        status = step
        val target = device ?: return fail("$KIT not found. Check that it has power and is close by.")
        gatt = target.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        main.postDelayed(tooSlow, CONNECT_MS)
    }

    private fun close() {
        main.removeCallbacks(tooSlow)
        main.removeCallbacks(reopen)
        main.removeCallbacks(pinger)
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        command = null
        queue.clear()
        writing = false
        pings.clear()
        roundTrips.clear()
        latencyMs = null
        isOn = false
    }

    /** The link broke, or never came up. Try a few times before giving up. */
    private fun dropped() {
        val firstTime = status == Status.Connecting
        close()
        val waits = if (firstTime) FIRST_WAITS else RECONNECT_WAITS
        if (retry >= waits.size) {
            return fail(
                if (firstTime) "Could not connect. Check that $KIT has power and is close by."
                else "Lost $KIT. Check its power, then connect again."
            )
        }
        if (!firstTime) status = Status.Reconnecting
        main.postDelayed(reopen, waits[retry++])
    }

    private val callback = object : BluetoothGattCallback() {
        /** Runs [work] on the main thread, unless this callback belongs to a link that is already closed. */
        private fun on(g: BluetoothGatt, work: () -> Unit) {
            main.post { if (g === gatt) work() }
        }

        override fun onConnectionStateChange(g: BluetoothGatt, code: Int, state: Int) = on(g) {
            if (state == BluetoothProfile.STATE_CONNECTED && code == BluetoothGatt.GATT_SUCCESS) {
                // The shortest trigger delay the phone allows.
                g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                g.discoverServices()
            } else {
                dropped()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = on(g) {
            val service = g.getService(SERVICE)
            val events = service?.getCharacteristic(EVENTS)
            val notify = events?.getDescriptor(NOTIFY_SWITCH)
            command = service?.getCharacteristic(COMMAND)
            if (command == null || notify == null) {
                dropped()
            } else {
                g.setCharacteristicNotification(events, true)
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeDescriptor(notify, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    notify.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(notify)
                }
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, code: Int) = on(g) {
            if (code != BluetoothGatt.GATT_SUCCESS) {
                dropped()
            } else if (status != Status.Connected) {
                main.removeCallbacks(tooSlow)
                retry = 0
                status = Status.Connected
                pinger.run()
            }
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, code: Int) = on(g) {
            writing = false
            writeNext()
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) =
            on(g) { heard(value) }

        @Deprecated("Android 12 and older call this one")
        @Suppress("OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT >= 33) return
            @Suppress("DEPRECATION")
            val value = c.value?.copyOf() ?: return
            on(g) { heard(value) }
        }
    }

    private fun heard(value: ByteArray) {
        if (value.size < 2) return
        when (value[0].toInt()) {
            KitMessage.EVENT_ON_OFF -> isOn = value[1].toInt() == 1
            KitMessage.EVENT_PONG -> {
                val sent = pings.remove(value[1].toInt() and 0xFF) ?: return
                roundTrips.addLast((SystemClock.elapsedRealtimeNanos() - sent) / 1e6f)
                if (roundTrips.size > 7) roundTrips.removeFirst()
                latencyMs = roundTrips.sorted()[roundTrips.size / 2] / 2
            }
        }
    }

    // ---------- Sending ----------

    private val pinger = object : Runnable {
        override fun run() {
            if (queue.isEmpty() && !writing) {
                token = (token + 1) and 0xFF
                pings[token] = SystemClock.elapsedRealtimeNanos()
                send(KitMessage.ping(token))
            }
            main.postDelayed(this, PING_MS)
        }
    }

    /** Android sends one message at a time, so they wait in line. */
    fun send(message: ByteArray) {
        if (status != Status.Connected) return
        queue.addLast(message)
        writeNext()
    }

    private fun writeNext() {
        val g = gatt ?: return
        val c = command ?: return
        if (writing) return
        val message = queue.firstOrNull() ?: return
        val sent = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(c, message, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) ==
                BluetoothStatusCodes.SUCCESS
        } else {
            c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            @Suppress("DEPRECATION")
            c.value = message
            @Suppress("DEPRECATION")
            g.writeCharacteristic(c)
        }
        if (sent) {
            queue.removeFirst()
            writing = true
        } else {
            main.postDelayed({ if (g === gatt) writeNext() }, 4)
        }
    }

    companion object {
        val SERVICE: UUID = UUID.fromString("b4a60001-7c1e-4f0b-9d52-3e8c1a47b0e1")
        val COMMAND: UUID = UUID.fromString("b4a60002-7c1e-4f0b-9d52-3e8c1a47b0e1")
        val EVENTS: UUID = UUID.fromString("b4a60003-7c1e-4f0b-9d52-3e8c1a47b0e1")
        val NOTIFY_SWITCH: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val SEARCH_MS = 12_000L
        private const val PICK_MS = 700L
        private const val CONNECT_MS = 9_000L
        private const val PING_MS = 2_000L
        private val FIRST_WAITS = longArrayOf(300, 800)
        private val RECONNECT_WAITS = longArrayOf(300, 1000, 2500, 5000)
    }
}
