package com.vistaratech.bangerboy

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanResult
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBluetoothDevice
import org.robolectric.shadows.ShadowLooper
import java.time.Duration

/** Runs the real Bluetooth code against a pretend kit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
class KitLinkTest {
    private val app = RuntimeEnvironment.getApplication()
    private val adapter = app.getSystemService(BluetoothManager::class.java).adapter
    private val kit = KitLink(app)
    private val device: BluetoothDevice = ShadowBluetoothDevice.newInstance("AA:BB:CC:00:11:22")

    private val command = BluetoothGattCharacteristic(
        KitLink.COMMAND, BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
        BluetoothGattCharacteristic.PERMISSION_WRITE,
    )
    private val notify = BluetoothGattDescriptor(KitLink.NOTIFY_SWITCH, BluetoothGattDescriptor.PERMISSION_WRITE)
    private val events = BluetoothGattCharacteristic(
        KitLink.EVENTS, BluetoothGattCharacteristic.PROPERTY_NOTIFY, BluetoothGattCharacteristic.PERMISSION_READ,
    ).apply { addDescriptor(notify) }
    private val service = BluetoothGattService(KitLink.SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY).apply {
        addCharacteristic(command)
        addCharacteristic(events)
    }

    @Before
    fun turnOn() {
        shadowOf(adapter).setEnabled(true)
        shadowOf(app).grantPermissions(
            "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT"
        )
    }

    private fun pass(ms: Long) = ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    private val link: BluetoothGatt get() = shadowOf(device).bluetoothGatts.last()
    private val callback get() = shadowOf(link).gattCallback

    private fun found(rssi: Int = -50) = shadowOf(adapter.bluetoothLeScanner).scanCallbacks.toList().forEach {
        it.onScanResult(0, ScanResult(device, 0, 1, 0, 0, 0, rssi, 0, null, 0))
    }

    private fun comeUp() {
        val g = link
        shadowOf(g).addDiscoverableService(service)
        shadowOf(g).notifyConnection(device.address)
        pass(0)
        assertEquals("the kit may now send news", listOf(1, 0), notify.value.map { it.toInt() })
    }

    private fun connected() {
        kit.connect()
        assertEquals(KitLink.Status.Searching, kit.status)
        found()
        pass(800)
        assertEquals(KitLink.Status.Connecting, kit.status)
        assertTrue("stops searching", shadowOf(adapter.bluetoothLeScanner).scanCallbacks.isEmpty())
        comeUp()
        assertEquals(KitLink.Status.Connected, kit.status)
    }

    @Suppress("DEPRECATION")
    private fun hear(vararg bytes: Byte) {
        events.value = bytes
        callback.onCharacteristicChanged(link, events)
        pass(0)
    }

    @Test
    fun `connects and talks`() {
        connected()
        val ping = shadowOf(link).latestWrittenBytes
        assertEquals("a ping measures the delay", 4, ping[0].toInt())
        hear(2, ping[1])
        assertNotNull(kit.latencyMs)
        callback.onCharacteristicWrite(link, command, 0)
        pass(0)
        kit.send(KitMessage.fire(0, 50, 100, 30))
        pass(0)
        assertArrayEquals(KitMessage.fire(0, 50, 100, 30), shadowOf(link).latestWrittenBytes)
        hear(1, 1, 1, 0)
        assertTrue(kit.isOn)
        hear(1, 0, 1, 0)
        assertTrue(!kit.isOn)
    }

    @Test
    fun `nothing found`() {
        kit.connect()
        pass(12_100)
        assertEquals(KitLink.Status.Idle, kit.status)
        assertEquals("Banger kit v2 not found. Check that it has power and is close by.", kit.error)
    }

    @Test
    fun `comes back after a lost link`() {
        connected()
        callback.onConnectionStateChange(link, 8, BluetoothProfile.STATE_DISCONNECTED)
        pass(0)
        assertEquals(KitLink.Status.Reconnecting, kit.status)
        pass(350)
        comeUp()
        assertEquals(KitLink.Status.Connected, kit.status)
        assertNull(kit.error)
    }

    @Test
    fun `gives up after a while`() {
        connected()
        repeat(5) {
            callback.onConnectionStateChange(link, 8, BluetoothProfile.STATE_DISCONNECTED)
            pass(Duration.ofSeconds(6).toMillis())
        }
        assertEquals(KitLink.Status.Idle, kit.status)
        assertEquals("Lost Banger kit v2. Check its power, then connect again.", kit.error)
    }

    @Test
    fun `disconnect stays disconnected`() {
        connected()
        val old = callback
        kit.disconnect()
        old.onConnectionStateChange(link, 0, BluetoothProfile.STATE_DISCONNECTED)
        pass(10_000)
        assertEquals(KitLink.Status.Idle, kit.status)
        assertNull(kit.error)
    }

    @Test
    fun `bluetooth off`() {
        shadowOf(adapter).setEnabled(false)
        kit.connect()
        assertEquals(KitLink.Status.Idle, kit.status)
        assertEquals("Turn on Bluetooth, then connect again.", kit.error)
    }
}
