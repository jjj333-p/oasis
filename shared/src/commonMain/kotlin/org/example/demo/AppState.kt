package org.example.demo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tigase.halcyon.core.xmpp.bareJID
import tigase.halcyon.core.xmpp.stanzas.Message
import tigase.halcyon.core.xmpp.stanzas.MessageType
import tigase.halcyon.core.xmpp.toBareJID


class AppState(
    val accounts: Map<String, Account>,
    private val scope: CoroutineScope,
    val generateRandomString: () -> String,
) {
    // Standard Kotlin Map in a thread-safe StateFlow (replaces SnapshotStateMap)
    val chats = MutableStateFlow<Map<String, Chat>>(emptyMap())

    val openChatJid = MutableStateFlow<String?>(null)

    val chatDrafts = MutableStateFlow(emptyMap<String, String>())

    init {
        // Listen to the account stream
        scope.launch {
            for ((name, account) in accounts) {
                scope.launch {
                    account.incomingMessages.collect { stanza ->
                        handleIncomingStanza(name, stanza)
                    }
                }
            }
        }
    }

    private fun handleIncomingStanza(accountName: String, stanza: Message) {
        val chatJID = stanza.from?.bareJID?.toString() ?: "pain.agency" // TODO: assume whatever account server is

        if (stanza.id == null || stanza.body.isNullOrBlank()) return

        val internalID = generateRandomString()

        val unpacked = stanza.unpackToOasisMessage(accountName, chatJID, internalID)

        chats.update { currentChats ->
            val relevantChat = currentChats[chatJID]

            // reuse data if possible or create new
            val updatedChat = relevantChat?.copyWithNewMessage(unpacked) ?: Chat(
                jid = chatJID,
                prettyName = chatJID, // TODO: find a pretty name to use
                messages = listOf(unpacked),
                messagesByID = if (unpacked.id != null) mapOf(unpacked.id to unpacked) else emptyMap(),
                details = ChatDetails.Direct() // TODO: this will bite me in the ass
            )

            currentChats + (chatJID to updatedChat)
        }
    }

    fun sendMessage(msg: OasisMessage) {
        val account = accounts["Default"] ?: throw IllegalStateException("Default account is null")

        var type: MessageType? = null

        chats.update { currentChats ->
            val activeChat = currentChats[msg.to] ?: throw IllegalStateException("Message is sent but no chat is open")
            type = if(activeChat.details is ChatDetails.Muc) MessageType.Groupchat else MessageType.Chat
            val updatedChat = activeChat.copyWithSentMessage(msg)

            currentChats + (msg.to to updatedChat)
        }

        scope.launch {
            account.sendMessage(msg, type!!)
        }
    }

    fun joinMUC(jid: String) {
        val account = accounts["Default"] ?: throw IllegalStateException("Default account is null")

        account.joinMuc(jid.toBareJID())
    }
}