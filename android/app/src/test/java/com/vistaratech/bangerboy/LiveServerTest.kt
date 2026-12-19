package com.vistaratech.bangerboy

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Talks to the real server the APK is built for. Skipped unless BANGERBOY_EMAIL and BANGERBOY_PASSWORD
 * are set. It saves one setup and deletes it again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
class LiveServerTest {
    private val email = System.getenv("BANGERBOY_EMAIL")
    private val password = System.getenv("BANGERBOY_PASSWORD")

    @Test
    fun signInSaveLoadDelete() = runBlocking {
        assumeTrue(email != null && password != null)
        val api = Api(BuildConfig.SERVER)

        val session = api.signIn(" ${email!!.uppercase()}", password!!)
        assertEquals(email, session.email)
        api.token = session.token
        api.checkSession()

        val data = SetupData(mapOf("uzi" to Timing(periodMs = 70, onMs = 30)), Mode.Burst)
        val saved = api.save("zz app test", data, replace = true)
        try {
            assertEquals(data, api.setups().first { it.id == saved.id }.data)
            assertEquals(409, statusOf { api.save("ZZ APP TEST", data, replace = false) })
        } finally {
            api.delete(saved.id)
        }
        assertFalse(api.setups().any { it.id == saved.id })

        api.signOut()
        assertEquals(401, statusOf { api.setups() })
    }

    @Test
    fun noInternet() = runBlocking {
        assertEquals(0, statusOf { Api("http://127.0.0.1:9").checkSession() })
    }

    private suspend fun statusOf(work: suspend () -> Unit): Int {
        try {
            work()
        } catch (e: ApiError) {
            assertTrue(e.message!!.isNotEmpty())
            return e.status
        }
        fail("This should have been refused")
        return -1
    }
}
