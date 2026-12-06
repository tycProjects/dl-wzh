package com.example.ui.screens

import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.LanguageCloneResult
import com.example.ui.components.LuxuryGoldButton
import com.example.ui.components.speakWithVoiceClone
import com.example.ui.state.AiMotionStoryBundle
import com.example.ui.state.AiTaskState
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
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LanguageCloneBottomSheet(
  state: AiTaskState<LanguageCloneResult>,
  tts: TextToSpeech?,
  onRunClone: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var urduInput by remember { mutableStateOf("Assalam o Alaikum Baba, aaj raat sab ghar par milte hain.") }
  var selectedVoiceStyle by remember { mutableStateOf("Warm Elder (0.92x)") }
  val pitch =
    when (selectedVoiceStyle) {
      "Warm Elder (0.92x)" -> 0.88f
      "Crisp Studio (1.0x)" -> 1.0f
      else -> 1.08f
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = DeepOnyx,
    contentColor = IvoryText,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .testTag("language_clone_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Language Clone (Urdu -> Regional)",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = CinzelFontFamily, color = PureGold),
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MutedGold)
        }
      }

      Text(
        text = "Translate Urdu into Sindhi, Pashto, and English while preserving your exact speaking cadence.",
        style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold.copy(alpha = 0.8f)),
      )

      OutlinedTextField(
        value = urduInput,
        onValueChange = { urduInput = it },
        label = { Text("Urdu / Roman Urdu Phrase", color = MutedGold) },
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PureGold,
            unfocusedBorderColor = SubtleGoldOutline,
            focusedTextColor = IvoryText,
            unfocusedTextColor = IvoryText,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Warm Elder (0.92x)", "Crisp Studio (1.0x)", "Gentle Youth (1.08x)").forEach { style ->
          FilterChip(
            selected = selectedVoiceStyle == style,
            onClick = { selectedVoiceStyle = style },
            label = { Text(style) },
            colors =
              FilterChipDefaults.filterChipColors(
                containerColor = CharcoalSurface,
                labelColor = IvoryText,
                selectedContainerColor = PureGold,
                selectedLabelColor = ObsidianBlack,
              ),
          )
        }
      }

      LuxuryGoldButton(
        text = "CLONE & TRANSLATE",
        onClick = { onRunClone(urduInput) },
        enabled = state !is AiTaskState.Loading,
        testTag = "run_language_clone_button",
      )

      when (state) {
        is AiTaskState.Loading -> {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureGold, strokeWidth = 2.dp)
            Text("Translating with voice profile...", color = ChampagneGold)
          }
        }
        is AiTaskState.Error -> {
          Text(state.message, color = ErrorAmber)
        }
        is AiTaskState.Success -> {
          val res = state.data
          Text(
            text = "Voice Cadence: ${res.voiceToneNote}",
            style = MaterialTheme.typography.labelMedium.copy(color = PureGold),
          )
          LanguageCloneCard("Sindhi", res.sindhi) {
            speakWithVoiceClone(tts, res.sindhi, "sd", pitch = pitch)
          }
          LanguageCloneCard("Pashto", res.pashto) {
            speakWithVoiceClone(tts, res.pashto, "ps", pitch = pitch)
          }
          LanguageCloneCard("English", res.english) {
            speakWithVoiceClone(tts, res.english, "en", pitch = pitch)
          }
        }
        AiTaskState.Idle -> Unit
      }
    }
  }
}

