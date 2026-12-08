package org.unstabledev.pomegranate.components.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.unstabledev.pomegranate.common.AppSettings
import org.unstabledev.pomegranate.common.BackgroundStorage
import org.unstabledev.pomegranate.common.ChatBackgroundIds
import org.unstabledev.pomegranate.platform.HAPTIC_EFFECT_CLICK
import org.unstabledev.pomegranate.screen.control.HomeScreenController
import org.unstabledev.pomegranate.Repository
import org.unstabledev.pomegranate.api.event.EventDeco
import org.unstabledev.pomegranate.api.event.PublicEventHandler
import org.unstabledev.pomegranate.api.event.StandardPublicEvents
import org.unstabledev.pomegranate.common.DraftManager
import org.unstabledev.pomegranate.common.SortingType
import org.unstabledev.pomegranate.common.Util.Companion.stripMarkdown
import org.unstabledev.pomegranate.common.Util.Companion.toDatedHHMMTime
import org.unstabledev.pomegranate.common.altClickable
import org.unstabledev.pomegranate.components.LabeledTextField
import org.unstabledev.pomegranate.components.MuteChatAlert
import org.unstabledev.pomegranate.components.NetworkWarningHeader
import org.unstabledev.pomegranate.components.event.Event_NewYearTimer
import org.unstabledev.pomegranate.database.ChatDC
import org.unstabledev.pomegranate.database.MessageDC
import org.unstabledev.pomegranate.database.deserialize
import org.unstabledev.pomegranate.platform.getBitmapFromBytes
import org.unstabledev.pomegranate.platform.kmpReadBytes
import org.unstabledev.pomegranate.platform.sendHaptic
import pomegranate.shared.generated.resources.Res
import pomegranate.shared.generated.resources.def01
import pomegranate.shared.generated.resources.def02
import pomegranate.shared.generated.resources.def03
import pomegranate.shared.generated.resources.def04
import pomegranate.shared.generated.resources.def05
import pomegranate.shared.generated.resources.def06
import pomegranate.shared.generated.resources.def07
import pomegranate.shared.generated.resources.def08
import pomegranate.shared.generated.resources.menu
import pomegranate.shared.generated.resources.mute
import pomegranate.shared.generated.resources.pin
import pomegranate.shared.generated.resources.unmute
import pomegranate.shared.generated.resources.unpin

@Composable
fun SearchableChatsPanel(
    viewModel: HomeScreenController,
    onChatClick: (chat: ChatDC) -> Unit,
    onChatAddClick: () -> Unit,
    onSidemenuClick: () -> Unit,
    onOpenProfileClick: (chat: ChatDC) -> Unit,
    modifier: Modifier = Modifier,
    sorting: Int = SortingType.USE_SETTINGS_DEFAULT
) {
    //Maybe will be reworked in the future.
    val searchState = rememberTextFieldState()
    val searchText = searchState.text.toString().trim()
    val allChats by viewModel.chats.collectAsStateWithLifecycle(initialValue = emptyList())
    println(allChats)
    val chats = remember(allChats, searchText) {
        if (searchText.isEmpty()) {
            allChats
        } else {
            allChats.filter { chat ->
                chat.chatName.contains(searchText, ignoreCase = true) ||
                        chat.chatCreator.contains(searchText, ignoreCase = true)
            }
        }
    }

    val settings by AppSettings.state.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val sufColor = MaterialTheme.colorScheme.surface
        Column(
            modifier = Modifier
                .height(50.dp)
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = sufColor,
                        start = Offset(x = 0f, y = size.height),
                        end = Offset(x = size.width, y = size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                .padding(start = 5.dp, end = 5.dp, top = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(50.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    modifier = Modifier
                        .size(26.dp)
                        .clickable { onSidemenuClick() },
                    painter = painterResource(Res.drawable.menu),
                    contentDescription = "menu",
                    tint = MaterialTheme.colorScheme.onBackground
                )
                Icon(
                    modifier = Modifier
                        .size(26.dp)
                        .clickable { onChatAddClick() },
                    imageVector = Icons.Default.Add,
                    contentDescription = "add",
                    tint = MaterialTheme.colorScheme.onBackground
                )
                LabeledTextField(searchState, "Поиск", singleLineIn = true)
            }
        }

        NetworkWarningHeader()

        if (settings.lastHiddenEventId != PublicEventHandler.currentEvent.id
            && PublicEventHandler.currentEvent != StandardPublicEvents.NONE) {
            @Composable
            fun ReadyDrop(expanded: MutableState<Boolean>) {
                DropdownMenu(
                    expanded = expanded.value,
                    onDismissRequest = { expanded.value = false },
                    modifier = Modifier
                        .width(230.dp)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Скрыть событие",
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            AppSettings.setLastHiddenEventId(PublicEventHandler.currentEvent.id)
                            expanded.value = false
                        }
                    )
                }
            }
            val menuExpanded = remember { mutableStateOf(false) }
            when (PublicEventHandler.currentEvent.deco) {
                EventDeco.NEW_YEAR_TIMER->Event_NewYearTimer(menuExpanded, {ReadyDrop(menuExpanded)})
                else->{
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .altClickable({
                                println("Event was clicked")
                            }, {
                                menuExpanded.value = true
                                sendHaptic(HAPTIC_EFFECT_CLICK)
                            })
                    ) {
                        ContactRow(
                            PublicEventHandler.currentEvent.title, true,
                            PublicEventHandler.currentEvent.description, "",
                            tripleRow = true, isPinned = false,
                            Modifier.fillMaxWidth().height(64.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(PublicEventHandler.currentEvent.bgColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🎉",
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        ReadyDrop(menuExpanded)
                    }
                }
            }
        }

        if (chats.isNotEmpty()) {
            ChatsList(
                viewModel = viewModel,
                chats = chats,
                onChatClick = onChatClick,
                onOpenProfileClick = onOpenProfileClick,
                sorting = sorting
            )
        } else {
            val isDevSearch = searchText.lowercase() == "devmode"
            AnimatedVisibility(!isDevSearch) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (allChats.isEmpty()) "Вы еще ни с кем не общались!\nЗаведите новый чат."
                        else "Ничего не найдено",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            AnimatedVisibility(isDevSearch, enter = fadeIn(), exit = fadeOut()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "Переключение режима разработчика",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(5.dp))
                    Button({
                        AppSettings.setDeveloperMode(!settings.developerMode)
                        searchState.clearText()
                    }) {
                        Text(if (settings.developerMode) "Выключить" else "Включить")
                    }
                }
            }
        }
    }
}

