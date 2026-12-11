package org.example.demo

// halcyon

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import tigase.halcyon.core.Halcyon
import tigase.halcyon.core.builder.createHalcyon
import tigase.halcyon.core.requests.Request
import tigase.halcyon.core.requests.modifyPresence
import tigase.halcyon.core.xmpp.BareJID
import tigase.halcyon.core.xmpp.modules.MessageReceivedEvent
import tigase.halcyon.core.xmpp.modules.muc.MUCModule
import tigase.halcyon.core.xmpp.stanzas.Message
import tigase.halcyon.core.xmpp.stanzas.MessageType
import tigase.halcyon.core.xmpp.stanzas.Show
import tigase.halcyon.core.xmpp.toBareJID
import tigase.halcyon.core.xmpp.toJID

@Serializable
data class Config(
    val jid: String,
    val pass: String,
    val prejoin: List<String>?
)


class Account(
    private val config: Config,
    private val scope: CoroutineScope
) {
    val userJID: String get() = config.jid

    private var halcyon: Halcyon? = null

    // A broadcast stream for incoming stanzas
    private val _incomingMessages = MutableSharedFlow<Message>()
    val incomingMessages: SharedFlow<Message> = _incomingMessages.asSharedFlow()


    fun connect() {
        halcyon = createHalcyon {
            install(MUCModule)
            auth {
                userJID = config.jid.toBareJID()
                password { config.pass }
            }
        }

        halcyon?.eventBus?.register(MessageReceivedEvent) { event ->
            // Emit to anyone listening without blocking the Halcyon event loop
            scope.launch {
                _incomingMessages.emit(event.stanza)
            }
        }

        halcyon?.connect()
    }

    fun sendMessage(msg: OasisMessage, type: MessageType): Request<Unit, Message> {
        if (msg.id == null) throw IllegalArgumentException("sent Message ID cannot be null")
        var stanzaBuilder = halcyon.PrepareMsgSkeleton(
            msg.to.toJID(),
            type,
            msg.id
        )

        val replyIdentifier = msg.replyingTo
        if (replyIdentifier != null) {
            stanzaBuilder = stanzaBuilder.setReplyData(
                replyIdentifier.id,
                replyIdentifier.JID
            )
        }

        for (bodyPart in msg.bodyParts) {
            stanzaBuilder = when (bodyPart) {
                is OasisMessageBody.Text -> stanzaBuilder.AddPart(bodyPart.text)
                is OasisMessageBody.Reply -> {
                    val txt = bodyPart.fallbackText?.split("\n")
                        ?.joinToString("\n> ", "> ", "\n")

                    if (txt != null)
                        stanzaBuilder.AddPart(txt, ReplyNS)
                    else
                        stanzaBuilder // Noop
                }
            }
        }

        return stanzaBuilder.send()
    }

    fun joinMuc(jid: BareJID) {
        scope.launch {
            this@Account.halcyon!!.modules[MUCModule::class].join(
                roomJID = jid,
                nickname = "Oasis User",
                password = null,
            ).modifyPresence {
                status = "Running"
                show = Show.DnD
            }.send()
        }
    }
}

// Explicit arguments instead of guessing from UI state
//    fun sendText(
//        to: JID,
//        text: String,
//        replyToId: String? = null,
//        replyToJid: String? = null
//    ): Message? {
//        val h = halcyon ?: return null
//
//        val msg = h.request.message {
//            this.to = to
//            this.type = MessageType.Chat
//            this.body = text
//        }
//
//        if (replyToId != null && replyToJid != null) {
//            msg.setReply(replyToId, replyToJid, null)
//        }
//
//        val sent = msg.send()
//        return sent.stanza
//    }
//}
