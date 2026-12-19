package com.vistaratech.bangerboy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LogicTest {
    private val ak = GUNS.first { it.id == "ak47" }

    // ---------- Timing ----------

    @Test
    fun `a longer ON time moves the shots apart`() {
        val t = Timing().withOn(ak, 400)
        assertEquals(ak.copy(onMs = 400, periodMs = 418), ak.with(t))
    }

    @Test
    fun `a short gap limits the ON time, and gives it back`() {
        val t = Timing(onMs = 80)
        assertEquals(42, ak.with(t.copy(periodMs = 60)).onMs)
        assertEquals(80, ak.with(t.copy(periodMs = 200)).onMs)
    }

    @Test
    fun `numbers outside the limits are pulled in`() {
        assertEquals(ak.copy(periodMs = 36, onMs = 18, mag = 200), ak.with(Timing(1, 1, 9999)))
    }

    @Test
    fun `every gun works with what the kit allows`() = GUNS.forEach {
        assertTrue(it.name, it.sameTiming(it.with(null)) && it.periodMs - it.onMs >= MIN_OFF_MS)
        assertEquals(it.name, 1, it.art.map { row -> row.length }.distinct().size)
    }

    @Test
    fun `setups are compared by how the guns fire`() {
        val plain = SetupData(emptyMap(), Mode.Auto)
        assertTrue(plain.firesLike(SetupData(mapOf("ak47" to Timing(periodMs = ak.periodMs)), Mode.Auto)))
        assertFalse(plain.firesLike(SetupData(mapOf("ak47" to Timing(periodMs = 150)), Mode.Auto)))
        assertFalse(plain.firesLike(plain.copy(mode = Mode.Burst)))
    }

    // ---------- Messages, byte for byte as the firmware reads them ----------

    @Test
    fun `messages match the firmware`() {
        assertArrayEquals(byteArrayOf(1, 11, 0, 50, 0, 100, 0, 30, 0), KitMessage.fire(11, 50, 100, 30))
        assertArrayEquals(byteArrayOf(1, 0, 0, 0xB4.toByte(), 0, 0x14, 5, 1, 0), KitMessage.fire(0, 180, 1300, 1))
        assertArrayEquals(byteArrayOf(2, 7, 0), KitMessage.stop(7))
        assertArrayEquals(byteArrayOf(3), KitMessage.alive())
        assertArrayEquals(byteArrayOf(4, 0xFF.toByte()), KitMessage.ping(255))
    }

    @Test
    fun `the faster side waits`() {
        assertEquals(Delays(0f, 17f), Delays.between(speakerMs = 40f, linkMs = 15f, trimMs = 0))
        assertEquals(Delays(13f, 0f), Delays.between(speakerMs = 10f, linkMs = 15f, trimMs = 0))
        assertEquals(Delays(0f, 177f), Delays.between(speakerMs = 200f, linkMs = 15f, trimMs = 0)) // Bluetooth speaker
        assertEquals(Delays(0f, 67f), Delays.between(speakerMs = 40f, linkMs = 15f, trimMs = 50))
    }

    // ---------- Mixer ----------

    private val rate = 48000
    private val block = FloatArray(192) // 4 ms
    private val click = FloatArray(200).also { it[0] = 0.5f }

    /** Runs the mixer for [ms] and returns the sample positions where a shot starts. */
    private fun Mixer.run(ms: Int, from: Int = 0): List<Int> = buildList {
        for (b in 0 until ms / 4) {
            mix(block)
            for (i in block.indices) if (abs(block[i]) > 0.1f) add(from + b * block.size + i)
        }
    }

    @Test
    fun `shots land on the exact sample`() {
        val heard = ArrayList<Int>()
        val mixer = Mixer(rate) { _, n -> heard += n }.apply { volume = 1f }
        mixer.pull(click, periodMs = 86, count = 5, delayMs = 10f)
        val starts = mixer.run(600)
        assertEquals(List(5) { 480 + it * 4128 }, starts)
        assertEquals(listOf(1, 2, 3, 4, 5), heard)
    }

    @Test
    fun `letting go keeps the shots that fit`() {
        for ((held, shots) in listOf(4 to 1, 96 to 1, 104 to 2, 1000 to 11, 2500 to 26, 5000 to 30)) {
            val mixer = Mixer(rate) { _, _ -> }.apply { volume = 1f }
            val burst = mixer.pull(click, periodMs = 100, count = 30, delayMs = 12f)
            val before = mixer.run(held)
            val count = mixer.release(burst)
            val all = before + mixer.run(400, from = held * 48)
            // 1000 ms: shots at 0, 100 ... 1000.
            assertEquals("held $held ms", shots, count)
            assertEquals("held $held ms, heard", shots, all.size)
            assertTrue(mixer.isDone(burst))
        }
    }

    @Test
    fun `a new pull replaces the one before`() {
        val mixer = Mixer(rate) { _, _ -> }.apply { volume = 1f }
        val first = mixer.pull(click, 100, 3, 0f)
        assertEquals(2, mixer.run(120).size)
        mixer.pull(click, 100, 1, 0f)
        assertEquals(1, mixer.run(400).size)
        assertTrue(mixer.isDone(first))
    }

    @Test
    fun `many loud shots never clip`() {
        val loud = FloatArray(48000) { if (it % 2 == 0) 1f else -1f }
        val mixer = Mixer(rate) { _, _ -> }.apply { volume = 1f }
        mixer.pull(loud, periodMs = 48, count = 25, delayMs = 0f)
        repeat(300) {
            mixer.mix(block)
            assertTrue(block.all { abs(it) <= 1f })
        }
    }

    @Test
    fun `sounds are stretched to the phone's own rate`() {
        val wav = Wav(44100, FloatArray(44100) { it / 44100f })
        val out = resample(wav, 48000)
        assertEquals(48000, out.size)
        assertEquals(0.5f, out[24000], 0.001f)
    }
}
