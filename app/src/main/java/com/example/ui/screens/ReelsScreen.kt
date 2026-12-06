package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.ReelComment
import com.example.data.ReelItem
import com.example.ui.components.FamilyAvatar
import com.example.ui.components.GoldenCrownEmblem
import com.example.ui.components.GoldenTickBadge
import com.example.ui.state.HubStreamState
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
  reelsState: HubStreamState<List<ReelItem>>,
  activeReelIdForComments: String?,
  reelCommentsState: HubStreamState<List<ReelComment>>,
  onToggleLike: (ReelItem) -> Unit,
  onOpenComments: (String?) -> Unit,
  onAddComment: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var localClipUri by remember { mutableStateOf<Uri?>(null) }

  val clipPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) localClipUri = uri
    }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .testTag("reels_screen"),
  ) {
    when (reelsState) {
      is HubStreamState.Loading -> {
        CircularProgressIndicator(color = PureGold, modifier = Modifier.align(Alignment.Center))
      }
      is HubStreamState.Error -> {
        Text(
          text = reelsState.message,
          color = ErrorAmber,
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        )
      }
      is HubStreamState.Success -> {
        val reels = reelsState.data
        if (reels.isEmpty()) {
          Text(
            text = "No Family Reels yet.",
            color = ChampagneGold,
            modifier = Modifier.align(Alignment.Center),
          )
        } else {
          val pagerState = rememberPagerState(pageCount = { reels.size })
          VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
          ) { page ->
            val reel = reels[page]
            ReelCardPage(
              reel = reel,
              localVideoUri = if (page == 0) localClipUri else null,
              onToggleLike = { onToggleLike(reel) },
              onOpenComments = { onOpenComments(reel.id) },
              onShareReel = {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                      Intent.EXTRA_TEXT,
                      "${reel.authorName} on PRIME FAMILY Reels: \"${reel.title}\" (${reel.musicTitle})",
                    )
                  }
                context.startActivity(Intent.createChooser(shareIntent, "Share Family Reel"))
              },
            )
          }
        }
      }
    }

    // Floating Luxury Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.reels_title),
        style =
          MaterialTheme.typography.titleLarge.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
          ),
      )

      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(ObsidianBlack.copy(alpha = 0.7f))
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
            .clickable {
              clipPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
              )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("pick_reel_video_button"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Preview video", tint = PureGold, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Play Clip", style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold))
      }
    }
  }

  if (activeReelIdForComments != null) {
    var commentDraft by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = { onOpenComments(null) },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = DeepOnyx,
      contentColor = IvoryText,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      ) {
        Text(
          text = "Family Comments",
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelFontFamily, color = PureGold),
        )
        Spacer(modifier = Modifier.height(10.dp))

        when (reelCommentsState) {
          is HubStreamState.Loading -> {
            CircularProgressIndicator(color = PureGold, modifier = Modifier.align(Alignment.CenterHorizontally))
          }
          is HubStreamState.Error -> {
            Text(reelCommentsState.message, color = ErrorAmber)
          }
          is HubStreamState.Success -> {
            if (reelCommentsState.data.isEmpty()) {
              Text(
                text = "Be the first family member to leave a warm note.",
                color = MutedGold,
                modifier = Modifier.padding(vertical = 18.dp),
              )
            } else {
              LazyColumn(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(reelCommentsState.data, key = { it.id }) { comment ->
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalSurface)
                        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    FamilyAvatar(
                      avatarKey = comment.authorName.lowercase(),
                      contactName = comment.authorName,
                      size = 34.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(comment.authorName, color = PureGold, style = MaterialTheme.typography.labelMedium)
                      Text(comment.text, color = IvoryText, style = MaterialTheme.typography.bodyMedium)
                    }
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = commentDraft,
            onValueChange = { commentDraft = it },
            placeholder = { Text("Write a golden comment...", color = MutedGold) },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PureGold,
                unfocusedBorderColor = SubtleGoldOutline,
                focusedContainerColor = CharcoalSurface,
                unfocusedContainerColor = CharcoalSurface,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
              ),
            modifier = Modifier.weight(1f).testTag("reel_comment_input"),
          )
          IconButton(
            onClick = {
              if (commentDraft.isNotBlank()) {
                onAddComment(activeReelIdForComments, commentDraft)
                commentDraft = ""
              }
            },
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(PureGold)
                .testTag("reel_comment_send_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send comment", tint = ObsidianBlack)
          }
        }
      }
    }
  }
}

