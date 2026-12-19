package com.vistaratech.bangerboy

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.tanh
import kotlin.random.Random

/** One pull of the trigger: shots at exact sample positions. */
class Burst internal constructor(
    internal val sound: FloatArray,
    internal val pulledAt: Long,
    internal val startAt: Long,
    internal val periodFrames: Double,
    count: Int,
) {
    @Volatile
    var count = count
        internal set
    internal var next = 0
}

/** Places shots on the sample clock and adds them together. Holds no Android audio, so it can be tested. */
class Mixer(val rate: Int, private val onShot: (Burst, Int) -> Unit) {
    private class Voice(val data: FloatArray, var wait: Int, val step: Double) {
        var at = 0.0
    }

    private val voices = ArrayList<Voice>()
    private var burst: Burst? = null
    private var frame = 0L

    @Volatile
    var volume = 0.9f

    @Synchronized
    fun pull(sound: FloatArray, periodMs: Int, count: Int, delayMs: Float): Burst =
        Burst(sound, frame, frame + (delayMs * rate / 1000).toLong(), periodMs * rate / 1000.0, count)
            .also { burst = it }

    /** Keeps the shots that fit between pull and release, and returns how many that is. */
    @Synchronized
    fun release(b: Burst): Int {
        if (burst === b) b.count = minOf(b.count, ((frame - b.pulledAt) / b.periodFrames).toInt() + 1)
        return b.count
    }

    @Synchronized
    fun isDone(b: Burst) = burst !== b || frame > b.startAt + (b.count * b.periodFrames).toLong()

    @Synchronized
    fun silence() {
        burst = null
        voices.clear()
    }

    /** Fills [out] with the next piece of sound. */
    @Synchronized
    fun mix(out: FloatArray) {
        burst?.let { b ->
            while (b.next < b.count) {
                val at = b.startAt + (b.next * b.periodFrames).toLong()
                if (at >= frame + out.size) break
                // Tiny pitch changes stop a long burst from sounding like one sample on repeat.
                val step = if (b.next == 0) 1.0 else 0.98 + Random.nextDouble() * 0.04
                voices += Voice(b.sound, max(0, (at - frame).toInt()), step)
                b.next++
                onShot(b, b.next)
            }
        }
        out.fill(0f)
        val voice = voices.iterator()
        while (voice.hasNext()) if (!add(voice.next(), out)) voice.remove()
        for (i in out.indices) out[i] = limit(out[i] * volume)
        frame += out.size
    }

    private fun add(v: Voice, out: FloatArray): Boolean {
        var i = v.wait
        v.wait = 0
        while (i < out.size) {
            val k = v.at.toInt()
            if (k + 1 >= v.data.size) return false
            val part = (v.at - k).toFloat()
            out[i++] += v.data[k] * (1 - part) + v.data[k + 1] * part
            v.at += v.step
        }
        return true
    }

    /** Leaves normal sound alone and rounds off peaks where many shots overlap. */
    private fun limit(x: Float): Float {
        val size = abs(x)
        return if (size <= KNEE) x else sign(x) * (KNEE + (1 - KNEE) * tanh((size - KNEE) / (1 - KNEE)))
    }

    private companion object {
        const val KNEE = 0.75f
    }
}

/** Plays the mixer through Android's low-latency audio path. Runs only while the app is on screen. */
class SoundEngine(private val context: Context, onShot: (Burst, Int) -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val rate = audio.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
    private val block = (audio.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256)
        .coerceIn(96, 1024)
    private val sounds = HashMap<Int, FloatArray>()
    private var player: Player? = null

    val mixer = Mixer(rate, onShot)

    /** From a shot being mixed to it being heard. Long with Bluetooth speakers. */
    @Volatile
    var latencyMs = 40f
        private set

    @Synchronized
    fun load(guns: List<Gun>) = guns.forEach { gun ->
        sounds.getOrPut(gun.sound) {
            resample(readWav(context.resources.openRawResource(gun.sound).use { it.readBytes() }), rate)
        }
    }

    @Synchronized
    fun sound(gun: Gun) = sounds[gun.sound]

    fun start() {
        if (player == null) player = Player().also { it.start() }
    }

    fun stop() {
        player?.running = false
        player = null
        mixer.silence()
    }

    private inner class Player {
        @Volatile
        var running = true

        fun start() = thread(name = "bangerboy-audio") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            while (running) {
                try {
                    play(open())
                } catch (e: RuntimeException) {
                    // The output can vanish when a headset is unplugged. Open it again.
                    Log.w("Bangerboy", "Audio output lost", e)
                    Thread.sleep(200)
                }
            }
        }

        private fun open(): AudioTrack {
            val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            val smallest =
                AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            return AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(smallest, block * 4 * Float.SIZE_BYTES))
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        }

        private fun play(track: AudioTrack) {
            val out = FloatArray(block)
            val stamp = AudioTimestamp()
            var written = 0L
            var blocks = 0
            var underruns = 0
            try {
                track.setBufferSizeInFrames(block * 2)
                track.play()
                while (running) {
                    mixer.mix(out)
                    val n = track.write(out, 0, out.size, AudioTrack.WRITE_BLOCKING)
                    if (n < 0) throw IllegalStateException("AudioTrack write returned $n")
                    written += n
                    if (++blocks % 64 != 0) continue
                    if (track.underrunCount > underruns) {
                        // Crackling: this phone needs a little more room.
                        underruns = track.underrunCount
                        track.setBufferSizeInFrames(track.bufferSizeInFrames + block)
                    }
                    if (track.getTimestamp(stamp)) {
                        val ahead = (written - stamp.framePosition) * 1000f / rate
                        val age = (System.nanoTime() - stamp.nanoTime) / 1e6f
                        latencyMs = latencyMs * 0.7f + (ahead - age).coerceIn(0f, 600f) * 0.3f
                    }
                }
            } finally {
                track.release()
            }
        }
    }
}

class Wav(val rate: Int, val samples: FloatArray)

/** Reads a 16-bit WAV file. Stereo is mixed down to one channel. */
fun readWav(bytes: ByteArray): Wav {
    val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var at = 12
    var channels = 1
    var rate = 44100
    while (at + 8 <= bytes.size) {
        val id = String(bytes, at, 4, Charsets.US_ASCII)
        val size = b.getInt(at + 4)
        when (id) {
            "fmt " -> {
                channels = b.getShort(at + 10).toInt()
                rate = b.getInt(at + 12)
                require(b.getShort(at + 22).toInt() == 16) { "Use 16-bit WAV files" }
            }
            "data" -> {
                val frames = minOf(size, bytes.size - at - 8) / (2 * channels)
                val samples = FloatArray(frames) { i ->
                    var sum = 0f
                    for (c in 0 until channels) sum += b.getShort(at + 8 + (i * channels + c) * 2) / 32768f
                    sum / channels
                }
                return Wav(rate, samples)
            }
        }
        at += 8 + size + (size and 1)
    }
    error("Not a WAV file")
}

fun resample(wav: Wav, rate: Int): FloatArray {
    if (wav.rate == rate) return wav.samples
    val from = wav.samples
    val step = wav.rate.toDouble() / rate
    return FloatArray((from.size / step).toInt()) { i ->
        val at = i * step
        val k = at.toInt()
        val part = (at - k).toFloat()
        from[k] * (1 - part) + from.getOrElse(k + 1) { 0f } * part
    }
}
