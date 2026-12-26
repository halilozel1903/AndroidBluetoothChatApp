package com.halil.ozel.bluetoothchatapp

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/** Makes sure that Bluetooth can be used, and then shows the chat. */
class MainActivity : ComponentActivity() {

    private val adapter: BluetoothAdapter? by lazy { getSystemService(BluetoothManager::class.java)?.adapter }
    private val chat: ChatViewModel by viewModels {
        viewModelFactory { initializer { ChatViewModel(BluetoothLink(checkNotNull(adapter))) } }
    }
    private var access by mutableStateOf(Access.NoPermission)

    private val requestPermission = registerForActivityResult(RequestPermission()) { granted ->
        updateAccess()
        // After a second "no" the system doesn't show its dialog anymore. The settings of the app still work.
        if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        }
    }
    private val turnOnBluetooth = registerForActivityResult(StartActivityForResult()) { updateAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChatTheme {
                if (access == Access.Ready) {
                    ChatApp(chat, onPair = { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) })
                } else {
                    AccessScreen(access, onFix = ::fixAccess)
                }
            }
        }
    }

    /** The user can come back from the settings with another phone paired, or with Bluetooth turned off. */
    override fun onResume() {
        super.onResume()
        updateAccess()
    }

    private fun updateAccess() {
        val adapter = adapter
        access = when {
            adapter == null -> Access.NoBluetooth
            !hasPermission() -> Access.NoPermission
            !adapter.isEnabled -> Access.BluetoothOff
            else -> Access.Ready
        }
        if (access == Access.Ready) chat.refreshPeers()
    }

    private fun fixAccess() {
        when (access) {
            Access.NoPermission -> requestPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
            Access.BluetoothOff -> turnOnBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            Access.NoBluetooth, Access.Ready -> Unit
        }
    }

    /** Before Android 12 the permission is granted at installation. */
    private fun hasPermission() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
}

enum class Access { NoBluetooth, NoPermission, BluetoothOff, Ready }
