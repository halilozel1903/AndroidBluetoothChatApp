package com.halil.ozel.bluetoothchatapp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Talks to the other phone with Bluetooth Classic (RFCOMM). [MainActivity] asks for the permission first. */
@SuppressLint("MissingPermission")
class BluetoothLink(private val adapter: BluetoothAdapter) : ChatLink {

    override fun pairedPeers(): List<Peer> =
        adapter.bondedDevices.orEmpty().map { it.toPeer() }.sortedBy { it.name.lowercase() }

    override suspend fun listen(): Connection {
        val server = withContext(Dispatchers.IO) {
            adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_ID)
        }
        // One phone is enough, so the server closes after the first one.
        return server.use { blocking(it) { server.accept().toConnection() } }
    }

    override suspend fun connect(peer: Peer): Connection {
        val socket = withContext(Dispatchers.IO) {
            adapter.getRemoteDevice(peer.address).createRfcommSocketToServiceRecord(SERVICE_ID)
        }
        try {
            return blocking(socket) {
                socket.connect()
                socket.toConnection()
            }
        } catch (e: IOException) {
            socket.close()
            throw e
        }
    }

    /**
     * Runs a call that blocks its thread. Cancelling the coroutine closes [resource], and that is the only way to
     * end `accept` and `connect`: they ignore a thread interrupt.
     */
    private suspend fun <T> blocking(resource: Closeable, block: () -> T): T =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { resource.close() }
            Dispatchers.IO.dispatch(continuation.context) { continuation.resumeWith(runCatching(block)) }
        }

    private fun BluetoothSocket.toConnection() =
        Connection(remoteDevice.toPeer(), inputStream, outputStream, onClose = ::close)

    private fun BluetoothDevice.toPeer() = Peer(name ?: address, address)

    private companion object {
        const val SERVICE_NAME = "BluetoothChatApp"

        // Both phones use the same id. This is how one finds the service of the other.
        val SERVICE_ID: UUID = UUID.fromString("7b0d5c1e-6f0a-4c56-9a3c-2f4b8f0f2a10")
    }
}
