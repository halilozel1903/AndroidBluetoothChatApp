package com.halil.ozel.bluetoothchatapp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val links = PipeLink.pair(Peer("Pixel", "A"), Peer("Galaxy", "B"))
    private val pixel by lazy { ChatViewModel(links.first) }
    private val galaxy by lazy { ChatViewModel(links.second) }

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun ChatViewModel.await(condition: (ChatState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    private suspend fun connect() {
        pixel.listen()
        galaxy.refreshPeers()
        galaxy.connect(galaxy.state.value.pairedPeers.single())
        pixel.await { it.status == Status.Connected }
        galaxy.await { it.status == Status.Connected }
    }

    @Test
    fun `messages go both ways`() = runBlocking {
        connect()
        assertEquals("Galaxy", pixel.state.value.peer?.name)
        assertEquals("Pixel", galaxy.state.value.peer?.name)

        galaxy.send(" Hello ")
        pixel.await { it.messages == listOf(Message("Hello", isMine = false)) }
        pixel.send("Hi")
        galaxy.await { it.messages == listOf(Message("Hello", isMine = true), Message("Hi", isMine = false)) }
        Unit
    }

    @Test
    fun `nobody is waiting`() = runBlocking {
        galaxy.connect(Peer("Pixel", "A"))
        assertEquals(Status.Failed, galaxy.state.value.status)
        assertEquals("Pixel", galaxy.state.value.peer?.name)
    }

    @Test
    fun `the other phone sees that the chat is over`() = runBlocking {
        connect()
        galaxy.send("Bye")
        pixel.await { it.messages.size == 1 }
        galaxy.leave()
        assertEquals(Status.Idle, galaxy.state.value.status)
        assertEquals(1, pixel.await { it.status == Status.Disconnected }.messages.size)
    }

    @Test
    fun `a second chat starts without the old messages`() = runBlocking {
        connect()
        galaxy.send("First chat")
        pixel.await { it.messages.size == 1 }
        galaxy.leave()
        pixel.await { it.status == Status.Disconnected }
        connect()
        pixel.send("Second chat")
        assertEquals(listOf(Message("Second chat", isMine = false)), galaxy.await { it.messages.isNotEmpty() }.messages)
    }

    @Test
    fun `empty messages are not sent`() = runBlocking {
        connect()
        galaxy.send("   ")
        assertEquals(emptyList<Message>(), galaxy.state.value.messages)
    }
}
