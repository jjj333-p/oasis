package org.example.demo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tigase.halcyon.core.xmpp.bareJID
import tigase.halcyon.core.xmpp.stanzas.Message


class AppState(
    private val accounts: Map<String, Account>,
    private val scope: CoroutineScope
) {
    // Standard Kotlin Map in a thread-safe StateFlow (replaces SnapshotStateMap)
    val chats = MutableStateFlow<Map<String, Chat>>(emptyMap())

    val openChatJid = MutableStateFlow<String?>(null)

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

        if (stanza.id == null) return

        val unpacked = stanza.unpackToOasisMessage(accountName, chatJID)

        val relevantChat = chats.value[chatJID]//.getOrNull(fromJid)

        if (relevantChat != null) {
            relevantChat.addMessage(unpacked)
        } else {
            chats.update {
                val chat = Chat(
                    chatJID,
                    MutableStateFlow(chatJID), //TODO: find a pretty name to use
                    MutableStateFlow(listOf(unpacked)),
                    MutableStateFlow(mapOf((unpacked.id to unpacked)))
                )

                it + (chatJID to chat)
            }
        }
    }

    fun sendMessage(msg: OasisMessage) {
        val account = accounts["Default"] ?: throw IllegalStateException("Default account is null")
        val activeChat = chats.value[msg.to]

        scope.launch {
            account.sendMessage(msg)
        }

        activeChat?.addMessage(msg)
        activeChat?.replyingTo?.update { null }// Clear reply selection
    }
}