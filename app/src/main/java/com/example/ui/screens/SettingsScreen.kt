package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DiscFull
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.bouncyTap
import com.example.ui.theme.AlunCrimson
import com.example.ui.theme.AlunCyan
import com.example.ui.theme.AlunIndigo
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppearanceStyle
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  currentLanguage: AppLanguage,
  currentStyle: AppearanceStyle,
  currentThemeMode: ThemeMode,
  glassBlurPercent: Float,
  gradientBackgroundEnabled: Boolean = true,
  isSignedIn: Boolean,
  accountDisplayName: String?,
  isSpotifySignedIn: Boolean,
  isYtMusicConnected: Boolean,
  bottomPadding: Dp,
  onSelectLanguage: (AppLanguage) -> Unit,
  onSelectStyle: (AppearanceStyle) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onChangeGlassBlurPercent: (Float) -> Unit,
  onToggleGradientBackground: (Boolean) -> Unit = {},
  onOpenAccountMenu: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }
  val strings = LocalAlunStrings.current

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Navigation & Title
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = strings.backLabel,
            tint = MaterialTheme.colorScheme.onBackground,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = strings.settingsSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 1. Language Selector (Bahasa Indonesia, English US, English UK)
    item {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              imageVector = Icons.Filled.Language,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = strings.settingsLanguageSection,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = strings.settingsLanguageDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
              val selected = currentLanguage == lang
              val borderColor by
                animateColorAsState(
                  targetValue =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  label = "lang_border_${lang.name}",
                )
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                      width = if (selected) 2.dp else 1.dp,
                      color = borderColor,
                      shape = RoundedCornerShape(14.dp),
                    )
                    .background(
                      if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                    .bouncyTap { onSelectLanguage(lang) }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("settings_lang_${lang.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = lang.displayName,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      }
    }

    // 2. Dark / Light / System Mode (moved out of main Home header)
    item {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.settingsLightModeSection,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = strings.settingsLightModeDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
              val icon =
                when (mode) {
                  ThemeMode.LIGHT -> Icons.Filled.LightMode
                  ThemeMode.DARK -> Icons.Filled.DarkMode
                  ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                }
              val label =
                when (mode) {
                  ThemeMode.LIGHT -> strings.themeLight
                  ThemeMode.DARK -> strings.themeDark
                  ThemeMode.SYSTEM -> strings.themeSystem
                }
              SegmentedButton(
                selected = currentThemeMode == mode,
                onClick = { onSelectThemeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text(label, maxLines = 1) },
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .bouncyTap { onToggleGradientBackground(!gradientBackgroundEnabled) }
                .padding(vertical = 4.dp)
                .testTag("settings_gradient_bg_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (gradientBackgroundEnabled) {
                      Brush.linearGradient(listOf(AlunCrimson, AlunIndigo, AlunCyan))
                    } else {
                      Brush.linearGradient(
                        listOf(
                          MaterialTheme.colorScheme.surfaceVariant,
                          MaterialTheme.colorScheme.surfaceVariant,
                        )
                      )
                    }
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Gradient,
                contentDescription = null,
                tint = if (gradientBackgroundEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = strings.playerTools.gradientBgTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = strings.playerTools.gradientBgDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = gradientBackgroundEnabled,
              onCheckedChange = onToggleGradientBackground,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_gradient_bg_switch"),
            )
          }
        }
      }
    }

    // 3. Design Style + Liquid Glass 0%-100% Blur (moved out of main Home header)
    item {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = strings.settingsDesignStyleSection,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = strings.settingsDesignStyleDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppearanceStyle.entries.forEach { style ->
              val selected = style == currentStyle
              val borderColor by
                animateColorAsState(
                  targetValue =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  label = "settings_style_border_${style.name}",
                )
              val previewBrush =
                when (style) {
                  AppearanceStyle.LIQUID_GLASS ->
                    Brush.linearGradient(listOf(AlunCrimson, AlunIndigo, AlunCyan))
                  AppearanceStyle.MATERIAL_YOU ->
                    Brush.linearGradient(
                      listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                    )
                  AppearanceStyle.CLASSIC ->
                    Brush.linearGradient(listOf(Color(0xFF1A1A1F), AlunCrimson))
                }
              val styleIcon =
                when (style) {
                  AppearanceStyle.LIQUID_GLASS -> Icons.Filled.AutoAwesome
                  AppearanceStyle.MATERIAL_YOU -> Icons.Filled.Palette
                  AppearanceStyle.CLASSIC -> Icons.Filled.DiscFull
                }
              val styleTitle =
                when (style) {
                  AppearanceStyle.LIQUID_GLASS -> strings.styleLiquidGlassName
                  AppearanceStyle.MATERIAL_YOU -> strings.styleMaterialYouName
                  AppearanceStyle.CLASSIC -> strings.styleClassicName
                }
              val styleDesc =
                when (style) {
                  AppearanceStyle.LIQUID_GLASS -> strings.styleLiquidGlassDesc
                  AppearanceStyle.MATERIAL_YOU -> strings.styleMaterialYouDesc
                  AppearanceStyle.CLASSIC -> strings.styleClassicDesc
                }

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                      width = if (selected) 2.dp else 1.dp,
                      color = borderColor,
                      shape = RoundedCornerShape(18.dp),
                    )
                    .background(
                      if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                    .bouncyTap { onSelectStyle(style) }
                    .padding(14.dp)
                    .testTag("style_option_${style.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(previewBrush),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = styleIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = styleTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = styleDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp).clip(CircleShape),
                  )
                }
              }
            }
          }

          AnimatedVisibility(visible = currentStyle == AppearanceStyle.LIQUID_GLASS) {
            val blurPctInt = glassBlurPercent.roundToInt().coerceIn(0, 100)
            val previewBlurDp = (glassBlurPercent.coerceIn(0f, 100f) / 100f) * 48f

            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                  .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(
                    imageVector = Icons.Filled.BlurOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = strings.glassBlurTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  )
                }
                Text(
                  text = "$blurPctInt%",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.testTag("glass_blur_percent_text"),
                )
              }

              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E1220))
              ) {
                Row(
                  modifier =
                    Modifier.matchParentSize()
                      .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && previewBlurDp > 0f) {
                          Modifier.blur(previewBlurDp.dp, BlurredEdgeTreatment.Rectangle)
                        } else {
                          Modifier
                        }
                      )
                      .padding(horizontal = 14.dp),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(AlunCrimson))
                  Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(AlunIndigo))
                  Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(AlunCyan))
                  Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFF59E0B)))
                }
                val frostFactor = (blurPctInt / 100f).coerceIn(0f, 1f)
                Box(
                  modifier =
                    Modifier.matchParentSize()
                      .background(
                        Brush.verticalGradient(
                          colors =
                            listOf(
                              Color(0xFF28314D).copy(alpha = 0.20f + 0.42f * frostFactor),
                              Color(0xFF13192D).copy(alpha = 0.16f + 0.36f * frostFactor),
                            )
                        )
                      )
                      .background(
                        Brush.linearGradient(
                          colors =
                            listOf(
                              Color.White.copy(alpha = 0.14f * frostFactor),
                              Color.Transparent,
                              AlunCyan.copy(alpha = 0.10f * frostFactor),
                            )
                        )
                      )
                      .border(1.1.dp, Color.White.copy(alpha = 0.32f + 0.36f * frostFactor), RoundedCornerShape(14.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = strings.glassBlurPreviewLabel(blurPctInt),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                }
              }

              Slider(
                value = glassBlurPercent.coerceIn(0f, 100f),
                onValueChange = { onChangeGlassBlurPercent(it.roundToInt().toFloat()) },
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth().testTag("glass_blur_slider"),
              )

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf(0, 25, 50, 75, 100).forEach { preset ->
                  FilterChip(
                    selected = blurPctInt == preset,
                    onClick = { onChangeGlassBlurPercent(preset.toFloat()) },
                    label = { Text("$preset%") },
                    modifier = Modifier.testTag("glass_blur_preset_$preset"),
                  )
                }
              }
            }
          }
        }
      }
    }

    // 4. Account & Connected Music Services Shortcut
    item {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
              text = strings.settingsAccountSection,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          val statusParts = buildList {
            if (isSignedIn) add(accountDisplayName ?: "Google/Gmail")
            if (isSpotifySignedIn) add("Spotify")
            if (isYtMusicConnected) add("YT Music")
          }
          Text(
            text = if (statusParts.isNotEmpty()) statusParts.joinToString(" • ") else strings.guestModeLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FilledTonalButton(
            onClick = onOpenAccountMenu,
            modifier = Modifier.fillMaxWidth().testTag("settings_open_account_menu"),
          ) {
            Text(strings.settingsAccountManage)
          }
        }
      }
    }

    // 5. About
    item {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = strings.settingsAboutSection,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = strings.settingsAboutBody,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
