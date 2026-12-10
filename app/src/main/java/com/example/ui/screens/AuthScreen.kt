package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.remote.AuthHelper
import com.example.data.remote.GoogleAccountSession
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.AmbientMeshBackground
import com.example.ui.theme.AlunCrimson
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun AuthScreen(
  isSpotifyConfigured: Boolean,
  currentLanguage: AppLanguage,
  onSelectLanguage: (AppLanguage) -> Unit,
  onAuthSuccess: (GoogleAccountSession, String) -> Unit,
  onYtMusicAuthSuccess: (GoogleAccountSession, String) -> Unit,
  onSpotifySignIn: (customClientId: String?) -> Unit,
  onContinueAsGuest: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val keyboard = LocalSoftwareKeyboardController.current
  val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current

  var authTabIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Sign In, 1 = Register Gmail
  var fullName by rememberSaveable { mutableStateOf("") }
  var email by rememberSaveable { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var infoMessage by remember { mutableStateOf<String?>(null) }
  var showSpotifyConfigDialog by remember { mutableStateOf(false) }
  var spotifyClientIdInput by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    val cm = credentialManager ?: return@LaunchedEffect
    var pendingSession: GoogleAccountSession? = null
    AuthHelper.attemptAutoSignIn(
      context = context,
      credentialManager = cm,
      scope = scope,
      onAccountReceived = { pendingSession = it },
      onAuthSuccess = {
        pendingSession?.let { session ->
          runCatching { onAuthSuccess(session, strings.authGoogleSuccess(session.displayName)) }
        }
      },
      onUnauthenticated = {},
    )
  }

  val submitEmailAuth: () -> Unit = {
    keyboard?.hide()
    errorMessage = null
    infoMessage = null
    isLoading = true
    if (authTabIndex == 0) {
      AuthHelper.signInWithEmail(
        context = context,
        email = email,
        password = password,
        scope = scope,
        strings = strings,
        onSuccess = { session, successMsg ->
          isLoading = false
          infoMessage = successMsg
          onAuthSuccess(session, successMsg)
        },
        onError = { msg ->
          isLoading = false
          errorMessage = msg
        },
      )
    } else {
      AuthHelper.registerWithEmail(
        context = context,
        displayName = fullName,
        email = email,
        password = password,
        scope = scope,
        strings = strings,
        onSuccess = { session, successMsg ->
          isLoading = false
          infoMessage = successMsg
          onAuthSuccess(session, successMsg)
        },
        onError = { msg ->
          isLoading = false
          errorMessage = msg
        },
      )
    }
  }

  val startGoogleSignIn: (forYtMusic: Boolean) -> Unit = { forYtMusic ->
    keyboard?.hide()
    errorMessage = null
    infoMessage = strings.authGoogleStatusOpening
    isLoading = true
    var capturedSession: GoogleAccountSession? = null
    AuthHelper.onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      scope = scope,
      strings = strings,
      onStatusChanged = { status -> infoMessage = status },
      onAccountReceived = { capturedSession = it },
      onAuthSuccess = {
        isLoading = false
        val session = capturedSession
        if (session != null) {
          val msg = strings.authGoogleSuccess(session.displayName)
          infoMessage = msg
          try {
            if (forYtMusic) onYtMusicAuthSuccess(session, msg) else onAuthSuccess(session, msg)
          } catch (t: Throwable) {
            errorMessage = t.localizedMessage ?: strings.authGoogleFailedFallback
          }
        } else {
          infoMessage = null
          errorMessage = strings.authGoogleFailedFallback
        }
      },
      onAuthError = { msg ->
        isLoading = false
        infoMessage = null
        errorMessage = msg
      },
      onAuthCancelled = {
        isLoading = false
        infoMessage = strings.authGoogleStatusCancelled
      },
    )
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AmbientMeshBackground(accentColor = AlunCrimson, intense = true, modifier = Modifier.fillMaxSize())

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Quick Language Switcher on Auth Screen
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppLanguage.entries.forEach { lang ->
              FilterChip(
                selected = currentLanguage == lang,
                onClick = { onSelectLanguage(lang) },
                label = { Text(lang.shortLabel, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("auth_lang_${lang.name.lowercase()}"),
              )
            }
          }
        }

        // Custom Alun Launcher Logo
        Image(
          painter = painterResource(id = R.drawable.img_alun_launcher_fg),
          contentDescription = "Logo Wavely",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(84.dp)
              .clip(RoundedCornerShape(24.dp))
              .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Wavely",
              style = MaterialTheme.typography.displayMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
              Text(
                text = "BETA",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          Text(
            text = strings.authHeroTagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            val authTabs =
              listOf(
                strings.authTabLogin to Icons.Filled.Login,
                strings.authTabRegister to Icons.Filled.PersonAdd,
              )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              authTabs.forEachIndexed { index, (label, icon) ->
                SegmentedButton(
                  selected = authTabIndex == index,
                  onClick = {
                    authTabIndex = index
                    errorMessage = null
                    infoMessage = null
                  },
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = authTabs.size),
                  icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  label = { Text(label, maxLines = 1) },
                  modifier = Modifier.testTag("auth_mode_tab_$index"),
                )
              }
            }

            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = if (authTabIndex == 0) strings.authLoginTitle else strings.authRegisterTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Text(
                text = if (authTabIndex == 0) strings.authLoginSubtitle else strings.authRegisterSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }



            if (authTabIndex == 1) {
              OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(strings.authNameLabel) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("auth_name_input"),
              )
            }

            OutlinedTextField(
              value = email,
              onValueChange = { email = it },
              label = { Text(strings.authEmailLabel) },
              placeholder = { Text(strings.authEmailPlaceholder) },
              leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
            )

            OutlinedTextField(
              value = password,
              onValueChange = { password = it },
              label = { Text(strings.authPasswordLabel) },
              supportingText = if (authTabIndex == 1) { { Text(strings.authPasswordHint) } } else null,
              leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
              trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                  Icon(
                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = null,
                  )
                }
              },
              visualTransformation =
                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { submitEmailAuth() }),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
            )

            if (authTabIndex == 0) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                  onClick = {
                    errorMessage = null
                    infoMessage = null
                    isLoading = true
                    AuthHelper.sendPasswordReset(
                      context = context,
                      email = email,
                      scope = scope,
                      strings = strings,
                      onSent = { msg ->
                        isLoading = false
                        infoMessage = msg
                      },
                      onError = { msg ->
                        isLoading = false
                        errorMessage = msg
                      },
                    )
                  },
                  enabled = !isLoading,
                ) {
                  Text(strings.authForgotPassword, style = MaterialTheme.typography.labelMedium)
                }
              }
            }

            if (errorMessage != null) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  TextButton(
                    onClick = { errorMessage = null },
                    modifier = Modifier.align(Alignment.End),
                  ) {
                    Text(strings.closeLabel)
                  }
                }
              }
            }

            if (infoMessage != null) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("auth_info_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (isLoading) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      strokeWidth = 2.dp,
                    )
                  }
                  Text(
                    text = infoMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }

            Button(
              onClick = submitEmailAuth,
              enabled = !isLoading,
              shape = RoundedCornerShape(if (tokens.isClassic) 12.dp else 18.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_email_submit_button"),
            ) {
              if (isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  imageVector = if (authTabIndex == 0) Icons.Filled.Login else Icons.Filled.PersonAdd,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = if (authTabIndex == 0) strings.authEmailLoginBtn else strings.authEmailRegisterBtn,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              HorizontalDivider(modifier = Modifier.weight(1f))
              Text(
                text = strings.authOrDivider,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              HorizontalDivider(modifier = Modifier.weight(1f))
            }

            OutlinedButton(
              onClick = { startGoogleSignIn(false) },
              enabled = !isLoading,
              shape = RoundedCornerShape(if (tokens.isClassic) 12.dp else 18.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_google_button"),
            ) {
              Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.authGoogleBtn,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  if (isSpotifyConfigured) {
                    onSpotifySignIn(null)
                  } else {
                    showSpotifyConfigDialog = true
                  }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(if (tokens.isClassic) 12.dp else 16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1DB954),
                    contentColor = Color.Black,
                  ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("auth_spotify_button"),
              ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = strings.authSpotifyBtn,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                )
              }

              Button(
                onClick = { startGoogleSignIn(true) },
                enabled = !isLoading,
                shape = RoundedCornerShape(if (tokens.isClassic) 12.dp else 16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF0033),
                    contentColor = Color.White,
                  ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("auth_yt_music_button"),
              ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = strings.authYtMusicBtn,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                )
              }
            }

            OutlinedButton(
              onClick = onContinueAsGuest,
              enabled = !isLoading,
              shape = RoundedCornerShape(if (tokens.isClassic) 12.dp else 18.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_guest_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.PersonOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.authGuestBtn,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
              )
            }

            Text(
              text = strings.authGuestNote,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }

  if (showSpotifyConfigDialog) {
    AlertDialog(
      onDismissRequest = { showSpotifyConfigDialog = false },
      title = { Text(strings.spotifyConfigTitle) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = strings.spotifyConfigDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = spotifyClientIdInput,
            onValueChange = { spotifyClientIdInput = it },
            label = { Text(strings.spotifyClientIdLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_spotify_client_id_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val clean = spotifyClientIdInput.trim()
            if (clean.isNotBlank()) {
              showSpotifyConfigDialog = false
              onSpotifySignIn(clean)
            }
          },
          enabled = spotifyClientIdInput.isNotBlank(),
        ) {
          Text(strings.spotifyContinueLogin)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSpotifyConfigDialog = false }) { Text(strings.closeLabel) }
      },
    )
  }
}
