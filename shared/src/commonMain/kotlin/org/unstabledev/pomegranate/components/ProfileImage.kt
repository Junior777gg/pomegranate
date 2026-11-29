package org.unstabledev.pomegranate.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.unstabledev.pomegranate.Repository
import org.unstabledev.pomegranate.common.Util
import org.unstabledev.pomegranate.database.ChatDC
import org.unstabledev.pomegranate.database.PersonDC
import org.unstabledev.pomegranate.database.deserialize
import kotlin.random.Random

@Composable
fun ProfileImage(chat: ChatDC, size: Dp = 50.dp, fontSize: TextUnit = 18.sp, useEmoji: Boolean = false) {
    val isOnline = false
    when (chat.chatType) {
        ChatDC.Companion.ChatTypes.CHAT -> {
            val partnerEmail = chat.personsEmails[0]
            val profile = runBlocking {Repository.personsDao.getByEmail(partnerEmail)?.profile?.deserialize()}
            Box(Modifier.size(size)) {
                if (profile?.profileUrl?.isNotBlank() ?: false) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = profile.displayName,
                        modifier = Modifier
                            .size(size)
                            .clip(if (isOnline) CircleWithCutoutShape(0.4f) else CircleShape)
                    )
                } else GeneratedProfileImage(partnerEmail, size, fontSize, isOnline, useEmoji)
                if (isOnline) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(size * 0.3f).clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                }
            }
        }

        ChatDC.Companion.ChatTypes.GROUP ->{
            GeneratedProfileImage(chat.chatName, size, fontSize, isOnline, useEmoji)
        }
    }
}

@Composable
fun ProfileImage(personDC: PersonDC?, email: String, size: Dp = 50.dp, fontSize: TextUnit = 18.sp, useEmoji: Boolean = false) {
    val isOnline = false
    val partnerEmail = personDC?.personEmail?:email
    val profile = personDC?.profile?.deserialize()
    Box(Modifier.size(size)) {
        if (profile?.profileUrl?.isNotBlank() ?: false) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = profile.displayName,
                modifier = Modifier
                    .size(size)
                    .clip(if (isOnline) CircleWithCutoutShape(0.4f) else CircleShape)
            )
        } else GeneratedProfileImage(partnerEmail, size, fontSize, isOnline, useEmoji)
        if (isOnline) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(size * 0.3f).clip(CircleShape)
                    .background(Color(0xFF4CAF50))
            )
        }
    }
}

private val availableEmojis: List<String> =
    listOf("🎈","🎆","🎇","🧨","✨","🎉","🎊","🎃","🎄","🎁","🎞","🎟","🎠","🎡","🎢","🎪","🎭","🎨","🧶",
        "🥽","👔","🧦","👗","👑","🎩","🎓","💎","⚽","⚾","🏀","🏈","🎱","🏆","🎮","🕹","🎲","🔮","🧸","🪀",
        "🎵","🧪","💊","🧰","💿","💾","📡","💡","🍕","🍔","🥞","🧀","🍭","🍺","🍌","🥝","🍉","🍑","🍓","🍆",
        "🌶","🥔","🥦","❤","☢")


@Composable
fun GeneratedProfileImage(
    name: String,
    size: Dp = 50.dp,
    fontSize: TextUnit = 18.sp,
    isOnline: Boolean = false,
    useEmoji: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(if (isOnline) CircleWithCutoutShape(0.4f) else CircleShape)
            .background(Util.randomColor(name.hashCode())),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if(useEmoji) availableEmojis[Random(name.hashCode()).nextInt(availableEmojis.size-1)].toString()
            else name.take(1).uppercase(),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium
        )
    }
}