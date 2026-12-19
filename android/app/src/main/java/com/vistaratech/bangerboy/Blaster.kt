package com.vistaratech.bangerboy

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Whichever side is slower sets the pace: the Bluetooth kit or the speaker. The other one waits. */
data class Delays(val soundMs: Float, val kitMs: Float) {
    companion object {
        private const val PULL_IN_MS = 8f // the kit's switch needs this long to close
        private const val TYPICAL_LINK_MS = 15f

        fun between(speakerMs: Float, linkMs: Float?, trimMs: Int): Delays {
            val kitIsEarlierBy = speakerMs + trimMs - ((linkMs ?: TYPICAL_LINK_MS) + PULL_IN_MS)
            return if (kitIsEarlierBy >= 0) Delays(0f, kitIsEarlierBy) else Delays(-kitIsEarlierBy, 0f)
        }
    }
}

/**
 * Fires the sound and the kit together. The kit gets the whole firing pattern in one message, and the
 * same pattern goes on the audio clock here, so both run on their own exact timers.
 */
class Blaster(private val kit: KitLink, soundEngine: (onShot: (Burst, Int) -> Unit) -> SoundEngine) {
    private val main = Handler(Looper.getMainLooper())
    val sound = soundEngine(::shotMixed)
    var trimMs = 0

    /** The shot being heard now: 1, 2, 3... 0 when nothing fires. */
    var shot by mutableIntStateOf(0)
        private set
    val shots = MutableSharedFlow<Int>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private var burst: Burst? = null
    private var auto = false

    fun pull(gun: Gun, mode: Mode) {
        val data = sound.sound(gun) ?: return
        val delays = if (kit.status == KitLink.Status.Connected) {
            Delays.between(sound.latencyMs, kit.latencyMs, trimMs)
        } else {
            Delays(0f, 0f)
        }
        val count = gun.shots(mode)
        kit.send(KitMessage.fire(delays.kitMs.toInt(), gun.onMs, gun.periodMs, count))
        burst = sound.mixer.pull(data, gun.periodMs, count, delays.soundMs)
        auto = mode == Mode.Auto
        main.removeCallbacks(watch)
        main.postDelayed(watch, ALIVE_MS)
    }

    /** In Auto, the shots that fit between pull and release are heard and clicked. The rest are dropped. */
    fun release() {
        val b = burst ?: return
        if (!auto) return
        auto = false
        val planned = b.count
        val count = sound.mixer.release(b)
        if (count < planned) kit.send(KitMessage.stop(count))
    }

    /** Silence and kit off at once. */
    fun ceaseFire() {
        kit.send(KitMessage.stop(0))
        sound.mixer.silence()
        end()
    }

    /** Tells the kit the app is still here. Without this it turns itself off after 1.5 seconds. */
    private val watch = object : Runnable {
        override fun run() {
            val b = burst ?: return
            if (sound.mixer.isDone(b)) return end()
            kit.send(KitMessage.alive())
            main.postDelayed(this, ALIVE_MS)
        }
    }

    private fun end() {
        main.removeCallbacks(watch)
        burst = null
        shot = 0
    }

    /** Called by the audio thread when a shot goes into the mix. It is heard one latency later. */
    private fun shotMixed(b: Burst, n: Int) {
        main.postDelayed({
            if (b === burst) {
                shot = n
                shots.tryEmit(n)
            }
        }, sound.latencyMs.toLong())
    }

    private companion object {
        const val ALIVE_MS = 400L
    }
}
