package org.unstabledev.pomegranate.components.chat

import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.unstabledev.pomegranate.common.AppSettings
import org.unstabledev.pomegranate.platform.Clipboard
import org.unstabledev.pomegranate.platform.FileSaver
import org.unstabledev.pomegranate.platform.HAPTIC_EFFECT_CLICK
import org.unstabledev.pomegranate.platform.KMPFile
import org.unstabledev.pomegranate.Repository
import org.unstabledev.pomegranate.common.Util.Companion.toHHMMTime
import org.unstabledev.pomegranate.common.altClickable
import org.unstabledev.pomegranate.api.ext.OpenGraphDescriptor
import org.unstabledev.pomegranate.api.ext.OpenGraphParser
import org.unstabledev.pomegranate.common.Util
import org.unstabledev.pomegranate.common.Util.Companion.toLocalDateTime
import org.unstabledev.pomegranate.common.Util.Companion.toTimeMark
import org.unstabledev.pomegranate.components.AnimatedGifImage
import org.unstabledev.pomegranate.components.AudioPlayerWidget
import org.unstabledev.pomegranate.components.ColorTheme
import org.unstabledev.pomegranate.components.GifDecoder
import org.unstabledev.pomegranate.components.ProfileImage
import org.unstabledev.pomegranate.database.ChatDC
import org.unstabledev.pomegranate.database.MessageDC
import org.unstabledev.pomegranate.database.MessageDC.Companion.canDisplaySender
import org.unstabledev.pomegranate.database.MessageDC.Companion.isDisplayable
import org.unstabledev.pomegranate.database.deserialize
import org.unstabledev.pomegranate.platform.Sharing
import org.unstabledev.pomegranate.platform.getBitmapFromBytes
import org.unstabledev.pomegranate.platform.isMobile
import org.unstabledev.pomegranate.platform.kmpReadBytes
import org.unstabledev.pomegranate.platform.openUrlInBrowser
import org.unstabledev.pomegranate.platform.sendHaptic
import org.unstabledev.pomegranate.screen.Profile
import pomegranate.shared.generated.resources.Res
import pomegranate.shared.generated.resources.pin
import pomegranate.shared.generated.resources.unpin

