package org.example.demo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun OasisMessage.Display(
    replyCallback: ((OasisMessage) -> Unit)?
) {

    val isMe = this.from == null

    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isMe) 16.dp else 4.dp,
        bottomEnd = if (isMe) 4.dp else 16.dp
    )

    val bubbleColor = if (isMe) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (isMe && replyCallback != null) {
            TextButton(onClick = { replyCallback(this@Display) }) { Text("Reply") }
        }

        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMe) {
                    Text(
                        text = this@Display.from,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                }

                for (bodypart in bodyParts) {
                    when (bodypart) {
                        is OasisMessageBody.Text -> Text(
                            text = bodypart.text,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        is OasisMessageBody.Reply -> Row(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .height(IntrinsicSize.Min)
                        ) {
                            VerticalDivider(
                                color = MaterialTheme.colorScheme.primary,
                                thickness = 2.dp,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Column {
                                Text(
                                    text = bodypart.fallbackFrom ?: "Unknown Sender",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = bodypart.fallbackText ?: "No Fallback",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isMe && replyCallback != null) {
            TextButton(onClick = { replyCallback(this@Display) }) { Text("Reply") }
        }
    }
}

@Composable
fun RenderTextBox(
    chatJid: String,
    initialDraft: String,
    onSaveDraft: (String) -> Unit,
    onSend: (String) -> Unit
) {

    Row(modifier = Modifier.fillMaxWidth()) {

        var sendBoxContent by remember { mutableStateOf(initialDraft) }

        LaunchedEffect(chatJid) {
            @OptIn(FlowPreview::class)
            snapshotFlow { sendBoxContent }
                .drop(1) // skip the initialDraft we just loaded
                .debounce(300.milliseconds)
                .collect { draft -> onSaveDraft(draft) }
        }

        DisposableEffect(chatJid) { onDispose { onSaveDraft(sendBoxContent) } }

        fun sendTheBullshit() {
            val hold = sendBoxContent
            sendBoxContent = ""
            onSend(hold)
        }

        // Input Area (Text field + Send button would go here)
        OutlinedTextField(
            value = sendBoxContent,
            onValueChange = {
                sendBoxContent = it
            },
            modifier = Modifier
                .weight(1f)
//                                .fillMaxWidth()
                .padding(16.dp)
                .onPreviewKeyEvent {
                    if (
                        it.type == KeyEventType.KeyDown &&
                        it.key == Key.Enter &&
                        !(it.isShiftPressed || it.isCtrlPressed)
                    ) {
                        sendTheBullshit()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                },
            placeholder = { Text("Type a message...") }
        )

        // send button
        Button(
            onClick = { sendTheBullshit() },
            shape = MaterialTheme.shapes.medium,
            content = { Text("Send message") },
            enabled = sendBoxContent != ""
        )
    }
}

@Composable
fun Chat.Display(
    initialDraft: String,
    onSaveDraft: (String) -> Unit,
    onSend: (String) -> Unit,
    setReplyCallback: (OasisMessage?) -> Unit
) {
    // "chat" ui
    Column(modifier = Modifier.fillMaxSize()) {

        // Header
        Text(
            text = prettyName,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp)
        )
        HorizontalDivider()

        // Message List
        // reverseLayout = true forces the list to start from the bottom
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true
        ) {

            // When using reverseLayout, feed the items in reverse order
            // so the newest message stays at the absolute bottom.
            items(items = messages.asReversed(), key = { it.internalID }) { msg ->
//                println("working on message ${msg.id}")

                msg.Display(setReplyCallback)
            }
        }

        // little in reply to ui box
        if (replyingTo != null) {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                // this is ass but works for now
                Button(
                    onClick = { setReplyCallback(null) },
                    shape = MaterialTheme.shapes.medium,
                    content = { Text("❌") },
                    enabled = true
                )
                VerticalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
                replyingTo.Display(null)
            }
        }

        RenderTextBox(
            this@Display.jid,
            initialDraft,
            onSaveDraft,
            onSend,
        )

    }
}

@Composable
fun renderChatList(chatList: List<Chat>, selectCallback: (String?) -> Unit, newChatCallback: () -> Unit) {
    // LEFT PANE: Chat List (Sidebar)
    Surface(
        modifier = Modifier.width(250.dp).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {

            // 1. A single item for the top button
            item {
                Button(
                    onClick = newChatCallback,
                    shape = MaterialTheme.shapes.medium,
                    content = { Text("Send message") },
                    enabled = true,
                    // Added some padding so it sits nicely in the sidebar
                    modifier = Modifier.padding(16.dp).fillMaxWidth()
                )
            }

            // 2. Iterate directly over the chats list
            // (Make sure to import androidx.compose.foundation.lazy.items)
            items(items = chatList, key = { pair -> pair.jid }) { chat ->
                Text(
                    text = chat.prettyName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectCallback(chat.jid) } // Update state on click
                        .padding(16.dp)
                )
            }

        }
    }
}

@Composable
fun App(state: AppState) {
    var showJoinDialogue by remember { mutableStateOf(false) }

    // The main horizontal split
    Row(modifier = Modifier.fillMaxSize()) {
        val chats = state.chats.collectAsStateWithLifecycle().value
        val chatList = remember(chats) {
            chats.values.toList()
        }

        renderChatList(
            chatList,
            selectCallback = { chat -> state.openChatJid.update { chat } },
            newChatCallback = {
                println("user would like to start a new chat")
                showJoinDialogue = true
            }
        )

        val openChatKey = state.openChatJid.collectAsStateWithLifecycle().value
        val openChat = if (openChatKey != null) chats[openChatKey] else null

        // RIGHT PANE: Chat View (Messages)
        // weight(1f) tells this box to fill all remaining horizontal space
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (openChat == null) {
                // Progressive disclosure: show a placeholder until a chat is selected
                Text("Select a chat to start messaging", modifier = Modifier.padding(24.dp))
            } else {
                val jid = openChat.jid
                val initialDraft = remember(jid) {
                    state.chatDrafts.value[jid] ?: ""
                }

                key(openChat.jid) {
                    openChat.Display(
                        initialDraft = initialDraft,
                        onSaveDraft = { draft: String? ->
                            state.chatDrafts.update { current ->
                                when {
                                    current[jid] == draft -> current
                                    draft.isNullOrEmpty() -> current - jid
                                    else -> current + (jid to draft)
                                }
                            }
                        },
                        onSend = { text ->
                            val om = oasisMessageFromChat(
                                text,
                                openChat,
                                state.accounts["Default"]!!.userJID,
                                state.generateRandomString()
                            )
                            state.sendMessage(om)
                            state.chatDrafts.update { it - jid }
                        },
                        setReplyCallback = { msg ->
                            state.chats.update { cs ->
                                val currentChat = cs[jid] ?: return@update cs
                                cs + (jid to currentChat.copyWithReplyToMessage(msg))
                            }
                        },
                    )
                }
            }
        }
    }


    if (showJoinDialogue) Dialog(onDismissRequest = { println("dismissed"); showJoinDialogue = false }) {
        var joinAddr by remember { mutableStateOf("") }
        var isMuc by remember { mutableStateOf(false) }
        Surface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Join Chat")
                OutlinedTextField(
                    value = joinAddr,
                    onValueChange = {
                        joinAddr = it
                    },
                    modifier = Modifier
//                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    placeholder = { Text("Enter the JID you would like to message") }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isMuc = !isMuc },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isMuc,
                        onCheckedChange = { isMuc = it }
                    )
                    Text("Is MUC?")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = { showJoinDialogue = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        state.chats.update {
                            it + (joinAddr to Chat(
                                joinAddr, joinAddr,
                                if (isMuc) ChatDetails.Muc(myNick = "foo") else ChatDetails.Direct()
                            ))
                        }
                        state.openChatJid.update { joinAddr }
                        showJoinDialogue = false

                        state.joinMUC(jid = joinAddr)

                    }) { Text("OK") }
                }
            }
        }
    }


}