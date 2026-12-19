package com.vistaratech.bangerboy

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Everything the app remembers. Each change is saved on the phone straight away. */
class Store(context: Context, val api: Api) {
    private val saved = context.getSharedPreferences("bangerboy", Context.MODE_PRIVATE)

    private fun keep(key: String, value: Any?) {
        val edit = saved.edit()
        when (value) {
            is Int -> edit.putInt(key, value)
            is Float -> edit.putFloat(key, value)
            else -> edit.putString(key, value?.toString())
        }
        edit.apply()
    }

    var email by mutableStateOf(saved.getString("email", null))
        private set
    private var gunId by mutableStateOf(saved.getString("gun", null) ?: GUNS.first().id)
    var preferredMode by mutableStateOf(Mode.of(saved.getString("mode", null)))
        private set
    var volume by mutableFloatStateOf(saved.getFloat("volume", 0.9f))
        private set
    var trimMs by mutableIntStateOf(saved.getInt("trim", 0))
        private set
    var theme by mutableStateOf(themeOf(saved.getString("theme", null)))
        private set
    var timing by mutableStateOf(timingFrom(saved.getString("timing", null)?.let { JSONObject(it) }))
        private set

    /** Kept on the phone too, so saved setups still load without internet. */
    var setups by mutableStateOf(saved.getString("setups", null)?.let { setupsFrom(JSONArray(it)) } ?: emptyList())
        private set
    var setupName by mutableStateOf(saved.getString("setup", null) ?: "")
        private set

    init {
        api.token = saved.getString("token", null)
    }

    val builtInGun by derivedStateOf { GUNS.firstOrNull { it.id == gunId } ?: GUNS.first() }
    val gun by derivedStateOf { builtInGun.with(timing[builtInGun.id]) }
    val mode by derivedStateOf { gun.modeFor(preferredMode) }
    val current by derivedStateOf { SetupData(timing, preferredMode) }

    fun pickGun(id: String) {
        gunId = id
        keep("gun", id)
    }

    fun pickMode(next: Mode) {
        preferredMode = next
        keep("mode", next.id)
    }

    fun pickTheme(next: Palette) {
        theme = next
        keep("theme", next.id)
    }

    fun pickVolume(next: Float) {
        volume = next
        keep("volume", next)
    }

    fun pickTrim(next: Int) {
        trimMs = next
        keep("trim", next)
    }

    private fun keepTiming(next: Map<String, Timing>) {
        timing = next
        keep("timing", timingToJson(next))
    }

    fun changeTiming(edit: (Timing) -> Timing) =
        keepTiming(timing + (builtInGun.id to edit(timing[builtInGun.id] ?: Timing())))

    fun resetGun() = keepTiming(timing - builtInGun.id)

    private fun keepSetupName(next: String) {
        setupName = next
        keep("setup", next)
    }

    private fun keepSetups(next: List<Setup>) {
        setups = next.sortedBy { it.name.lowercase() }
        keep("setups", setups.toJson())
    }

    fun load(setup: Setup) {
        keepTiming(setup.data.timing)
        pickMode(setup.data.mode)
        keepSetupName(setup.name)
    }

    suspend fun refreshSetups() = keepSetups(api.setups())

    suspend fun save(name: String, replace: Boolean): Setup {
        val setup = api.save(name, current, replace)
        keepSetups(setups.filter { it.id != setup.id } + setup)
        keepSetupName(setup.name)
        return setup
    }

    suspend fun delete(setup: Setup) {
        api.delete(setup.id)
        keepSetups(setups.filter { it.id != setup.id })
    }

    /** After one sign-in the app also opens without internet: the sounds and the kit do not need it. */
    fun enter(session: Api.Session) {
        api.token = session.token
        keep("token", session.token)
        email = session.email
        keep("email", session.email)
    }

    fun forget() {
        api.token = null
        keep("token", null)
        keepSetups(emptyList())
        email = null
        keep("email", null)
    }
}
