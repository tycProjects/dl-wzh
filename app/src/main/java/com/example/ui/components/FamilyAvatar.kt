package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold

val OnlineGreen = Color(0xFF22C55E)

data class ChatThemeSpec(
  val id: String,
  val label: String,
  val backdropTop: Color,
  val backdropBottom: Color,
  val accentColor: Color,
)

val primeChatThemes =
  listOf(
    ChatThemeSpec(
      id = "OBSIDIAN_GOLD",
      label = "Obsidian Gold",
      backdropTop = Color(0xFF0A0904),
      backdropBottom = Color(0xFF000000),
      accentColor = PureGold,
    ),
    ChatThemeSpec(
      id = "ROYAL_EMERALD",
      label = "Royal Emerald",
      backdropTop = Color(0xFF051811),
      backdropBottom = Color(0xFF000000),
      accentColor = Color(0xFF34D399),
    ),
    ChatThemeSpec(
      id = "MIDNIGHT_SAPPHIRE",
      label = "Midnight Sapphire",
      backdropTop = Color(0xFF071124),
      backdropBottom = Color(0xFF000000),
      accentColor = Color(0xFF60A5FA),
    ),
    ChatThemeSpec(
      id = "VELVET_CRIMSON",
      label = "Velvet Crimson",
      backdropTop = Color(0xFF1D070B),
      backdropBottom = Color(0xFF000000),
      accentColor = Color(0xFFFCA5A5),
    ),
  )

fun resolveChatTheme(themeId: String): ChatThemeSpec =
  primeChatThemes.firstOrNull { it.id == themeId } ?: primeChatThemes.first()

@Composable
fun FamilyAvatar(
  avatarKey: String,
  contactName: String,
  size: Dp = 54.dp,
  showOnlineDot: Boolean = false,
  isGroup: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val drawableRes =
    when (avatarKey.lowercase()) {
      "baba" -> R.drawable.img_avatar_baba_1796536625895
      "ammi" -> R.drawable.img_avatar_ammi_1796536626425
      "sara" -> R.drawable.img_avatar_sara_1796536626971
      else -> null
    }

  Box(modifier = modifier.size(size)) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .clip(CircleShape)
          .background(CharcoalSurface)
          .border(
            width = 1.5.dp,
            brush = Brush.linearGradient(listOf(PureGold, AntiqueGold)),
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      if (isGroup || drawableRes == null) {
        Icon(
          imageVector = Icons.Rounded.Groups,
          contentDescription = contactName,
          tint = PureGold,
          modifier = Modifier.size(size * 0.54f),
        )
      } else {
        Image(
          painter = painterResource(id = drawableRes),
          contentDescription = contactName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }
    }

    if (showOnlineDot) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(x = (-1).dp, y = (-1).dp)
            .size((size.value * 0.26f).dp.coerceIn(11.dp, 15.dp))
            .clip(CircleShape)
            .background(ObsidianBlack)
            .padding(2.dp)
            .clip(CircleShape)
            .background(OnlineGreen)
      )
    }
  }
}

@Composable
fun GoldenTickBadge(
  modifier: Modifier = Modifier,
  size: Dp = 16.dp,
) {
  Icon(
    imageVector = Icons.Rounded.Verified,
    contentDescription = "Verified Prime Family Member",
    tint = PureGold,
    modifier = modifier.size(size),
  )
}
