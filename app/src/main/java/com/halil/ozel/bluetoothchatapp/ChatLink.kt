package com.halil.ozel.bluetoothchatapp

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

/** A phone that is paired with this one. */
data class Peer(val name: String, val address: String)

/** An open connection to the other phone. */
class Connection(
    val peer: Peer,
    val input: InputStream,
    val output: OutputStream,
    private val onClose: () -> Unit,
) : Closeable {
    override fun close() = onClose()
}

/** The ways to reach another phone. The app uses [BluetoothLink], and the tests use a pipe. */
interface ChatLink {
    fun pairedPeers(): List<Peer>

    /** Waits until another phone connects. */
    suspend fun listen(): Connection

    /** Connects to a phone that is listening. */
    suspend fun connect(peer: Peer): Connection
}
