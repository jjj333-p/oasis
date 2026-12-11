package org.example.demo

import tigase.halcyon.core.Halcyon
import tigase.halcyon.core.requests.RequestBuilder
import tigase.halcyon.core.requests.modifyMessage
import tigase.halcyon.core.xmpp.JID
import tigase.halcyon.core.xmpp.stanzas.Message
import tigase.halcyon.core.xmpp.stanzas.MessageType
import tigase.halcyon.core.xmpp.stanzas.Presence
import tigase.halcyon.core.xmpp.stanzas.PresenceType
import tigase.halcyon.core.xmpp.stanzas.Show
import tigase.halcyon.core.xmpp.stanzas.presence

fun RequestBuilder<Unit, Message>.AddPart(bodyAddition: String, fallbackNS: String? = null):  RequestBuilder<Unit, Message>{
    return this.modifyMessage {
        val prevLen = (body?.length?.plus(1)) ?: 0

        body = (body ?: "") + bodyAddition

        if (fallbackNS != null) {
            "fallback" {
                attributes["xmlns"] = "urn:xmpp:fallback:0"
                attributes["for"] = "urn:xmpp:reply:0"

                "body" {
                    attributes["start"] = prevLen.toString()
                    attributes["end"] = (prevLen + bodyAddition.length).toString()
                }
            }
        }
    }
}

fun RequestBuilder<Unit, Message>.setReplyData(msgID: String, toJID: String): RequestBuilder<Unit, Message>{
    return this.modifyMessage {
        "reply" {
            attributes["xmlns"] = "urn:xmpp:reply:0"
            attributes["to"] = toJID
            attributes["id"] = msgID
        }
    }
}

fun Halcyon?.PrepareMsgSkeleton(msgTo: JID, t: MessageType, id: String): RequestBuilder<Unit, Message>{
    val h = this ?: throw IllegalStateException("Account not initialized")

    return h.request.message {
        to = msgTo
        type = t
        attributes["id"] = id
    }
}