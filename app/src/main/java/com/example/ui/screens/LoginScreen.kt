package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GoldOrnamentDivider
import com.example.ui.components.GoldenCrownEmblem
import com.example.ui.components.LuxuryGoldButton
import com.example.ui.state.CountryCode
import com.example.ui.state.PrimeFamilyUiState
import com.example.ui.state.defaultCountryCodes
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ElevatedOnyx
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
  uiState: PrimeFamilyUiState,
  onPhoneNumberChanged: (String) -> Unit,
  onClearPhone: () -> Unit,
  onCountrySelected: (CountryCode) -> Unit,
  onNextClicked: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val focusManager = LocalFocusManager.current
  var isPhoneFocused by remember { mutableStateOf(false) }
  var showCountrySheet by remember { mutableStateOf(false) }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
        .testTag("login_screen"),
    contentAlignment = Alignment.TopCenter,
  ) {
    // Subtle top ambient gold glow behind the crown
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                PureGold.copy(alpha = 0.08f),
                AntiqueGold.copy(alpha = 0.025f),
                Color.Transparent,
              ),
            center = Offset(size.width / 2f, size.height * 0.16f),
            radius = size.minDimension * 0.55f,
          )
      )
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 520.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(16.dp))

      // Golden Crown on top
      GoldenCrownEmblem(
        size = 112.dp,
        showAmbientAura = true,
        modifier = Modifier.testTag("login_crown_logo"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      // "Welcome to PRIME FAMILY"
      val welcomeText = buildAnnotatedString {
        withStyle(
          SpanStyle(
            color = IvoryText.copy(alpha = 0.88f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
          )
        ) {
          append(stringResource(R.string.login_welcome_prefix))
          append("\n")
        }
        withStyle(
          SpanStyle(
            color = PureGold,
            fontFamily = CinzelFontFamily,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
          )
        ) {
          append(stringResource(R.string.brand_title))
        }
      }

      Text(
        text = welcomeText,
        textAlign = TextAlign.Center,
        lineHeight = 36.sp,
        modifier = Modifier.testTag("login_welcome_title"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      GoldOrnamentDivider(lineWidth = 36.dp)

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.login_subtitle),
        style =
          MaterialTheme.typography.bodyMedium.copy(
            color = ChampagneGold.copy(alpha = 0.72f),
            lineHeight = 22.sp,
          ),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      Spacer(modifier = Modifier.height(36.dp))

      // Phone Number Input Section
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = stringResource(R.string.login_phone_label).uppercase(),
          style =
            MaterialTheme.typography.labelSmall.copy(
              color = PureGold.copy(alpha = 0.90f),
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 1.8.sp,
            ),
          modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )

        val borderColor =
          when {
            uiState.phoneErrorRes != null -> ErrorAmber
            isPhoneFocused -> PureGold
            else -> SubtleGoldOutline
          }

        val inputShape = RoundedCornerShape(16.dp)

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(60.dp)
              .clip(inputShape)
              .background(CharcoalSurface)
              .border(
                width = if (isPhoneFocused || uiState.phoneErrorRes != null) 1.5.dp else 1.dp,
                color = borderColor,
                shape = inputShape,
              )
              .padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Country dial-code selector
          Row(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = ripple(color = PureGold),
                  role = Role.Button,
                  onClick = { showCountrySheet = true },
                )
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("country_code_selector"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${uiState.selectedCountry.flag}  ${uiState.selectedCountry.dialCode}",
              style =
                MaterialTheme.typography.titleMedium.copy(
                  color = PureGold,
                  fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = stringResource(R.string.cd_select_country_code),
              tint = PureGold,
              modifier = Modifier.size(18.dp),
            )
          }

          Box(
            modifier =
              Modifier.width(1.dp)
                .height(28.dp)
                .background(PureGold.copy(alpha = 0.25f))
          )

          Spacer(modifier = Modifier.width(12.dp))

          Icon(
            imageVector = Icons.Rounded.Phone,
            contentDescription = null,
            tint = if (isPhoneFocused) PureGold else MutedGold.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
          )

          Spacer(modifier = Modifier.width(10.dp))

          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (uiState.phoneNumber.isEmpty()) {
              Text(
                text = stringResource(R.string.login_phone_placeholder),
                style =
                  MaterialTheme.typography.bodyLarge.copy(
                    color = IvoryText.copy(alpha = 0.30f),
                    letterSpacing = 1.sp,
                  ),
              )
            }
            BasicTextField(
              value = uiState.phoneNumber,
              onValueChange = onPhoneNumberChanged,
              singleLine = true,
              textStyle =
                MaterialTheme.typography.bodyLarge.copy(
                  color = IvoryText,
                  fontWeight = FontWeight.Medium,
                  fontSize = 17.sp,
                  letterSpacing = 1.2.sp,
                ),
              cursorBrush = SolidColor(PureGold),
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Phone,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions =
                KeyboardActions(
                  onDone = {
                    focusManager.clearFocus()
                    onNextClicked()
                  }
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .onFocusChanged { isPhoneFocused = it.isFocused }
                  .testTag("phone_number_input"),
            )
          }

          AnimatedVisibility(
            visible = uiState.phoneNumber.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            IconButton(
              onClick = onClearPhone,
              modifier = Modifier.testTag("clear_phone_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_clear_phone),
                tint = MutedGold,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        if (uiState.phoneErrorRes != null) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(uiState.phoneErrorRes),
            style = MaterialTheme.typography.bodyMedium.copy(color = ErrorAmber),
            modifier = Modifier.padding(start = 4.dp).testTag("phone_error_text"),
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      // Golden NEXT button
      LuxuryGoldButton(
        text = stringResource(R.string.login_button_next),
        onClick = {
          focusManager.clearFocus()
          onNextClicked()
        },
        testTag = "next_button",
      )

      Spacer(modifier = Modifier.weight(1f, fill = true))
      Spacer(modifier = Modifier.height(28.dp))

      // Subtle luxury privacy footer
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(bottom = 12.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = null,
          tint = MutedGold.copy(alpha = 0.65f),
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.login_footer_privacy),
          style =
            MaterialTheme.typography.labelSmall.copy(
              color = MutedGold.copy(alpha = 0.65f),
              letterSpacing = 0.8.sp,
            ),
        )
      }
    }
  }

  if (showCountrySheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showCountrySheet = false },
      sheetState = sheetState,
      containerColor = DeepOnyx,
      contentColor = IvoryText,
      dragHandle = {
        Box(
          modifier =
            Modifier.padding(vertical = 12.dp)
              .width(40.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(PureGold.copy(alpha = 0.55f))
        )
      },
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
      ) {
        Text(
          text = stringResource(R.string.country_picker_title),
          style = MaterialTheme.typography.headlineMedium.copy(color = PureGold),
          modifier = Modifier.padding(bottom = 12.dp),
        )
        HorizontalDivider(color = SubtleGoldOutline)
        LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
          items(defaultCountryCodes) { country ->
            val isSelected = country == uiState.selectedCountry
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (isSelected) ElevatedOnyx else Color.Transparent)
                  .clickable {
                    onCountrySelected(country)
                    showCountrySheet = false
                  }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = country.flag,
                style = MaterialTheme.typography.titleMedium.copy(color = PureGold),
                modifier = Modifier.width(36.dp),
              )
              Text(
                text = country.name,
                style = MaterialTheme.typography.bodyLarge.copy(color = IvoryText),
                modifier = Modifier.weight(1f),
              )
              Text(
                text = country.dialCode,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    color = ChampagneGold,
                    fontWeight = FontWeight.SemiBold,
                  ),
              )
              if (isSelected) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = PureGold,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
