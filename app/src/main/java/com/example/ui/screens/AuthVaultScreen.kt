package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.GoldOrnamentDivider
import com.example.ui.components.GoldenCrownEmblem
import com.example.ui.components.LuxuryGoldButton
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline

@Composable
fun AuthVaultScreen(
  phoneNumberDisplay: String,
  onAuthSuccess: () -> Unit,
  onEditPhone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      scope = scope,
      onAuthSuccess = onAuthSuccess,
      onUnauthenticated = {},
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("auth_vault_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 480.dp).padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      GoldenCrownEmblem(size = 110.dp, showAmbientAura = true)
      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = stringResource(R.string.auth_vault_title),
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            fontWeight = FontWeight.Bold,
          ),
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      GoldOrnamentDivider(lineWidth = 36.dp)
      Spacer(modifier = Modifier.height(16.dp))

      if (phoneNumberDisplay.isNotBlank()) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(50))
              .background(CharcoalSurface)
              .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
              .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
          Text(
            text = phoneNumberDisplay,
            style = MaterialTheme.typography.labelLarge.copy(color = ChampagneGold, letterSpacing = 1.sp),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

      Text(
        text = stringResource(R.string.auth_vault_subtitle),
        style = MaterialTheme.typography.bodyMedium.copy(color = IvoryText.copy(alpha = 0.78f)),
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      Button(
        onClick = {
          errorMessage = null
          isLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
              isLoading = false
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isLoading = false
              errorMessage = msg
            },
            onAuthCancelled = { isLoading = false },
          )
        },
        enabled = !isLoading,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = PureGold,
            contentColor = ObsidianBlack,
            disabledContainerColor = PureGold.copy(alpha = 0.5f),
          ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(56.dp).testTag("google_sign_in_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = ObsidianBlack,
            strokeWidth = 2.dp,
          )
        } else {
          Text(
            text = stringResource(R.string.auth_google_button),
            style =
              MaterialTheme.typography.labelLarge.copy(
                color = ObsidianBlack,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
              ),
          )
        }
      }

      if (errorMessage != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = errorMessage.orEmpty(),
          style = MaterialTheme.typography.bodyMedium.copy(color = ErrorAmber),
          textAlign = TextAlign.Center,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
      TextButton(onClick = onEditPhone, modifier = Modifier.testTag("auth_edit_phone_button")) {
        Text(
          text = stringResource(R.string.auth_edit_phone),
          style = MaterialTheme.typography.labelMedium.copy(color = ChampagneGold),
        )
      }
    }
  }
}

@Composable
fun AppLockOverlayScreen(
  onUnlockClicked: () -> Unit,
  errorText: String?,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("app_lock_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 440.dp).padding(32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = Icons.Rounded.Lock,
        contentDescription = null,
        tint = PureGold,
        modifier = Modifier.size(56.dp),
      )
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = stringResource(R.string.app_lock_title),
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
          ),
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.app_lock_subtitle),
        style = MaterialTheme.typography.bodyMedium.copy(color = IvoryText.copy(alpha = 0.78f)),
        textAlign = TextAlign.Center,
      )
      if (!errorText.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = errorText,
          style = MaterialTheme.typography.bodyMedium.copy(color = ErrorAmber),
          textAlign = TextAlign.Center,
        )
      }
      Spacer(modifier = Modifier.height(28.dp))
      LuxuryGoldButton(
        text = stringResource(R.string.app_lock_unlock_button),
        onClick = onUnlockClicked,
        testTag = "unlock_biometrics_button",
      )
    }
  }
}
