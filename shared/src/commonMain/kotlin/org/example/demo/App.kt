package org.example.demo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color.Companion.Red
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

var appState = MutableStateFlow<AppState?>(null)

fun readConfigFile(filePath: String): String {
    val path = Path(filePath)

    // Check if file exists
    if (!SystemFileSystem.exists(path)) {
        return "{}" // Return empty JSON or default state
    }

    // Read the entire file into a string
    return SystemFileSystem.source(path).buffered().use { source ->
        source.readString()
    }
}

//object AppState {
//    val openChat = MutableState
//}

@Composable
fun OasisMessage.Display(replyCallback: ((OasisMessage) -> Unit)?) {
//    println("Displaying, nested = $nested")

//    val replyToDisplay = repliedMessage

    // the message ui
    Column(modifier = Modifier.height(IntrinsicSize.Min)) {
        Text(
            text = "$from (to $to)",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).weight(1f)
        )

//        if (!nested && replyToDisplay != null) {

//        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).height(IntrinsicSize.Min)) {
                for (bodypart in bodyParts) {
                    when (bodypart) {
                        is OasisMessageBody.Text -> Text(bodypart.text)
                        is OasisMessageBody.Reply -> Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            VerticalDivider(
                                color = Red,
                                thickness = 2.dp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                            )
                            Column(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                Text(
                                    text = bodypart.fallbackFrom ?: "Unknown Sender",
                                )
                                Text(
                                    text = bodypart.fallbackText ?: "No Fallback, TODO",
                                )
                            }
                        }
                    }
                }
            }
            if (replyCallback != null) {
                Button(
                    onClick = {
                        replyCallback(this@Display)
                    },
                    shape = MaterialTheme.shapes.medium,
                    content = { Text("Reply") },
                    enabled = true
                )
            }
        }
    }

}