@Composable
private fun LanguageCloneCard(
  languageName: String,
  text: String,
  onPlayVoice: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(CharcoalSurface)
        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(14.dp))
        .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(languageName, style = MaterialTheme.typography.labelMedium.copy(color = PureGold, fontWeight = FontWeight.Bold))
      Spacer(modifier = Modifier.height(4.dp))
      Text(text, style = MaterialTheme.typography.bodyLarge.copy(color = IvoryText))
    }
    IconButton(onClick = onPlayVoice) {
      Icon(Icons.Rounded.VolumeUp, contentDescription = "Play $languageName voice", tint = PureGold)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallSummaryBottomSheet(
  state: AiTaskState<String>,
  onSummarize: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var transcript by remember {
    mutableStateOf(
      "Baba: Let's plan Ammi's birthday dinner for Dec 18 at 8 PM. " +
        "Sara: I will order the golden flower bouquet and cake. " +
        "Me: I added Rs 12,500 grocery Kharcha to the Family tracker."
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = DeepOnyx,
    contentColor = IvoryText,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .testTag("call_summary_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Summarize, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Call Recording Summary",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = CinzelFontFamily, color = PureGold),
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MutedGold)
        }
      }

      OutlinedTextField(
        value = transcript,
        onValueChange = { transcript = it },
        label = { Text("Call Recording Transcript / Notes", color = MutedGold) },
        minLines = 3,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PureGold,
            unfocusedBorderColor = SubtleGoldOutline,
            focusedTextColor = IvoryText,
            unfocusedTextColor = IvoryText,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      LuxuryGoldButton(
        text = "SUMMARIZE & SAVE TO CHAT",
        onClick = { onSummarize(transcript) },
        enabled = state !is AiTaskState.Loading,
        testTag = "run_call_summary_button",
      )

      when (state) {
        is AiTaskState.Loading -> {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureGold, strokeWidth = 2.dp)
            Text("Gemini AI summarizing call...", color = ChampagneGold)
          }
        }
        is AiTaskState.Error -> Text(state.message, color = ErrorAmber)
        is AiTaskState.Success -> {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CharcoalSurface)
                .border(1.dp, PureGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .padding(14.dp)
          ) {
            Text(state.data, color = IvoryText, style = MaterialTheme.typography.bodyMedium)
          }
        }
        AiTaskState.Idle -> Unit
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoToVideoSheet(
  state: AiTaskState<AiMotionStoryBundle>,
  onPickPhoto: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = DeepOnyx,
    contentColor = IvoryText,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .testTag("photo_to_video_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Movie, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "AI Photo to Video",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = CinzelFontFamily, color = PureGold),
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MutedGold)
        }
      }

      when (state) {
        is AiTaskState.Idle -> {
          Text(
            text = "Select a family photo to transform into a cinematic Ken Burns motion reel with Gemini AI captions.",
            style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold.copy(alpha = 0.8f)),
            textAlign = TextAlign.Center,
          )
          LuxuryGoldButton(
            text = "SELECT PHOTO & ANIMATE",
            onClick = onPickPhoto,
            testTag = "pick_photo_to_video_button",
          )
        }
        is AiTaskState.Loading -> {
          CircularProgressIndicator(color = PureGold)
          Text("Gemini Vision is directing your golden motion reel...", color = ChampagneGold)
        }
        is AiTaskState.Error -> {
          Text(state.message, color = ErrorAmber)
          OutlinedButton(onClick = onPickPhoto) { Text("Try Another Photo", color = PureGold) }
        }
        is AiTaskState.Success -> {
          MotionReelPlayer(bundle = state.data)
          OutlinedButton(onClick = onPickPhoto) { Text("Create Another Reel", color = PureGold) }
        }
      }
    }
  }
}

@Composable
private fun MotionReelPlayer(bundle: AiMotionStoryBundle) {
  val transition = rememberInfiniteTransition(label = "ken_burns")
  val scale by
    transition.animateFloat(
      initialValue = 1.0f,
      targetValue = 1.24f,
      animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Reverse),
      label = "zoom",
    )
  val panX by
    transition.animateFloat(
      initialValue = -18f,
      targetValue = 18f,
      animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
      label = "pan",
    )

  var sceneIndex by remember { mutableIntStateOf(0) }
  LaunchedEffect(bundle.storyboard.sceneCaptions) {
    while (true) {
      delay(2600)
      sceneIndex = (sceneIndex + 1) % bundle.storyboard.sceneCaptions.size.coerceAtLeast(1)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(260.dp)
        .clip(RoundedCornerShape(18.dp))
        .border(1.5.dp, PureGold, RoundedCornerShape(18.dp))
        .background(ObsidianBlack),
  ) {
    Image(
      bitmap = bundle.bitmap.asImageBitmap(),
      contentDescription = bundle.storyboard.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxSize().graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationX = panX
        },
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.85f))
            )
          )
    )
    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PureGold, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(bundle.storyboard.title, color = PureGold, fontFamily = CinzelFontFamily, fontWeight = FontWeight.Bold)
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = bundle.storyboard.sceneCaptions.getOrElse(sceneIndex) { "" },
        style = MaterialTheme.typography.titleMedium.copy(color = IvoryText),
      )
      Spacer(modifier = Modifier.height(4.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(bundle.storyboard.musicMood, style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
      }
    }
  }
}
