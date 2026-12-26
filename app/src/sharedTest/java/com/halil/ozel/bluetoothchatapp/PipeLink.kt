package com.halil.ozel.bluetoothchatapp

import java.io.IOException
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlinx.coroutines.CompletableDeferred

/** Connects two chats in one process, in place of two phones with Bluetooth. */
class PipeLink private constructor(private val me: Peer) : ChatLink {
    private lateinit var other: PipeLink
    private var waiting: CompletableDeferred<Connection>? = null

    override fun pairedPeers() = listOf(other.me)

    override suspend fun listen(): Connection {
        val connection = CompletableDeferred<Connection>()
        waiting = connection
        return connection.await()
    }

    override suspend fun connect(peer: Peer): Connection {
        val listener = other.waiting ?: throw IOException("${peer.name} is not waiting")
        other.waiting = null
        val toOther = PipedOutputStream()
        val toMe = PipedOutputStream()
        val fromMe = PipedInputStream(toOther)
        val fromOther = PipedInputStream(toMe)
        val close = {
            toOther.close()
            toMe.close()
        }
        listener.complete(Connection(me, fromMe, toMe, close))
        return Connection(peer, fromOther, toOther, close)
    }

    companion object {
        fun pair(first: Peer, second: Peer): Pair<PipeLink, PipeLink> {
            val a = PipeLink(first)
            val b = PipeLink(second)
            a.other = b
            b.other = a
            return a to b
        }
    }
}
