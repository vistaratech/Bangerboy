package com.vistaratech.bangerboy

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/** Uses the real screens the way a person does, with a pretend server. Saves pictures in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class ScreensTest {
    @get:Rule
    val ui = createAndroidComposeRule<ComponentActivity>()

    private class FakeApi : Api("") {
        val saved = mutableListOf<Setup>()
        var offline = false
        var ended = false
        private var nextId = 1

        private fun reach() {
            if (offline) throw ApiError("No internet. Check your connection and try again.", 0)
            if (ended) throw ApiError("Sign in again.", 401)
        }

        override suspend fun signIn(email: String, password: String): Session {
            if (password != "good") throw ApiError("Wrong email or password.", 401)
            return Session(email, "token")
        }

        override suspend fun checkSession() = reach()
        override suspend fun signOut() = reach()
        override suspend fun setups(): List<Setup> {
            reach()
            return saved.toList()
        }

        override suspend fun save(name: String, data: SetupData, replace: Boolean): Setup {
            reach()
            val old = saved.firstOrNull { it.name.equals(name, true) }
            if (old != null && !replace) throw ApiError("You already have a setup called $name.", 409)
            return Setup(old?.id ?: nextId++, name, data).also {
                saved.remove(old)
                saved += it
            }
        }

        override suspend fun delete(id: Int) {
            reach()
            saved.removeAll { it.id == id }
        }
    }

    private val app = RuntimeEnvironment.getApplication()
    private val api = FakeApi()
    private lateinit var store: Store
    private lateinit var kit: KitLink
    private lateinit var blaster: Blaster
    private var connects = 0

    @Before
    fun prepare() {
        kit = KitLink(app)
        blaster = Blaster(kit) { SoundEngine(app, it) }
        blaster.sound.load(GUNS)
    }

    private fun open(signedIn: Boolean) {
        store = Store(app, api)
        if (signedIn) store.enter(Api.Session("me@test.dev", "token"))
        ui.setContent { Root(store, kit, blaster) { connects++ } }
    }

    private fun picture(name: String) {
        ui.waitForIdle()
        val view = ui.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { view.draw(Canvas(bitmap)) }
        val dir = File(System.getProperty("screens.dir")!!).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun byLabel(label: String) = ui.onNodeWithContentDescription(label)
    private fun byText(text: String) = ui.onNodeWithText(text)
    private fun type(label: String, text: String) = byLabel(label).performScrollTo().performTextReplacement(text)

    /** Letter by letter, as on a phone. */
    private fun typeSlowly(label: String, text: String) = (1..text.length).forEach { type(label, text.take(it)) }
    private fun press(label: String) = byLabel(label).performScrollTo().performClick()
    private fun has(text: String) = ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    /** Stands in for the audio thread. */
    private fun play(ms: Int) {
        val block = FloatArray(192)
        repeat(ms / 4) {
            blaster.sound.mixer.mix(block)
            ShadowLooper.idleMainLooper(4, TimeUnit.MILLISECONDS)
        }
        ui.waitForIdle()
    }

    @Test
    fun signIn() {
        open(signedIn = false)
        assertFalse(has("AK-47."))
        assertFalse("the app never asks for a link", has("Website link"))
        picture("1-login")

        byLabel("Sign in").performTouchInput { down(center); up() }
        byText("Enter your email and password.").assertIsDisplayed()
        type("Email", "me@test.dev")
        type("Password", "bad")
        press("Sign in")
        picture("2-login-wrong")
        byText("Wrong email or password.").assertIsDisplayed()

        typeSlowly("Password", "good")
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        byLabel("Sign in").performTouchInput { down(center); up() }
        ui.mainClock.advanceTimeBy(440)
        picture("3-burst")
        ui.mainClock.advanceTimeBy(BURST_MS + 520L)
        picture("4-entrance")
        ui.mainClock.autoAdvance = true
        byText("AK-47.").assertIsDisplayed()
        assertEquals("me@test.dev", store.email)
        picture("5-main")
        assertEquals("remembered after a restart", "me@test.dev", Store(app, api).email)
    }

    @Test
    fun fire() {
        open(signedIn = true)
        val key = byLabel("Hold to fire AK-47")
        key.performTouchInput { down(center) }
        play(250)
        assertEquals(3, blaster.shot)
        ui.mainClock.autoAdvance = false
        play(60)
        ui.mainClock.advanceTimeByFrame()
        ui.mainClock.autoAdvance = true
        play(700)
        key.performTouchInput { up() }
        play(60)
        assertEquals("held for 1010 ms at 100 ms a shot", 11, blaster.shot)
        play(900)
        assertEquals("nothing fires after letting go", 0, blaster.shot)

        ui.onNodeWithText("M416").performClick().assertIsSelected()
        byText("Single").performClick()
        byLabel("Tap to fire M416").performTouchInput { down(center); up() }
        play(60)
        assertEquals(1, blaster.shot)

        ui.onNodeWithText("AWM").performScrollTo().performClick()
        ui.onNodeWithText("Single").performScrollTo().assertIsSelected()
        byLabel("Tap to fire AWM").assertExists()
        byLabel("Connect $KIT").performScrollTo().performClick()
        assertEquals(1, connects)
        picture("6-main-awm")
    }

    @Test
    fun settings() {
        open(signedIn = true)
        press("Settings")
        picture("7-settings")
        type("Time between shots", "200")
        type("ON time", "80")
        type("Shots in one pull", "5")
        assertEquals(Triple(200, 80, 5), store.gun.run { Triple(periodMs, onMs, mag) })
        assertTrue(has("300 shots a minute"))
        press("Time between shots: 1 more")
        assertEquals(201, store.gun.periodMs)
        press("Time between shots: 1 less")
        byLabel("ON time slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        assertEquals("a longer ON time moves the shots apart", 1000 to 1018, store.gun.run { onMs to periodMs })
        type("ON time", "80")
        type("Time between shots", "200")

        type("Setup name", "  Stage   show ")
        byText("Save").performScrollTo().performClick()
        assertTrue(has("Saved Stage show.") && has("In use") && has("Replace"))
        press("Delete Stage show")
        assertTrue(has("Delete this setup for good?"))
        byText("Cancel").performClick()
        picture("8-setups")

        // Change something, then load: the app asks before it throws the change away.
        type("Shots in one pull", "9")
        byLabel("Load Stage show").performScrollTo().performClick()
        assertTrue(has("The timing you have now is not saved. Load anyway?"))
        assertEquals(9, store.gun.mag)
        byText("Load").performClick()
        assertEquals(5, store.gun.mag)

        // Without internet a save says so, and saved setups still load.
        api.offline = true
        typeSlowly("Setup name", "Practice")
        byText("Save").performScrollTo().performClick()
        assertTrue(has("No internet. Check your connection and try again."))
        api.offline = false
        byText("Save").performScrollTo().performClick()
        assertEquals(listOf("Practice", "Stage show"), store.setups.map { it.name })

        byText("Night").performScrollTo().performClick().assertIsSelected()
        picture("9-themes-night")
        assertEquals("night", Store(app, api).theme.id)
        byText("Done").performScrollTo().performClick()
        picture("10-main-night")
        press("Settings")
        byText("Sign out").performScrollTo().performClick()
        byLabel("Email").assertExists()
        assertNull(Store(app, api).email)
        picture("11-login-night")
    }

    @Test
    fun endedSessionGoesBackToSignIn() {
        api.ended = true
        open(signedIn = true)
        byLabel("Email").assertExists()
    }

    @Test
    fun opensWithoutInternet() {
        api.offline = true
        open(signedIn = true)
        byText("AK-47.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f)
    fun smallPhoneWithLargeText() {
        open(signedIn = true)
        picture("12-small-main")
        press("Settings")
        picture("13-small-settings")
    }
}
