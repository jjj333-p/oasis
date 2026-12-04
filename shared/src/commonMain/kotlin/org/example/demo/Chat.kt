package org.example.demo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

// TODO make immutable class
data class Chat(
    val jid: String,
    val prettyName: String,
    var messages: List<OasisMessage> = emptyList(),
    val messagesByID: Map<String, OasisMessage> = mapOf(),
    val replyingTo: OasisMessage? = null,
)

fun Chat.copyWithNewMessage(unpacked: OasisMessage): Chat {
    return copy(
        messages = messages + unpacked,
        messagesByID = messagesByID + (unpacked.id to unpacked)
    )
}

fun Chat.copyWithSentMessage(unpacked: OasisMessage): Chat {
    return copy(
        messages = messages + unpacked,
        messagesByID = messagesByID + (unpacked.id to unpacked),
        replyingTo = null
    )
}

fun Chat.copyWithReplyToMessage(rt: OasisMessage?): Chat {
    return copy(
        replyingTo = rt
    )
}