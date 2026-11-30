package org.unstabledev.pomegranate.screen.control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.unstabledev.pomegranate.Repository
import org.unstabledev.pomegranate.api.ext.Gravatar
import org.unstabledev.pomegranate.common.AppSettings
import org.unstabledev.pomegranate.database.ChatDC
import org.unstabledev.pomegranate.database.MessageDC
import org.unstabledev.pomegranate.database.PersonDC
import org.unstabledev.pomegranate.database.sha256
import org.unstabledev.pomegranate.screen.Profile

class ProfileScreenController(val chatKey: Long) : ViewModel() {
    private val chatDao = Repository.chatDao
    private val chat = MutableStateFlow(
        ChatDC(
            chatName = "loading",
            chatCreator = "loading",
            chatType = ChatDC.Companion.ChatTypes.SELFCHAT,
            personsEmails = mutableListOf(""),
            pinnedMessages = mutableListOf()
        ))
    val profile = MutableStateFlow(Profile())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.getByKey(chatKey).collect { chatDC ->
                println("update")
                chat.value = chatDC
            }
        }
    }

    fun getPerson(email: String?): Flow<PersonDC?> {
        return Repository.personsDao.tryGetByEmail(email?:"")
    }

    fun deleteChat(){
        viewModelScope.launch(Dispatchers.IO) {
            AppSettings.removePinnedChat(chat.value.key)
            Repository.messagesDao.deleteAll(chat.value.chatName, chat.value.chatCreator, chat.value.chatType)
            Repository.chatDao.delete(chat.value)
        }
    }
    suspend fun getProfile(email: String): Profile? = withContext(Dispatchers.IO) {
        Gravatar.getProfile(email.sha256()).also {
            profile.value = it?:Profile()
        }
    }

    fun getChat() = chat

    fun invite(email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val curChat = chat.value!!
            if (curChat.personsEmails.contains(email)) return@launch
            val currentChat = curChat.apply {
                personsEmails.add(email)
            }
            chatDao.upsert(currentChat)
            val message = Repository.createMessage(
                currentChat,
                type = MessageDC.INVITE,
                message = email
            )
            Repository.sendInGroup(currentChat.personsEmails, mutableListOf(message))
        }
    }
}