private fun getLastMessageTextFlow(chat: ChatDC): Flow<List<String>> {
    return Repository.messagesDao.tryGetLast(chat.chatName, chat.chatCreator, chat.chatType)
        .map { msg ->
            if (msg == null) return@map listOf("", "")

            val decodedText = try {
                when (msg.type) {
                    MessageDC.TEXT -> msg.data.decodeToString().stripMarkdown()
                    MessageDC.IMAGE, MessageDC.ANIMATED_IMAGE -> "Изображение"
                    MessageDC.AUDIO -> "Аудио"
                    MessageDC.FILE -> "Файл"
                    MessageDC.BEGIN_CALL, MessageDC.ACCEPT_CALL -> "Звонок"
                    else -> "Неизвестно"
                }
            } catch (_: Exception) {
                ""
            }

            val prefix = if (msg.isMine) "Вы: " else ""
            listOf(prefix + decodedText, msg.time.toDatedHHMMTime())
        }
        .flowOn(Dispatchers.IO)
}

@Composable
fun addChatBackground(base: Modifier = Modifier): Modifier {
    val settings by AppSettings.state.collectAsState()

    return when (settings.chatBackgroundId) {
        ChatBackgroundIds.DEFAULT_PRIMARY -> addChatBackground_defPrimary(base)

        ChatBackgroundIds.CUSTOM -> {
            val customBgFile = BackgroundStorage.getCustomBackgroundFile()
            if (customBgFile.exists()) {
                try {
                    val bitmap = getBitmapFromBytes(customBgFile.kmpReadBytes())
                    base.paint(
                        painter = BitmapPainter(bitmap),
                        contentScale = ContentScale.Crop
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                    addChatBackground_defPrimary(base)
                }
            } else {
                addChatBackground_defPrimary(base)
            }
        }

        else -> addChatBackground_defImage(settings.chatBackgroundId, base)
    }
}

@Composable
fun addChatBackground_defPrimary(base: Modifier = Modifier): Modifier {
    return base.background(
        Brush.linearGradient(
            listOf(
                lerp(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.background,
                    0.25f
                ),
                MaterialTheme.colorScheme.primary
            )
        )
    )
}

@Composable
fun addChatBackground_defImage(id: Int, base: Modifier = Modifier): Modifier {
    return base.paint(
        painter = painterResource(
            when (id) {
                1 -> Res.drawable.def01
                2 -> Res.drawable.def02
                3 -> Res.drawable.def03
                4 -> Res.drawable.def04
                5 -> Res.drawable.def05
                6 -> Res.drawable.def06
                7 -> Res.drawable.def07
                8 -> Res.drawable.def08
                else -> Res.drawable.def01
            }
        ),
        contentScale = ContentScale.Crop
    )
}

@Composable
fun ChatsList(
    viewModel: HomeScreenController,
    chats: List<ChatDC>,
    onChatClick: (chat: ChatDC) -> Unit,
    onOpenProfileClick: (chat: ChatDC) -> Unit,
    sorting: Int = SortingType.USE_SETTINGS_DEFAULT
) {
    val scope = rememberCoroutineScope()
    val selectedChat = remember { mutableStateOf<ChatDC?>(null) }
    val showNameEditPopup = remember { mutableStateOf(false) }
    val showAggressivePiningWarningPopup = remember { mutableStateOf(false) }
    val showMuteChatPopup = remember { mutableStateOf(false) }
    val settings by AppSettings.state.collectAsState()
    val pinnedChats = settings.pinnedChats

    var realSorting = sorting
    if (realSorting == SortingType.USE_SETTINGS_DEFAULT) realSorting = settings.homeScreenSortingType

    val chatTimeMap = remember(chats.size) { mutableStateMapOf<Long, Long>() }
    if (realSorting == SortingType.LAST_UPDATED_ASC || realSorting == SortingType.LAST_UPDATED_DESC) {
        chats.forEach { chat ->
            LaunchedEffect(chat.key) {
                Repository.messagesDao.getLastByNameFlow(chat.chatName)
                    .collect { message -> chatTimeMap[chat.key] = message?.time ?: 0L }
            }
        }
    }

    val displayNameMap = remember(chats.size) { mutableStateMapOf<Long, String>() }
    if (realSorting == SortingType.ALPHABETICALLY_ASC || realSorting == SortingType.ALPHABETICALLY_DESC) {
        LaunchedEffect(chats) {
            chats.forEach { chat ->
                if (chat.chatType == ChatDC.Companion.ChatTypes.CHAT) {
                    val personDC = Repository.personsDao.getByEmail(chat.personsEmails[0])
                    val profile = personDC?.profile?.deserialize()
                    val validProfile = profile?.profileUrl?.isNotBlank() ?: false

                    displayNameMap[chat.key] = personDC?.nickname
                        ?: (if (validProfile) profile.displayName else personDC?.personEmail ?: "")
                }
            }
        }
    }

    val sortedChats = when (realSorting) {
        SortingType.LAST_UPDATED_DESC -> {
            val unpinned = chats.filter { it.key !in pinnedChats }
                .sortedByDescending { chat -> chatTimeMap[chat.key] ?: 0L }
            val pinned = chats.filter { it.key in pinnedChats }
                .sortedByDescending { chat -> chatTimeMap[chat.key] ?: 0L }
            pinned + unpinned
        }
        SortingType.LAST_UPDATED_ASC -> {
            val unpinned = chats.filter { it.key !in pinnedChats }
                .sortedBy { chat -> chatTimeMap[chat.key] ?: 0L }
            val pinned = chats.filter { it.key in pinnedChats }
                .sortedBy { chat -> chatTimeMap[chat.key] ?: 0L }
            pinned + unpinned
        }
        SortingType.ALPHABETICALLY_DESC -> {
            val unpinned = chats.filter { it.key !in pinnedChats }
                .sortedByDescending { chat -> displayNameMap[chat.key] ?: "" }
            val pinned = chats.filter { it.key in pinnedChats }
                .sortedByDescending { chat -> displayNameMap[chat.key] ?: "" }
            pinned + unpinned
        }
        SortingType.ALPHABETICALLY_ASC -> {
            val unpinned = chats.filter { it.key !in pinnedChats }
                .sortedBy { chat -> displayNameMap[chat.key] ?: "" }
            val pinned = chats.filter { it.key in pinnedChats }
                .sortedBy { chat -> displayNameMap[chat.key] ?: "" }
            pinned + unpinned
        }
        else -> {
            val unpinned = chats.filter { it.key !in pinnedChats }
            val pinned = chats.filter { it.key in pinnedChats }
            pinned + unpinned
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 5.dp)) {
        items(items = sortedChats, key = { it.key }) { chat ->
            val menuExpanded = remember { mutableStateOf(false) }
            val message by getLastMessageTextFlow(chat)
                .collectAsStateWithLifecycle(initialValue = listOf("",""))
            val hasLast = message.isNotEmpty()
            var hasDraft = DraftManager.drafts.contains(chat.key)
            val draftMessage=mutableStateOf("")
            if (hasDraft) {
                val draft=DraftManager.drafts[chat.key]?.message?:""
                if(draft.isNotBlank()) draftMessage.value="Черновик: $draft"
                else hasDraft=false
            }
            val isPinned=pinnedChats.contains(chat.key)
            val isMuted=AppSettings.isMuted(chat.key)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .altClickable({
                        onChatClick(chat)
                    }, {
                        menuExpanded.value = true
                        sendHaptic(HAPTIC_EFFECT_CLICK)
                    })
            ) {
                ContactRow(chat, hasLast||hasDraft, if(hasDraft) draftMessage.value else message.first(),
                    if(hasDraft) "" else message.last(), settings.chatTripleRow, isPinned, settings.emojiPfp)
                DropdownMenu(
                    expanded = menuExpanded.value,
                    onDismissRequest = { menuExpanded.value = false },
                    modifier = Modifier.width(230.dp).background(MaterialTheme.colorScheme.surface)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text("Профиль", color = MaterialTheme.colorScheme.onBackground)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onOpenProfileClick(chat)
                            menuExpanded.value = false
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text("Изменить никнейм", color = MaterialTheme.colorScheme.onBackground)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded.value = false
                            showNameEditPopup.value = true
                            selectedChat.value = chat
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(if(isPinned) "Открепить" else "Закрепить", color = MaterialTheme.colorScheme.onBackground)
                        },
                        leadingIcon = {
                            Icon(
                                painter = if(isPinned) painterResource(Res.drawable.unpin) else painterResource(Res.drawable.pin),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp).rotate(45.0f)
                            )
                        },
                        onClick = {
                            if (pinnedChats.size>=5 && !settings.shownPinWarning && !isPinned) {
                                showAggressivePiningWarningPopup.value=true
                                selectedChat.value=chat
                            } else {
                                if (isPinned) AppSettings.removePinnedChat(chat.key)
                                else AppSettings.addPinnedChat(chat.key)
                            }
                            menuExpanded.value = false
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(if(isMuted) "Включить уведомления" else "Отключить уведомления", color = MaterialTheme.colorScheme.onBackground)
                        },
                        leadingIcon = {
                            Icon(
                                painter = if(isMuted) painterResource(Res.drawable.unmute) else painterResource(Res.drawable.mute),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            if (isMuted) AppSettings.unmuteChat(chat.key)
                            else {
                                showMuteChatPopup.value=true
                                selectedChat.value=chat
                            }
                            menuExpanded.value = false
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text("Удалить", color = MaterialTheme.colorScheme.error)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                tint = MaterialTheme.colorScheme.error,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            scope.launch {
                                AppSettings.removePinnedChat(chat.key)
                                DraftManager.drafts.remove(chat.key)
                                DraftManager.save()
                                viewModel.deleteChat(chat)
                                viewModel.deleteMessages(chat)
                            }
                            menuExpanded.value = false
                        }
                    )
                }
            }
        }
    }

    if (showNameEditPopup.value && selectedChat.value != null) {
        when (selectedChat.value!!.chatType) {
            ChatDC.Companion.ChatTypes.CHAT -> {
                val newNameState = rememberTextFieldState()
                AlertDialog(
                    onDismissRequest = { showNameEditPopup.value = false },
                    title = {
                        Text(
                            "Изменить никнейм",
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    text = {
                        TextField(newNameState)
                    },
                    confirmButton = {
                        Text("Подтвердить", Modifier.clickable {
                            scope.launch {
                                viewModel.renameChat(selectedChat.value!!, newNameState.text.toString())
                            }
                            showNameEditPopup.value = false
                        })
                    },
                    dismissButton = {
                        Text("Отмена", Modifier.clickable {
                            showNameEditPopup.value = false
                        })
                    }
                )
            }
        }
    }
    if (showAggressivePiningWarningPopup.value && selectedChat.value != null) {
        AlertDialog(
            onDismissRequest = { showNameEditPopup.value = false },
            title = {
                Text(
                    "Вы точно хотите закрепить?",
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Text("У вас уже есть 5 закрепов. Большее количество может вызывать проблемы с пониманием порядка чатов. Пожалуйста одумайтесь.")
            },
            confirmButton = {
                Text("Я ИСПОЛЬЗУЮ 100% МЕССЕНДЖЕРА!", Modifier.clickable {
                    AppSettings.setShownPinWarning(true)
                    AppSettings.addPinnedChat(selectedChat.value!!.key)
                    showAggressivePiningWarningPopup.value = false
                })
            },
            dismissButton = {
                Text("Отмена", Modifier.clickable {
                    showAggressivePiningWarningPopup.value = false
                })
            }
        )
    }
    if (showMuteChatPopup.value && selectedChat.value != null) {
        MuteChatAlert(showMuteChatPopup, selectedChat.value!!.key)
    }
}