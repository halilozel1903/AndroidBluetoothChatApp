package com.halil.ozel.bluetoothchatapp

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Sends and receives whole messages over a stream of bytes.
 *
 * Bluetooth delivers bytes, not messages: one read can end in the middle of a letter or contain two messages.
 * Each message therefore starts with its length.
 */
class MessageStream(input: InputStream, output: OutputStream) {
    private val input = DataInputStream(input.buffered())
    private val output = DataOutputStream(output.buffered())

    @Throws(IOException::class)
    fun write(text: String) {
        val bytes = text.encodeToByteArray()
        require(bytes.size <= MAX_BYTES) { "The message is too long" }
        synchronized(output) {
            output.writeInt(bytes.size)
            output.write(bytes)
            output.flush()
        }
    }

    /** Waits for the next message. Returns null when the other side has closed the connection. */
    @Throws(IOException::class)
    fun read(): String? {
        val size = try {
            input.readInt()
        } catch (_: EOFException) {
            return null
        }
        if (size !in 0..MAX_BYTES) throw IOException("Not a message of this app")
        return ByteArray(size).also(input::readFully).decodeToString()
    }

    companion object {
        const val MAX_BYTES = 64 * 1024
    }
}
