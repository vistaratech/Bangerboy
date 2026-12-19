package com.vistaratech.bangerboy

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** The big B key signs in. [onSignedIn] gets the session and where the key's face is on the screen. */
@Composable
fun Login(api: Api, onSignedIn: (Api.Session, Rect) -> Unit) {
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var held by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var key by remember { mutableStateOf(Rect.Zero) }

    val arrive = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrive.arrive() }
    // A function, so the key always checks what is in the boxes now, not what was there before.
    fun ready() = email.isNotBlank() && password.isNotEmpty()
    LaunchedEffect(ready()) { if (ready()) hop.hop() }

    fun submit() {
        if (busy) return
        if (!ready()) {
            error = "Enter your email and password."
            scope.launch { shake.shakeNo() }
            return
        }
        focus.clearFocus()
        busy = true
        error = null
        scope.launch {
            try {
                // The key stays down while the colours burst out of it.
                onSignedIn(api.signIn(email.trim(), password), keyFace(key))
            } catch (e: ApiError) {
                error = e.message
                busy = false
                shake.shakeNo()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Gun sounds + $KIT")
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Keycap(
                held || busy, legend("B", if (busy) "WAIT" else "SIGN IN"),
                Modifier.size(216.dp)
                    .onGloballyPositioned { key = it.boundsInRoot() }
                    .graphicsLayer {
                        dropIn(arrive.value)
                        translationX += shake.value * density
                        translationY -= hop.value * 16 * density
                        rotationZ += hop.value * 5
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Sign in"
                        onClick { submit(); true }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                tryAwaitRelease()
                                held = false
                            },
                            onTap = { submit() },
                        )
                    },
            )
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().graphicsLayer {
                    alpha = arrive.value.coerceIn(0f, 1f)
                    translationY = (1 - arrive.value) * 28 * density
                },
                Arrangement.spacedBy(16.dp),
            ) {
                Txt("BANGERBOY.", Type.display(66), Modifier.semantics { heading() }, maxLines = 1)
                Field(
                    "Email", email, keyboard = KeyboardType.Email, action = ImeAction.Next,
                    autofill = ContentType.Username,
                ) { email = it }
                Field(
                    "Password", password, password = true, keyboard = KeyboardType.Password, action = ImeAction.Go,
                    autofill = ContentType.Password, onAction = { submit() },
                ) { password = it }
                // Keeps its height when empty, so the key does not move under the thumb.
                Box(Modifier.heightIn(min = 64.dp)) { error?.let { Message(it, bad = true) } }
            }
        }
    }
}
