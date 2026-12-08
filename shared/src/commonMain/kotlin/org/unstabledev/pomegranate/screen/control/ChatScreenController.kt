package org.unstabledev.pomegranate.screen.control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.unstabledev.pomegranate.platform.KMPFile
import org.unstabledev.pomegranate.Repository
import org.unstabledev.pomegranate.database.ChatDC
import org.unstabledev.pomegranate.database.MessageDC
import org.unstabledev.pomegranate.database.deserialize
import org.unstabledev.pomegranate.screen.Profile
import kotlin.time.Clock


class ChatScreenController(val chatKey: Long, val onChatDelete: () -> Unit) : ViewModel() {
    private val pageSizeStep = 40
    private val _pageSize = MutableStateFlow(pageSizeStep)
    private val messagesDao = Repository.messagesDao
    private val chatDao = Repository.chatDao
    private val personDao = Repository.personsDao
    private val isOnline = MutableStateFlow(false)
    private val chatDC = MutableStateFlow(
        ChatDC(
            chatName = "loading",
            chatCreator = "loading",
            chatType = ChatDC.Companion.ChatTypes.SELFCHAT,
            personsEmails = mutableListOf(""),
            pinnedMessages = mutableListOf()
        )
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.getByKey(chatKey).collect { chat ->
                chatDC.value = chat
            }
        }
    }

    fun getChat() = chatDC
    fun setChat(newChatDC: ChatDC) {
        viewModelScope.launch(Dispatchers.IO) {
            chatDao.upsert(newChatDC)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<MessageDC>> = _pageSize
        .flatMapLatest { limit ->
            if (chatDC.value.chatType == ChatDC.Companion.ChatTypes.CHAT) {
                messagesDao.getPaged(getChat().value.chatCreator, getChat().value.chatType, limit)
            } else {
                messagesDao.getPagedWithName(
                    getChat().value.chatName,
                    getChat().value.chatCreator,
                    getChat().value.chatType,
                    limit
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = emptyList()
        )

    fun loadMore() {
        _pageSize.value += pageSizeStep
    }

    fun send(message: String? = null, files: List<KMPFile>, type: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val messagesList = mutableListOf<MessageDC>()
            val currentChat = getChat().value

            val totalItems = (if (message != null) 1 else 0) + files.size
            val bulkGroupId = if (totalItems > 1) Clock.System.now().toEpochMilliseconds() else 0L
            if (message != null && type == MessageDC.TEXT) {
                val messageDC =
                    Repository.createMessage(
                        currentChat,
                        message = message,
                        type = MessageDC.TEXT,
                        bulkId = bulkGroupId
                    )
                messagesDao.insert(messageDC)
                messagesList.add(messageDC)
            }
            if (message == null && type == MessageDC.INVITE) {
                val messageDC =
                    Repository.createMessage(
                        currentChat,
                        type = MessageDC.INVITE,
                        bulkId = bulkGroupId
                    )
                messagesDao.insert(messageDC)
                messagesList.add(messageDC)
            }
            if (message == null && type == MessageDC.BEGIN_CALL) {
                val messageDC = Repository.createMessage(currentChat, type = MessageDC.BEGIN_CALL, bulkId = bulkGroupId)
                messagesDao.insert(messageDC)
                messagesList.add(messageDC)
            }
            if (message != null && type == MessageDC.MSG_DELETE) {
                val targetTime = message.toLongOrNull()
                if (targetTime != null) {
                    val msg = messagesDao.getByTime(targetTime)
                    if (msg != null) {
                        messagesDao.delete(msg)
                    }
                }
                val messageDC = Repository.createMessage(
                    currentChat, message = message, type = MessageDC.MSG_DELETE, bulkId = bulkGroupId
                )
                messagesList.add(messageDC)
            }
            if (files.isNotEmpty()) {
                files.forEach { file ->
                    val messageDC =
                        Repository.createMessage(currentChat, file = file, type = MessageDC.FILE, bulkId = bulkGroupId)
                    messagesDao.insert(messageDC)
                    messagesList.add(messageDC)
                }
            }
            when (currentChat.chatType) {
                ChatDC.Companion.ChatTypes.CHAT -> {
                    val observer = Repository.availablePersons[currentChat.personsEmails[0]]?.first()
                    if (observer == null) {
                        Repository.startMessaging(currentChat.personsEmails[0], messagesList)
                    } else {
                        messagesList.forEach { message ->
                            observer.sendMessage(message)
                        }
                    }
                }

                ChatDC.Companion.ChatTypes.GROUP -> {
                    Repository.sendInGroup(currentChat.personsEmails, messagesList)
                }
            }
        }
    }

    fun deleteChat() {
        viewModelScope.launch(Dispatchers.Default) {
            val currentChat = getChat().value
            chatDao.delete(currentChat)
            messagesDao.deleteAll(currentChat.chatName, currentChat.chatCreator, currentChat.chatType)
            onChatDelete()
        }
    }

    fun deleteMessages() {
        val currentChat = getChat().value
        viewModelScope.launch(Dispatchers.Default) {
            messagesDao.deleteAll(currentChat.chatName, currentChat.chatCreator, currentChat.chatType)
        }
    }

    fun renameChat(name: String?) {
        val currentChat = getChat().value
        viewModelScope.launch(Dispatchers.Default) {
            if (name.isNullOrBlank()) return@launch
            val newChat = currentChat.copy(chatName = name)
            if (chatDao.exists(newChat.chatName, currentChat.chatCreator, currentChat.chatType)) return@launch
            if (currentChat.chatType == ChatDC.Companion.ChatTypes.CHAT) {
                val newPerson = personDao.getByEmail(currentChat.personsEmails[0])?.copy(nickname = name)
                if (newPerson != null) {
                    personDao.upsert(newPerson)
                }
            }
            chatDao.upsert(newChat)
        }
    }

    fun getProfile(email: String): Profile? {
        return runBlocking(Dispatchers.Default) { personDao.getByEmail(email)?.profile?.deserialize() }
    }

    fun isOnline(): MutableStateFlow<Boolean> {
        return isOnline
    }

}