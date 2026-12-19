package com.vistaratech.bangerboy

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.app.Activity
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Color
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlin.concurrent.thread

class BangerboyApp : Application() {
    lateinit var store: Store
        private set
    lateinit var kit: KitLink
        private set
    lateinit var blaster: Blaster
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this, Api(BuildConfig.SERVER))
        kit = KitLink(this)
        blaster = Blaster(kit) { SoundEngine(this, it) }
        thread(name = "bangerboy-load") { blaster.sound.load(GUNS) }
    }
}

class MainActivity : ComponentActivity() {
    private val app get() = application as BangerboyApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // before the first frame, so nothing jumps
        setContent {
            val dark = app.store.theme.dark
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    navigationBarStyle =
                        if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
            }
            Root(app.store, app.kit, app.blaster, rememberConnect(app.kit))
        }
    }

    override fun onStart() {
        super.onStart()
        app.blaster.sound.start()
    }

    /** Never leave the kit firing on a page the person cannot see. */
    override fun onStop() {
        app.blaster.ceaseFire()
        app.blaster.sound.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing) app.kit.disconnect()
        super.onDestroy()
    }
}

/** Asks for what Android needs first: permission, then Bluetooth switched on. Then it connects. */
@Composable
private fun rememberConnect(kit: KitLink): () -> Unit {
    val context = LocalContext.current
    val turnOn = rememberLauncherForActivityResult(StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) kit.connect() else kit.error = "Turn on Bluetooth, then connect again."
    }
    fun go() {
        val bluetooth = context.getSystemService(BluetoothManager::class.java)?.adapter
        when {
            bluetooth == null -> kit.error = "This phone has no Bluetooth."
            !bluetooth.isEnabled -> turnOn.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            !canSearch(context) -> kit.error = "Turn on Location. This Android version needs it to find Bluetooth devices."
            else -> kit.connect()
        }
    }

    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
        if (answers.values.all { it }) go()
        else kit.error = "Allow Bluetooth for Bangerboy in your phone settings, then connect again."
    }
    return {
        kit.error = null
        val needed =
            if (Build.VERSION.SDK_INT >= 31) arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
            else arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        if (needed.all { context.checkSelfPermission(it) == PERMISSION_GRANTED }) go() else ask.launch(needed)
    }
}

/** Android 9 to 11 find no Bluetooth devices while Location is off. */
private fun canSearch(context: Context) = Build.VERSION.SDK_INT !in 28..30 ||
    context.getSystemService(LocationManager::class.java)?.isLocationEnabled != false