@Composable
fun RenderTextBox(sendCallback: (String) -> Unit) {


    Row(modifier = Modifier.fillMaxWidth()) {

        var sendBoxContent by remember { mutableStateOf("") }
        fun sendTheBullshit() {
            val hold = sendBoxContent
            sendBoxContent = ""
            sendCallback(hold)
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
                .onKeyEvent {
                    if (
                        it.type == KeyEventType.KeyUp &&
                        it.key == Key.Enter &&
                        !(it.isShiftPressed || it.isCtrlPressed)
                    ) {
                        sendTheBullshit()
                        return@onKeyEvent true
                    }
                    return@onKeyEvent false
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
fun Chat.Display(sendCallback: (OasisMessage) -> Unit) {
    // "chat" ui
    Column(modifier = Modifier.fillMaxSize()) {

        // Header
        Text(
            text = prettyName.collectAsStateWithLifecycle().value,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp)
        )
        HorizontalDivider()

        val messages = messages.collectAsStateWithLifecycle().value.reversed()

        // Message List
        // reverseLayout = true forces the list to start from the bottom
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true
        ) {
            println("redoing message list")

            // When using reverseLayout, feed the items in reverse order
            // so the newest message stays at the absolute bottom.

            // create the ui for each message
            items(items = messages, key = { it.id }) { msg ->
                println("working on message ${msg.id}")

                msg.Display {
                    val r = it
                    replyingTo.update { r }
                }
            }
        }

        // little in reply to ui box
        val replyMsg = replyingTo.collectAsStateWithLifecycle().value
        if (replyMsg != null) {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                // this is ass but works for now
                Button(
                    onClick = {
                        replyingTo.value = null
                    },
                    shape = MaterialTheme.shapes.medium,
                    content = { Text("❌") },
                    enabled = true
                )
                VerticalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
                replyMsg.Display(null)
            }
        }

        RenderTextBox {
//            val whatWeWantToSend = sendBoxContent
//            sendBoxContent = ""

            val chReply = replyingTo.value

            val r = if (chReply != null) ReplyToIdentifier(
                chReply.id,
                IDType.id,
                chReply.from!!
            ) else null

            val bodyParts = buildList<OasisMessageBody>(2) {
                if (chReply != null) {
                    add(
                        OasisMessageBody.Reply(
                            chReply.plaintextBody,
                            chReply.from,
                            chReply
                        )
                    )
                }
                add(
                    OasisMessageBody.Text(it)
                )
            }

            val om = OasisMessage(
                null,
                jid,
                Uuid.random().toString(),
                r,
                bodyParts,
                it
            )

            sendCallback.invoke(om)
        }

    }
}


@Composable
fun App(padding: Dp) {

    val state by appState.collectAsStateWithLifecycle()
    var showJoinDialogue by remember { mutableStateOf(false) }

    // The main horizontal split
    Row(modifier = Modifier.fillMaxSize()) {
        val chats = state?.chats?.collectAsStateWithLifecycle()?.value
        val chatList = chats?.toList().orEmpty()

        // LEFT PANE: Chat List (Sidebar)
        Surface(
            modifier = Modifier.width(250.dp).fillMaxHeight(),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {

                // 1. A single item for the top button
                item {
                    Button(
                        onClick = { showJoinDialogue = true },
                        shape = MaterialTheme.shapes.medium,
                        content = { Text("Send message") },
                        enabled = true,
                        // Added some padding so it sits nicely in the sidebar
                        modifier = Modifier.padding(16.dp).fillMaxWidth()
                    )
                }

                // 2. Iterate directly over the chats list
                // (Make sure to import androidx.compose.foundation.lazy.items)
                items(items = chatList, key = { pair -> pair.first }) { (key, chat) ->
                    val prettyName by chat.prettyName.collectAsStateWithLifecycle()
                    Text(
                        text = prettyName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { state?.openChatJid?.update { key } } // Update state on click
                            .padding(16.dp)
                    )
                }

            }
        }

        val openChatKey = state?.openChatJid?.collectAsStateWithLifecycle()?.value
        val openChat = state?.chats?.collectAsStateWithLifecycle()?.value?.get(openChatKey)

        // RIGHT PANE: Chat View (Messages)
        // weight(1f) tells this box to fill all remaining horizontal space
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (openChat == null) {
                // Progressive disclosure: show a placeholder until a chat is selected
                Text("Select a chat to start messaging", modifier = Modifier.padding(24.dp))
            } else {
                openChat.Display {
                    state!!.sendMessage(it)
//                    appState.value?.chats?.first()
                }
            }
        }
    }


//    if (showJoinDialogue) Dialog(onDismissRequest = { println("dismissed") }) {
//        var joinAddr by remember { mutableStateOf("") }
//        Surface(modifier = Modifier.fillMaxWidth()) {
//            Column(Modifier.padding(16.dp)) {
//                Text("Join Chat")
//                OutlinedTextField(
//                    value = joinAddr,
//                    onValueChange = {
//                        joinAddr = it
//                    },
//                    modifier = Modifier
//                        .weight(1f)
////                                .fillMaxWidth()
//                        .padding(16.dp),
//                    placeholder = { Text("Type a message...") }
//                )
//                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
//                    Button(onClick = { showJoinDialogue = false }) { Text("Cancel") }
//                    Spacer(Modifier.width(8.dp))
//                    Button(onClick = {
//
//                    }) { Text("OK") }
//                }
//            }
//        }
//    }

    val a by appState.collectAsState()
    // runner to start account
    LaunchedEffect(Unit) {
        if (a != null) return@LaunchedEffect

        val configPathStr = System.getProperty("oasis.config.path")
            ?: "./config.json"
        val config = Json.decodeFromString<Config>(readConfigFile(configPathStr))

        val accounts = mapOf(
            "Default" to Account( // TODO: account labels
                config,
                appScope
            )
        )

        appState.update {
            AppState(
                accounts,
                appScope
            )
        }

        for ((_, account) in accounts) {
            account.connect()
        }
    }

}