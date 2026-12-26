package com.halil.ozel.bluetoothchatapp

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MessageStreamTest {
    private fun bytesOf(vararg texts: String): ByteArray {
        val output = ByteArrayOutputStream()
        val stream = MessageStream(ByteArrayInputStream(ByteArray(0)), output)
        texts.forEach(stream::write)
        return output.toByteArray()
    }

    private fun reader(input: InputStream) = MessageStream(input, ByteArrayOutputStream())

    @Test
    fun `two messages that arrive together stay apart`() {
        val stream = reader(ByteArrayInputStream(bytesOf("Hello", "How are you?")))
        assertEquals("Hello", stream.read())
        assertEquals("How are you?", stream.read())
        assertNull(stream.read())
    }

    @Test
    fun `a message that arrives byte by byte stays whole`() {
        val slow = object : InputStream() {
            private val bytes = ByteArrayInputStream(bytesOf("Günaydın 👋"))
            override fun read() = bytes.read()
            override fun read(buffer: ByteArray, offset: Int, length: Int) = bytes.read(buffer, offset, 1)
        }
        assertEquals("Günaydın 👋", reader(slow).read())
    }

    @Test
    fun `a connection that ends inside a message is an error`() {
        val half = bytesOf("Hello").copyOf(6)
        assertThrows(IOException::class.java) { reader(ByteArrayInputStream(half)).read() }
    }

    @Test
    fun `bytes of another app are refused`() {
        assertThrows(IOException::class.java) { reader(ByteArrayInputStream("GET / HTTP/1.1".toByteArray())).read() }
    }
}
