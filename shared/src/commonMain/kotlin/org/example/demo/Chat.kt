package org.example.demo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

// TODO make immutable class
data class Chat(
    val jid: String,
    val prettyName: MutableStateFlow<String>,
    var messages: MutableStateFlow<List<OasisMessage>> = MutableStateFlow(emptyList()),
    val messagesByID: MutableStateFlow<Map<String, OasisMessage>> = MutableStateFlow(mapOf()),
    val replyingTo: MutableStateFlow<OasisMessage?> = MutableStateFlow(null),
)

fun Chat.addMessage(unpacked: OasisMessage) {
    messages.update {
        it + unpacked
    }
    messagesByID.update {
        it + (unpacked.id to unpacked)
    }
}
