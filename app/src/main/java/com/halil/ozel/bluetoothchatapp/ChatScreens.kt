package com.halil.ozel.bluetoothchatapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ChatApp(chat: ChatViewModel, onPair: () -> Unit) {
    val state by chat.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.status != Status.Idle) { chat.leave() }
    when (state.status) {
        Status.Idle -> DevicesScreen(state.pairedPeers, onListen = chat::listen, onConnect = chat::connect, onPair)
        Status.Listening, Status.Connecting, Status.Failed -> ConnectingScreen(
            state,
            onRetry = { state.peer?.let(chat::connect) ?: chat.listen() },
            onCancel = chat::leave,
        )
        Status.Connected, Status.Disconnected -> ChatScreen(state, onSend = chat::send, onLeave = chat::leave)
    }
}

/** Tells what is missing before the app can use Bluetooth. */
@Composable
fun AccessScreen(access: Access, onFix: () -> Unit) {
    Notice(
        text = stringResource(
            when (access) {
                Access.NoBluetooth -> R.string.no_bluetooth
                Access.NoPermission -> R.string.no_permission
                else -> R.string.bluetooth_off
            }
        ),
    ) {
        if (access != Access.NoBluetooth) {
            Button(onFix) {
                Text(stringResource(if (access == Access.NoPermission) R.string.allow else R.string.turn_on))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevicesScreen(
    peers: List<Peer>,
    onListen: () -> Unit,
    onConnect: (Peer) -> Unit,
    onPair: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        LazyColumn(contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.how_to_listen))
                    Button(onListen, Modifier.fillMaxWidth()) { Text(stringResource(R.string.listen)) }
                }
                HorizontalDivider()
                Text(
                    stringResource(if (peers.isEmpty()) R.string.no_devices else R.string.how_to_connect),
                    Modifier.padding(16.dp),
                )
            }
            items(peers, key = { it.address }) { peer ->
                ListItem(
                    modifier = Modifier.clickable { onConnect(peer) },
                    supportingContent = { Text(peer.address) },
                ) {
                    Text(peer.name)
                }
            }
            item {
                OutlinedButton(onPair, Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.pair)) }
            }
        }
    }
}

@Composable
private fun ConnectingScreen(state: ChatState, onRetry: () -> Unit, onCancel: () -> Unit) {
    val name = state.peer?.name.orEmpty()
    Notice(
        text = when {
            state.status == Status.Listening -> stringResource(R.string.listening)
            state.status == Status.Connecting -> stringResource(R.string.connecting, name)
            state.peer == null -> stringResource(R.string.listening_failed)
            else -> stringResource(R.string.connecting_failed, name)
        },
    ) {
        if (state.status == Status.Failed) {
            Button(onRetry) { Text(stringResource(R.string.try_again)) }
        } else {
            CircularProgressIndicator()
        }
        TextButton(onCancel) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun Notice(text: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(state: ChatState, onSend: (String) -> Unit, onLeave: () -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) list.animateScrollToItem(state.messages.lastIndex)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.peer?.name.orEmpty())
                        Text(
                            stringResource(
                                if (state.status == Status.Connected) R.string.connected else R.string.disconnected
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                actions = { TextButton(onLeave) { Text(stringResource(R.string.leave)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = list,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.messages) { Bubble(it) }
            }
            if (state.status == Status.Connected) {
                MessageField(onSend)
            } else {
                Text(
                    stringResource(R.string.chat_ended),
                    Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Bubble(message: Message) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), if (message.isMine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (message.isMine) colors.primary else colors.surfaceVariant,
            contentColor = if (message.isMine) colors.onPrimary else colors.onSurfaceVariant,
        ) {
            Text(message.text, Modifier.widthIn(max = 280.dp).padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

@Composable
private fun MessageField(onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun send() {
        onSend(text)
        text = ""
    }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.message)) },
            shape = RoundedCornerShape(28.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Send,
            ),
            keyboardActions = KeyboardActions(onSend = { send() }),
        )
        Button(::send, enabled = text.isNotBlank()) { Text(stringResource(R.string.send)) }
    }
}
