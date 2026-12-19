package com.vistaratech.bangerboy

import kotlin.math.max
import kotlin.math.min

// The firmware refuses anything outside these limits (firmware/bangerboy/bangerboy.ino).
const val MIN_OFF_MS = 18
val PERIOD_RANGE = 36..2000
val ON_RANGE = 18..1000
val MAG_RANGE = 1..200

/** The numbers a person changed for one gun. Null means the built-in number. */
data class Timing(val periodMs: Int? = null, val onMs: Int? = null, val mag: Int? = null)

/** The gun with the person's own numbers in place of the built-in ones. */
fun Gun.with(timing: Timing?): Gun {
    val period = (timing?.periodMs ?: periodMs).coerceIn(PERIOD_RANGE)
    return copy(
        periodMs = period,
        // The kit has to let go before the next shot.
        onMs = min((timing?.onMs ?: onMs).coerceIn(ON_RANGE), period - MIN_OFF_MS),
        mag = (timing?.mag ?: mag).coerceIn(MAG_RANGE),
    )
}

/** A longer ON time makes room for itself by moving the shots further apart. */
fun Timing.withOn(gun: Gun, value: Int): Timing {
    val on = value.coerceIn(ON_RANGE)
    return copy(onMs = on, periodMs = max(periodMs ?: gun.periodMs, on + MIN_OFF_MS))
}

fun Gun.sameTiming(other: Gun) = periodMs == other.periodMs && onMs == other.onMs && mag == other.mag

/** What a named setup holds: every changed gun, and the fire mode. */
data class SetupData(val timing: Map<String, Timing>, val mode: Mode) {
    fun firesLike(other: SetupData) = mode == other.mode &&
        GUNS.all { it.with(timing[it.id]).sameTiming(it.with(other.timing[it.id])) }

    val changedGuns get() = GUNS.count { !it.with(timing[it.id]).sameTiming(it) }
}

data class Setup(val id: Int, val name: String, val data: SetupData)
