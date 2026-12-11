package org.example.demo

import tigase.halcyon.core.xmpp.stanzas.Show

data class PresenceInfo(
    val show: Show, // e.g. chat, away, xa, dnd (or your own enum)
    val status: String? = null,
)

data class MucOccupant(
    val nick: String,
    val presence: PresenceInfo = PresenceInfo(show = Show.Chat),
    val role: String? = null,        // moderator, participant, visitor
    val affiliation: String? = null, // owner, admin, member, none
    val realJid: String? = null,     // present in non-anonymous rooms
)

sealed interface ChatDetails {
    data class Direct(
        // Keyed by resource name (device)
        val resources: Map<String, PresenceInfo> = emptyMap(),
        val activeResource: String? = null,
    ) : ChatDetails

    data class Muc(
        val myNick: String,
        val subject: String? = null,
        // Keyed by resource name (occupant nick)
        val occupants: Map<String, MucOccupant> = emptyMap(),
    ) : ChatDetails
}

data class Chat(
    val jid: String,
    val prettyName: String,
    val details: ChatDetails,
    val messages: List<OasisMessage> = emptyList(), // changed from var to val
    val messagesByID: Map<String, OasisMessage> = emptyMap(),
    val replyingTo: OasisMessage? = null,
)

fun Chat.copyWithNewMessage(unpacked: OasisMessage): Chat {
    return copy(
        messages = messages + unpacked,
        messagesByID = if (unpacked.id != null) messagesByID + (unpacked.id to unpacked) else messagesByID,
    )
}

fun Chat.copyWithSentMessage(unpacked: OasisMessage): Chat {
    if (unpacked.id == null) throw IllegalArgumentException("Sent messages must have a valid id, ideally it should match the internal one.")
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