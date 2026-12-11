package org.example.demo

import tigase.halcyon.core.xmpp.stanzas.Message
import kotlin.math.max
import kotlin.uuid.Uuid

const val ReplyNS = "urn:xmpp:reply:0"

data class fallbackRange(
    val forNS: String?,
    val start: Int,
    val end: Int
)

sealed interface OasisMessageBody {
    data class Text(
        val text: String,
    ) : OasisMessageBody

    data class Reply(
        val fallbackText: String?,
        val fallbackFrom: String?,
        val message: OasisMessage?,
    ) : OasisMessageBody

}

enum class IDType {
    id, occupantID, stanzaID
}

data class ReplyToIdentifier(
    val id: String,
    val type: IDType,
    val JID: String
)

data class OasisMessage(
    val internalID: String,
    val from: String?,
    val to: String,
    val id: String?,
    val stanzaID: String?,
    val replyingTo: ReplyToIdentifier?,
    val bodyParts: List<OasisMessageBody>,
    val plaintextBody: String,
)

fun String.unescapeXml(): String {
    return this
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}

fun Message.getStanzaID(): String? {
    return getChildrenNS("stanza-id", "urn:xmpp:sid:0")?.attributes["id"]
}

// Returns the unpacked message and the ID used as an identifier
fun Message.unpackToOasisMessage(accountName: String, fallbackFrom: String, internalID: String): OasisMessage {
    val replyElement = this.getChildrenNS("reply", ReplyNS)
    val replyJID = replyElement?.attributes?.getValue("to")
    val replyID = replyElement?.attributes?.getValue("id")
    val fromJID = this.from?.toString() ?: fallbackFrom

    val supportedFallbacks = mutableListOf<String>()

    if (replyJID != null && replyID != null) {
        supportedFallbacks.add(ReplyNS)
//        repliedMessage = this.getMessageByID(replyID)
    }

    val bodyChars = this.body?.unescapeXml()?.toCharArray() ?: charArrayOf()
//    val bodyParts = listOf<OasisMessageBody>()

    // filter for valid fallbacks for a namespace we support
    val fallbacks = this.getChildrenNS("urn:xmpp:fallback:0").filter {
        val rightName = it.name == "fallback"
        if (!rightName) return@filter false

        val forNS = it.attributes["for"] ?: return@filter false
        if (!supportedFallbacks.contains(forNS)) return@filter false

        val forBody = it.getFirstChild("body") ?: return@filter false

        val end = forBody.attributes["end"]?.toIntOrNull() ?: return@filter false
        val start = forBody.attributes["start"]?.toIntOrNull() ?: return@filter false

        // make sure the range makes sense
        return@filter start in 0..<end && end in 1..bodyChars.size
        // unpack to an easy to work with data structure
    }.map {
        val forBody = it.getFirstChild("body")!!

        return@map fallbackRange(
            it.attributes["for"],
            forBody.attributes["start"]!!.toInt(),
            forBody.attributes["end"]!!.toInt()
        )

        // sort while we're here
    }.sortedBy { it.start }

    // fill in gaps with a fallback for null (body that we will keep)
    val ranges = mutableListOf<fallbackRange>()
    for ((forNS, start, end) in fallbacks) {
        val lastRange = ranges.lastOrNull()
        if ((lastRange?.end ?: 0) < start) {
            ranges.add(
                fallbackRange(null, lastRange?.end ?: 0, start)
            )
        }
        ranges.add(
            fallbackRange(
                forNS,
                max((lastRange?.end ?: 0), start), // avoid overlapping
                end
            )
        )
    }
    val lastRange = ranges.lastOrNull()
    if ((lastRange?.end ?: 0) < bodyChars.size) {
        ranges.add(
            fallbackRange(null, (lastRange?.end ?: 0), bodyChars.size)
        )
    }

    val plaintextBody = StringBuilder("")

    val bodyParts = ranges.map {
//        if (it.forNS == null) {
        val txt = bodyChars.concatToString(it.start, it.end)
        when (it.forNS) {
            null -> {
                plaintextBody.append(txt)

                //return
                OasisMessageBody.Text(txt)
            }

            ReplyNS -> OasisMessageBody.Reply(
                txt,
                replyJID,
                null
            )

            else -> OasisMessageBody.Text("<Missing Content>")
        }
    }

    val toJidStr = this.to?.toString() ?: "Unknown JID"


    return OasisMessage(
        internalID,
        fromJID,
        "$accountName ($toJidStr)",
        this.id,
        getStanzaID(),
        if (replyID == null) null else ReplyToIdentifier(replyID, IDType.id, replyJID ?: fromJID),
        bodyParts,
        plaintextBody.toString()
    )
}


fun oasisMessageFromChat(msgBody: String, chat: Chat, from: String, internalID: String): OasisMessage {


    val r = when {
        chat.replyingTo == null -> null

        // muc is only ever stanza id, TODO muc pm
        chat.details is ChatDetails.Muc -> {
            if (chat.replyingTo.stanzaID != null)
                ReplyToIdentifier(chat.replyingTo.stanzaID, IDType.stanzaID, chat.replyingTo.from ?: "${chat.jid}/")
            else
                null
        }

        // dms
        chat.replyingTo.id != null -> ReplyToIdentifier(
            chat.replyingTo.id,
            IDType.id,
            chat.replyingTo.from ?: from
        )

        else -> null
    }


    val bodyParts = buildList(2) {
        if (chat.replyingTo != null) {
            add(
                OasisMessageBody.Reply(
                    chat.replyingTo.plaintextBody,
                    chat.replyingTo.from,
                    chat.replyingTo
                )
            )
        }
        add(
            OasisMessageBody.Text(msgBody)
        )
    }

    val om = OasisMessage(
        internalID,
        null,
        chat.jid,
        Uuid.random().toString(),
        null,
        r,
        bodyParts,
        msgBody,
    )

    return om
}