@Composable
fun MessageBubble(
    message: MessageDC,
    setImagePreview: (MessageDC) -> Unit,
    deleteMessage: (Long) -> Unit,
    pinMessage: (MessageDC, Boolean) -> Unit,
    editMessage: (MessageDC) -> Unit,
    scope: CoroutineScope,
    snackBarHostState: SnackbarHostState,
    renderMarkdown: Boolean,
    sameSender: Boolean,
    isPinned: Boolean,
) {
    if (!message.isDisplayable()) return

    val settings by AppSettings.state.collectAsState()
    val person = runBlocking { Repository.personsDao.getByEmail(message.messageCreator) }
    val profile = person?.profile?.deserialize()
    val validProfile = profile?.profileUrl?.isNotBlank() ?: false
    val opponentName = person?.nickname?:(if (validProfile) profile.displayName else message.messageCreator)

    val menuOpen = remember { mutableStateOf(false) }
    val msgColor = if (message.isMine) Color(settings.messageColor).copy(alpha = 1.0f) else MaterialTheme.colorScheme.surface
    val needPadding = message.type != MessageDC.IMAGE
    val noNeedForBubble = message.type==MessageDC.BEGIN_CALL || message.type==MessageDC.ACCEPT_CALL ||
            message.type==MessageDC.END_CALL || message.type==MessageDC.INVITE || message.type==MessageDC.BUTTON
    val overflowing = remember { mutableStateOf(false) }
    val deleteAlertOpen = remember { mutableStateOf(false) }
    val pinAlertOpen = remember { mutableStateOf(false) }
    val editingMode = remember { mutableStateOf(false) }
    val canShare = isMobile&&(message.type==MessageDC.ANIMATED_IMAGE||message.type==MessageDC.IMAGE
            ||message.type==MessageDC.FILE||message.type==MessageDC.TEXT)

    @Composable
    fun applyMessageBubble(apply: Boolean, base: Modifier, width: Dp): Modifier {
        if(!apply) {
            return base.widthIn(max = width)
                .clip(
                    RoundedCornerShape(
                        topStart = settings.messageRounding.dp,
                        topEnd = settings.messageRounding.dp,
                        bottomStart = if (message.isMine || settings.messageUnifiedRounding) settings.messageRounding.dp else 0.dp,
                        bottomEnd = if (!message.isMine || settings.messageUnifiedRounding) settings.messageRounding.dp else 0.dp
                    )
                )
                .background(msgColor)
                .padding(horizontal = if (needPadding) 12.dp else 0.dp, vertical = if (needPadding) 8.dp else 0.dp)
        }
        return base
    }
    @Composable
    fun CantDecodeImagePlaceholder() {
        Box(Modifier.clip(RoundedCornerShape(10.dp))) {
            Row(
                Modifier
                    .background(Color.Gray.copy(alpha = 0.2f))
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.width(4.dp))
                Text("Изображение", color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.width(2.dp))
            }
        }
    }
    @Composable
    fun MessageTime() {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = message.time.toHHMMTime(),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 11.sp
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                modifier = Modifier.size(15.dp),
                imageVector = if (message.isDelivered || !message.isMine) Icons.Default.Check else Icons.Default.ArrowOutward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground
            )
            if (isPinned) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    modifier = Modifier.size(15.dp),
                    painter = painterResource(Res.drawable.pin),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        val isUniqueSender=!message.isMine && message.canDisplaySender() && message.chatType!=ChatDC.Companion.ChatTypes.CHAT && !sameSender
        if(isUniqueSender && settings.profileNearMessage) ProfileImage(person, message.messageCreator)
        BoxWithConstraints(Modifier.fillMaxWidth().altClickable({},{
            menuOpen.value = true
            sendHaptic(HAPTIC_EFFECT_CLICK)
        })) {
            val maxMessageWidth = maxWidth * settings.messageMaxWidth
            Box(
                modifier = applyMessageBubble(noNeedForBubble, Modifier
                    .altClickable({
                        if (message.type == MessageDC.IMAGE || message.type == MessageDC.ANIMATED_IMAGE) setImagePreview(message)
                    }, {})
                    .align(if (message.isMine) Alignment.CenterEnd else Alignment.CenterStart)
                    .pointerHoverIcon(if (message.type == MessageDC.IMAGE || message.type == MessageDC.ANIMATED_IMAGE) PointerIcon.Hand else PointerIcon.Default),
                    maxMessageWidth)
            ) {
                Column {
                    if(isUniqueSender)
                        Text(message.messageCreator, fontWeight = FontWeight.Bold,
                            color = Util.randomColor(message.messageCreator.hashCode()))
                    Row(verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        when (message.type) {
                            MessageDC.TEXT -> {
                                val decodedText = remember(message.data) { message.data.decodeToString() }
                                Column(Modifier.weight(1f, fill = false)) {
                                    if (renderMarkdown) {
                                        Markdown(
                                            annotator = markdownAnnotator(
                                                config = markdownAnnotatorConfig(
                                                    eolAsNewLine = true
                                                )
                                            ),
                                            typography = markdownTypography(
                                                h1 = TextStyle(fontSize = 25.sp),
                                                h2 = TextStyle(fontSize = 23.sp),
                                                h3 = TextStyle(fontSize = 21.5.sp),
                                                h4 = TextStyle(fontSize = 19.sp),
                                                h5 = TextStyle(fontSize = 17.5.sp),
                                                text = TextStyle(fontSize = 15.sp),
                                                inlineCode = TextStyle(fontSize = 15.sp),
                                                code = TextStyle(fontSize = 15.sp),
                                                textLink = TextLinkStyles(
                                                    style = SpanStyle(
                                                        fontSize = 15.sp,
                                                        color = ColorTheme.MessageAccent,
                                                        textDecoration = TextDecoration.Underline
                                                    )
                                                )
                                            ),
                                            content = decodedText,
                                            modifier = Modifier
                                        )
                                        overflowing.value = decodedText.length>16 || decodedText.contains("\n")
                                    } else {
                                        Text(
                                            text = decodedText,
                                            onTextLayout = { overflowing.value = it.didOverflowWidth || decodedText.contains("\n") },
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontSize = 15.sp,
                                        )
                                    }
                                    val previewableUrl =
                                        remember { Regex("https?://\\S+").find(decodedText)?.value }
                                    val descriptor by produceState<OpenGraphDescriptor?>(null) {
                                        if (previewableUrl != null) {
                                            try {
                                                value = OpenGraphParser.parse(previewableUrl)
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                                value = null
                                            }
                                        } else value = null
                                    }
                                    if (descriptor != null) {
                                        Spacer(Modifier.height(3.dp))
                                        Box(Modifier.clip(RoundedCornerShape(12.dp)).fillMaxWidth()) {
                                            Column(
                                                Modifier.background(Color.Gray.copy(0.2f)).padding(4.dp)
                                                    .fillMaxWidth()
                                            ) {
                                                Row {
                                                    Column(Modifier.weight(2.0f)) {
                                                        Text(
                                                            descriptor!!.url ?: previewableUrl!!,
                                                            color = MaterialTheme.colorScheme.onBackground.copy(
                                                                alpha = 0.7f
                                                            ),
                                                            fontSize = 10.sp
                                                        )
                                                        Text(
                                                            descriptor!!.title!!,
                                                            lineHeight = 16.sp,
                                                            fontSize = 16.sp,
                                                            color = MaterialTheme.colorScheme.onBackground
                                                        )
                                                        if (descriptor!!.description != null) {
                                                            Text(
                                                                descriptor!!.description!!,
                                                                fontSize = 12.sp,
                                                                lineHeight = 12.sp,
                                                                color = MaterialTheme.colorScheme.onBackground.copy(
                                                                    alpha = 0.8f
                                                                ),
                                                                overflow = TextOverflow.Ellipsis,
                                                                maxLines = 3
                                                            )
                                                        }
                                                    }
                                                    if (descriptor!!.imageUrl != null) {
                                                        AsyncImage(
                                                            modifier = Modifier.weight(1.0f),
                                                            model = descriptor!!.imageUrl!!,
                                                            contentDescription = null
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            MessageDC.IMAGE -> {
                                if (AppSettings.isInPowerSaveMode() && !settings.powerSaveSettings.decodeImages) {
                                    CantDecodeImagePlaceholder()
                                } else {
                                    var bitmap by remember(message.key) {
                                        mutableStateOf<ImageBitmap?>(null)
                                    }
                                    var ratio by remember(message.key) {
                                        mutableStateOf<Float?>(null)
                                    }
                                    var canDisplay by remember { mutableStateOf(true) }

                                    LaunchedEffect(message.key) {
                                        if(!KMPFile(message.data.decodeToString()).exists()) {
                                            canDisplay=false
                                            return@LaunchedEffect
                                        }
                                        val bmp = withContext(Dispatchers.Default) {
                                            getBitmapFromBytes(KMPFile(message.data.decodeToString()).kmpReadBytes())
                                        }
                                        bitmap = bmp
                                        ratio = bmp.width.toFloat() / bmp.height.toFloat()
                                    }
                                    if (!canDisplay) CantDecodeImagePlaceholder()

                                    val clampedRatio = (ratio?:1f).coerceIn(0.5f, 2.0f)
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 120.dp, max = 260.dp)
                                            .aspectRatio(clampedRatio)
                                            .animateContentSize()
                                    ) {
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap!!,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Gray.copy(alpha = 0.2f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .background(Color.Black.copy(alpha = 0.4f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    message.time.toHHMMTime(),
                                                    color = Color.White,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Icon(
                                                    modifier = Modifier.size(14.dp),
                                                    imageVector = if (message.isDelivered || !message.isMine)
                                                        Icons.Default.Check
                                                    else Icons.Default.ArrowOutward,
                                                    contentDescription = null,
                                                    tint = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MessageDC.ANIMATED_IMAGE -> {
                                if (AppSettings.isInPowerSaveMode() && !settings.powerSaveSettings.decodeImages) {
                                    CantDecodeImagePlaceholder()
                                } else {
                                    var gifBytes by remember(message.key) {
                                        mutableStateOf<ByteArray?>(null)
                                    }
                                    var ratio by remember(message.key) {
                                        mutableStateOf<Float?>(null)
                                    }
                                    var isLoading by remember(message.key) {
                                        mutableStateOf(true)
                                    }
                                    var canDisplay by remember { mutableStateOf(true) }

                                    LaunchedEffect(message.key) {
                                        if(!KMPFile(message.data.decodeToString()).exists()) {
                                            canDisplay=false
                                            return@LaunchedEffect
                                        }
                                        isLoading = true
                                        try {
                                            val bytes = withContext(Dispatchers.IO) {
                                                KMPFile(message.data.decodeToString()).kmpReadBytes()
                                            }

                                            withContext(Dispatchers.Default) {
                                                val frames = try {
                                                    GifDecoder.decode(bytes)
                                                } catch (_: Exception) {
                                                    emptyList()
                                                }

                                                if (frames.isNotEmpty()) {
                                                    val firstFrame = frames[0].bitmap
                                                    ratio =
                                                        firstFrame.width.toFloat() / firstFrame.height.toFloat()
                                                    gifBytes = bytes
                                                }
                                            }
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                    if (!canDisplay) CantDecodeImagePlaceholder()

                                    val clampedRatio = (ratio ?: 1f).coerceIn(0.5f, 2.0f)
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 120.dp, max = 260.dp)
                                            .aspectRatio(clampedRatio)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { setImagePreview(message) }
                                            .animateContentSize()
                                    ) {
                                        when {
                                            isLoading -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Gray.copy(alpha = 0.2f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                }
                                            }

                                            gifBytes != null -> {
                                                AnimatedGifImage(
                                                    bytes = gifBytes!!,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    animate = !(AppSettings.isInPowerSaveMode() && !settings.powerSaveSettings.animateGifs)
                                                )
                                            }

                                            else -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Gray.copy(alpha = 0.2f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.BrokenImage,
                                                        contentDescription = "Failed to load GIF",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(48.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .background(Color.Black.copy(alpha = 0.4f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    message.time.toHHMMTime(),
                                                    color = Color.White,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Icon(
                                                    modifier = Modifier.size(14.dp),
                                                    imageVector = if (message.isDelivered || !message.isMine)
                                                        Icons.Default.Check
                                                    else Icons.Default.ArrowOutward,
                                                    contentDescription = null,
                                                    tint = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MessageDC.FILE -> {
                                val savedAlready = remember { mutableStateOf(false) }
                                val path = remember { message.data.decodeToString() }
                                val fileName = path.substringAfterLast('/').substringAfterLast('\\')
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            scope.launch {
                                                FileSaver.save(message.data.decodeToString())
                                                snackBarHostState.showSnackbar("Файл сохранён")
                                                savedAlready.value = true
                                            }
                                        }
                                ) {
                                    Row(
                                        Modifier
                                            .background(Color.Gray.copy(alpha = 0.2f))
                                            .padding(vertical = 8.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            modifier = Modifier.size(20.dp),
                                            imageVector = if (savedAlready.value) Icons.Default.Check else Icons.Default.FileDownload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(fileName, color = MaterialTheme.colorScheme.onBackground)
                                        Spacer(Modifier.width(2.dp))
                                    }
                                }
                            }

                            MessageDC.AUDIO -> {
                                Column {
                                    AudioPlayerWidget(
                                        message.data.decodeToString(), Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Text(
                                            text = message.time.toHHMMTime(),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontSize = 11.sp
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Icon(
                                            modifier = Modifier.size(15.dp),
                                            imageVector = if (message.isDelivered || !message.isMine) Icons.Default.Check else Icons.Default.ArrowOutward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }

                            MessageDC.BEGIN_CALL -> {
                                fun getCallText(): String {
                                    return if (message.isMine) "Вы начали звонок"
                                    else "$opponentName начал(а) звонок"
                                }
                                Column(
                                    Modifier.fillMaxWidth().height(30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        Modifier.weight(1f).clip(RoundedCornerShape(30.dp))
                                            .background(Color.Black.copy(alpha = 0.2f))
                                            .padding(vertical = 5.dp, horizontal = 15.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(getCallText(), color = Color.White)
                                    }
                                }
                            }

                            MessageDC.ACCEPT_CALL -> {
                                fun getCallText(): String {
                                    return if (message.isMine) "Вы приняли звонок"
                                    else "$opponentName принял(а) звонок"
                                }
                                Column(
                                    Modifier.fillMaxWidth().height(30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        Modifier.weight(1f).clip(RoundedCornerShape(30.dp))
                                            .background(Color.Black.copy(alpha = 0.2f))
                                            .padding(vertical = 5.dp, horizontal = 15.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(getCallText(), color = Color.White)
                                    }
                                }
                            }

                            MessageDC.INVITE -> {
                                fun getText(): String {
                                    return if (message.isMine) "Вы пригласили ${message.data.decodeToString()}"
                                    else "$opponentName пригласил(а) ${message.data.decodeToString()}"
                                }
                                Column(
                                    Modifier.fillMaxWidth().height(30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        Modifier.weight(1f).clip(RoundedCornerShape(30.dp))
                                            .background(Color.Black.copy(alpha = 0.2f))
                                            .padding(vertical = 5.dp, horizontal = 15.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(getText(), color = Color.White)
                                    }
                                }
                            }

                            MessageDC.BUTTON -> {
                                val decodedText = remember(message.data) { message.data.decodeToString() }
                                if (decodedText.contains("|^|")) return@Box
                                Column(
                                    Modifier.fillMaxWidth().height(30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        Modifier.weight(1f).clip(RoundedCornerShape(30.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(vertical = 5.dp, horizontal = 15.dp).clickable {
                                                openUrlInBrowser(decodedText.split("|^|")[1])
                                            },
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(decodedText.split("|^|")[0], color = Color.White)
                                    }
                                }
                            }

                            else -> {
                                Text(
                                    "Неизвестный тип сообщения: ${message.type}",
                                    color = ColorTheme.Warning,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                        if (message.type==MessageDC.TEXT && !overflowing.value && settings.messageDisplayTime)
                            MessageTime()
                    }
                    if((message.type==MessageDC.FILE || (overflowing.value && message.type==MessageDC.TEXT)) && settings.messageDisplayTime) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            MessageTime()
                        }
                    }
                }
                if (menuOpen.value) {
                    DropdownMenu(
                        expanded = menuOpen.value,
                        onDismissRequest = { menuOpen.value = false },
                        modifier = Modifier
                            .width(230.dp)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        if (message.type == MessageDC.TEXT) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Скопировать",
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                onClick = {
                                    scope.launch {
                                        Clipboard().copyText(message.data.decodeToString())
                                    }
                                    menuOpen.value = false
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Сохранить",
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.FileDownload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                onClick = {
                                    scope.launch {
                                        FileSaver.save(message.data.decodeToString())
                                        snackBarHostState.showSnackbar(
                                            if (message.type == MessageDC.IMAGE || message.type == MessageDC.ANIMATED_IMAGE)
                                                "Изображение сохранено" else "Файл сохранён"
                                        )
                                    }
                                    menuOpen.value = false
                                }
                            )
                        }
                        if (message.type == MessageDC.IMAGE || message.type == MessageDC.ANIMATED_IMAGE) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Скопировать",
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                onClick = {
                                    scope.launch {
                                        Clipboard().copyImage(message.data.decodeToString())
                                        snackBarHostState.showSnackbar("Изображение скопировано")
                                    }
                                    menuOpen.value = false
                                }
                            )
                        }
                        if (canShare) {
                            DropdownMenuItem(
                                text = { Text("Поделиться", color = MaterialTheme.colorScheme.onBackground) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    if(message.type==MessageDC.ANIMATED_IMAGE||message.type==MessageDC.IMAGE||message.type==MessageDC.FILE)
                                        Sharing().file(message.data.decodeToString())
                                    else Sharing().text(message.data.decodeToString())
                                    menuOpen.value = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if(isPinned) "Открепить" else "Закрепить", color = MaterialTheme.colorScheme.onBackground) },
                            leadingIcon = {
                                Icon(
                                    painter = if(isPinned) painterResource(Res.drawable.unpin) else painterResource(Res.drawable.pin),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp).rotate(45.0f)
                                )
                            },
                            onClick = {
                                pinAlertOpen.value = true
                                menuOpen.value = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                deleteAlertOpen.value = true
                                menuOpen.value = false
                            }
                        )
                        Text(message.time.toLocalDateTime().toTimeMark())
                    }
                }
            }
        }
    }
    if (deleteAlertOpen.value) {
        val forEveryone = mutableStateOf(true)
        AlertDialog(
            onDismissRequest = { deleteAlertOpen.value = false },
            title = {
                Text(
                    "Удалить сообщения",
                    color = MaterialTheme.colorScheme.onBackground
                ) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(forEveryone.value, {forEveryone.value=it})
                    Text("Удалить для всех")
                }
            },
            confirmButton = {
                Text("Подтвердить", Modifier.clickable {
                    scope.launch {
                        if(!forEveryone.value) Repository.messagesDao.delete(message)
                    }
                    if(forEveryone.value) deleteMessage(message.time)
                    deleteAlertOpen.value = false
                }) },
            dismissButton = {
                Text("Отмена", Modifier.clickable {
                    deleteAlertOpen.value = false
                })
            }
        )
    }
    if (pinAlertOpen.value) {
        val forEveryone = mutableStateOf(true)
        AlertDialog(
            onDismissRequest = { pinAlertOpen.value = false },
            title = {
                Text(
                    "Закрепить сообщения",
                    color = MaterialTheme.colorScheme.onBackground
                ) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(forEveryone.value, {forEveryone.value=it})
                    Text("Закрепить для всех")
                }
            },
            confirmButton = {
                Text("Подтвердить", Modifier.clickable {
                    pinMessage(message, forEveryone.value)
                    pinAlertOpen.value = false
                }) },
            dismissButton = {
                Text("Отмена", Modifier.clickable {
                    pinAlertOpen.value = false
                })
            }
        )
    }
}