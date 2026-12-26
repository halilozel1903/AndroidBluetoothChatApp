package com.halil.ozel.bluetoothchatapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Message(val text: String, val isMine: Boolean)

enum class Status { Idle, Listening, Connecting, Connected, Failed, Disconnected }

data class ChatState(
    val status: Status = Status.Idle,
    val peer: Peer? = null,
    val pairedPeers: List<Peer> = emptyList(),
    val messages: List<Message> = emptyList(),
)

/** Keeps the connection. It lives longer than the activity, so turning the phone doesn't end the chat. */
class ChatViewModel(
    private val link: ChatLink,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    private var job: Job? = null
    private var connection: Connection? = null
    private var outbox = Channel<String>(Channel.UNLIMITED)

    fun refreshPeers() {
        _state.update { it.copy(pairedPeers = link.pairedPeers()) }
    }

    fun listen() = open(Status.Listening, peer = null) { link.listen() }

    fun connect(peer: Peer) = open(Status.Connecting, peer) { link.connect(peer) }

    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || _state.value.status != Status.Connected) return
        outbox.trySend(message)
        _state.update { it.copy(messages = it.messages + Message(message, isMine = true)) }
    }

    /** Ends the chat, or stops waiting for one. */
    fun leave() {
        close()
        _state.update { ChatState(pairedPeers = it.pairedPeers) }
    }

    override fun onCleared() = close()

    private fun open(status: Status, peer: Peer?, connect: suspend () -> Connection) {
        close()
        _state.update { ChatState(status, peer, it.pairedPeers) }
        job = viewModelScope.launch {
            val opened = try {
                connect()
            } catch (_: IOException) {
                _state.update { it.copy(status = Status.Failed) }
                return@launch
            }
            connection = opened
            _state.update { it.copy(status = Status.Connected, peer = opened.peer) }
            exchangeMessages(opened)
        }
    }

    private suspend fun exchangeMessages(connection: Connection) {
        val stream = MessageStream(connection.input, connection.output)
        val writer = viewModelScope.launch(io) {
            try {
                for (text in outbox) stream.write(text)
            } catch (_: IOException) {
                // The reader below sees the end of the connection too.
                connection.close()
            }
        }
        try {
            while (true) {
                val text = withContext(io) { stream.read() } ?: break
                _state.update { it.copy(messages = it.messages + Message(text, isMine = false)) }
            }
        } catch (_: IOException) {
            // The other phone is out of reach.
        } finally {
            writer.cancel()
            connection.close()
        }
        _state.update { it.copy(status = Status.Disconnected) }
    }

    private fun close() {
        job?.cancel()
        // Closing the connection also ends a read that is waiting for bytes.
        connection?.close()
        connection = null
        outbox = Channel(Channel.UNLIMITED)
    }
}