@Composable
private fun ReelCardPage(
  reel: ReelItem,
  localVideoUri: Uri?,
  onToggleLike: () -> Unit,
  onOpenComments: () -> Unit,
  onShareReel: () -> Unit,
) {
  var isPlaying by remember { mutableStateOf(true) }
  val infinite = rememberInfiniteTransition(label = "reel_anim_${reel.id}")
  val phase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 6.283f,
      animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
      label = "reel_phase",
    )

  val palette =
    when (reel.accentStyle.uppercase()) {
      "EMERALD" -> listOf(Color(0xFF041C14), ObsidianBlack, Color(0xFF102A1E))
      "SAPPHIRE" -> listOf(Color(0xFF081229), ObsidianBlack, Color(0xFF132245))
      else -> listOf(Color(0xFF1E1705), ObsidianBlack, Color(0xFF161004))
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(palette))
        .clickable { isPlaying = !isPlaying },
  ) {
    if (localVideoUri != null) {
      AndroidView(
        factory = { ctx ->
          VideoView(ctx).apply {
            setVideoURI(localVideoUri)
            setOnPreparedListener { mp ->
              mp.isLooping = true
              if (isPlaying) start()
            }
          }
        },
        update = { view ->
          if (isPlaying && !view.isPlaying) view.start() else if (!isPlaying && view.isPlaying) view.pause()
        },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      // Animated Luxury Visual Backdrop
      Canvas(modifier = Modifier.fillMaxSize()) {
        val activePhase = if (isPlaying) phase else 0.8f
        val barCount = 28
        val barWidth = size.width / (barCount * 1.6f)
        for (i in 0 until barCount) {
          val wave = ((sin(activePhase + i * 0.45f) + 1f) * 0.5f)
          val barH = size.height * (0.06f + wave * 0.14f)
          val x = (i + 0.5f) * (size.width / barCount)
          drawLine(
            color = PureGold.copy(alpha = 0.22f + wave * 0.28f),
            start = Offset(x, size.height * 0.55f - barH / 2f),
            end = Offset(x, size.height * 0.55f + barH / 2f),
            strokeWidth = barWidth,
          )
        }
        drawCircle(
          brush =
            Brush.radialGradient(
              listOf(PureGold.copy(alpha = 0.22f), AntiqueGold.copy(alpha = 0.06f), Color.Transparent)
            ),
          radius = size.minDimension * 0.45f,
          center = Offset(size.width / 2f, size.height * 0.36f),
        )
      }

      Column(
        modifier = Modifier.align(Alignment.Center).padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        GoldenCrownEmblem(size = 86.dp, showAmbientAura = true)
        Spacer(modifier = Modifier.height(12.dp))
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(ObsidianBlack.copy(alpha = 0.65f))
              .border(1.5.dp, PureGold, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pause reel" else "Play reel",
            tint = PureGold,
            modifier = Modifier.size(30.dp),
          )
        }
      }
    }

    // Right Vertical Action Stack (Golden Heart, Comment, Share)
    Column(
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 36.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
          onClick = onToggleLike,
          modifier =
            Modifier.size(52.dp)
              .clip(CircleShape)
              .background(ObsidianBlack.copy(alpha = 0.65f))
              .border(1.dp, if (reel.liked) PureGold else SubtleGoldOutline, CircleShape)
              .testTag("reel_like_button_${reel.id}"),
        ) {
          Icon(
            imageVector = if (reel.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Like reel",
            tint = if (reel.liked) PureGold else IvoryText,
            modifier = Modifier.size(28.dp),
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = reel.likesCount.toString(),
          style = MaterialTheme.typography.labelMedium.copy(color = if (reel.liked) PureGold else IvoryText),
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
          onClick = onOpenComments,
          modifier =
            Modifier.size(52.dp)
              .clip(CircleShape)
              .background(ObsidianBlack.copy(alpha = 0.65f))
              .border(1.dp, SubtleGoldOutline, CircleShape)
              .testTag("reel_comment_button_${reel.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ChatBubbleOutline,
            contentDescription = "Comments",
            tint = IvoryText,
            modifier = Modifier.size(26.dp),
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = reel.commentsCount.toString(),
          style = MaterialTheme.typography.labelMedium.copy(color = IvoryText),
        )
      }

      IconButton(
        onClick = onShareReel,
        modifier =
          Modifier.size(52.dp)
            .clip(CircleShape)
            .background(ObsidianBlack.copy(alpha = 0.65f))
            .border(1.dp, SubtleGoldOutline, CircleShape)
            .testTag("reel_share_button_${reel.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Share,
          contentDescription = "Share reel",
          tint = PureGold,
          modifier = Modifier.size(26.dp),
        )
      }
    }

    // Bottom Left Author & Caption Overlay
    Column(
      modifier =
        Modifier.align(Alignment.BottomStart)
          .fillMaxWidth(0.78f)
          .padding(start = 20.dp, bottom = 30.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        FamilyAvatar(
          avatarKey = reel.authorName.lowercase(),
          contactName = reel.authorName,
          size = 44.dp,
          showOnlineDot = true,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = reel.authorName,
          style = MaterialTheme.typography.titleMedium.copy(color = IvoryText, fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.width(6.dp))
        GoldenTickBadge(size = 16.dp)
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = reel.title,
        style = MaterialTheme.typography.bodyLarge.copy(color = IvoryText),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(ObsidianBlack.copy(alpha = 0.72f))
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = PureGold, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = reel.musicTitle,
          style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
