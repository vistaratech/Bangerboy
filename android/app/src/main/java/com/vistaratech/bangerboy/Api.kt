package com.vistaratech.bangerboy

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** [status] is the HTTP status, or 0 when the server could not be reached. */
class ApiError(message: String, val status: Int) : Exception(message)

/** Talks to app/api on the server. The database address and password are only there, never in this app. */
open class Api(private val server: String) {
    @Volatile
    var token: String? = null

    class Session(val email: String, val token: String)

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val (status, text) = try {
                send(method, path, body)
            } catch (_: IOException) {
                throw ApiError("No internet. Check your connection and try again.", 0)
            }
            val json = try {
                JSONObject(text)
            } catch (_: JSONException) {
                null
            }
            if (status >= 400 || json == null) {
                throw ApiError(
                    json?.optString("error")?.ifEmpty { null } ?: "The server did not answer. Try again.",
                    if (status >= 400) status else 502,
                )
            }
            json
        }

    private fun send(method: String, path: String, body: JSONObject?): Pair<Int, String> {
        val http = URL(server + path).openConnection() as HttpURLConnection
        http.requestMethod = method
        http.connectTimeout = 10_000
        http.readTimeout = 20_000
        http.setRequestProperty("x-bangerboy-app", "1")
        token?.let { http.setRequestProperty("authorization", "Bearer $it") }
        if (body != null) {
            http.doOutput = true
            http.setRequestProperty("content-type", "application/json")
            http.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = http.responseCode
        val stream = if (code < 400) http.inputStream else http.errorStream
        return code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
    }

    open suspend fun signIn(email: String, password: String): Session {
        val json = call("POST", "/api/session", JSONObject().put("email", email).put("password", password))
        return Session(json.getString("email"), json.getString("token"))
    }

    /** Throws an [ApiError] with status 401 when the session has ended. */
    open suspend fun checkSession() {
        call("GET", "/api/session")
    }

    open suspend fun signOut() {
        call("DELETE", "/api/session")
    }

    open suspend fun setups(): List<Setup> = setupsFrom(call("GET", "/api/setups").getJSONArray("setups"))

    open suspend fun save(name: String, data: SetupData, replace: Boolean): Setup {
        val body = JSONObject().put("name", name).put("replace", replace).put("data", data.toJson())
        return setupFrom(call("POST", "/api/setups", body).getJSONObject("setup"))
    }

    open suspend fun delete(id: Int) {
        call("DELETE", "/api/setups?id=$id")
    }
}

// ---------- JSON, in the same shape the website uses ----------

fun timingToJson(timing: Map<String, Timing>) = JSONObject().also { all ->
    for ((id, t) in timing) {
        val one = JSONObject()
        t.periodMs?.let { one.put("periodMs", it) }
        t.onMs?.let { one.put("onMs", it) }
        t.mag?.let { one.put("mag", it) }
        all.put(id, one)
    }
}

private fun JSONObject.number(key: String) = if (has(key)) optInt(key) else null

fun timingFrom(json: JSONObject?): Map<String, Timing> = GUNS.mapNotNull { gun ->
    json?.optJSONObject(gun.id)?.let { gun.id to Timing(it.number("periodMs"), it.number("onMs"), it.number("mag")) }
}.toMap()

fun SetupData.toJson(): JSONObject = JSONObject().put("timing", timingToJson(timing)).put("mode", mode.id)

fun setupFrom(json: JSONObject): Setup {
    val data = json.getJSONObject("data")
    return Setup(
        json.getInt("id"), json.getString("name"),
        SetupData(timingFrom(data.optJSONObject("timing")), Mode.of(data.optString("mode"))),
    )
}

fun setupsFrom(json: JSONArray): List<Setup> = List(json.length()) { setupFrom(json.getJSONObject(it)) }

fun List<Setup>.toJson() = JSONArray().also { all ->
    forEach { all.put(JSONObject().put("id", it.id).put("name", it.name).put("data", it.data.toJson())) }
}
