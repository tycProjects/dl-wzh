package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.data.remote.AuthHelper
import com.example.data.remote.GoogleAccountSession
import com.example.ui.theme.LocalAlunStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountMenuSheet(
  isSignedIn: Boolean,
  isCloudBacked: Boolean = isSignedIn,
  displayName: String?,
  email: String?,
  photoUrl: String?,
  cloudTracksCount: Int,
  isSyncing: Boolean,
  isSpotifySignedIn: Boolean,
  spotifyDisplayName: String?,
  isSpotifyConfigured: Boolean,
  isYtMusicConnected: Boolean,
  onAuthSuccess: (GoogleAccountSession, String) -> Unit,
  onYtMusicConnected: (GoogleAccountSession, String) -> Unit,
  onDisconnectYtMusic: () -> Unit,
  onConnectSpotify: (customClientId: String?) -> Unit,
  onDisconnectSpotify: () -> Unit,
  onSyncLibrary: () -> Unit,
  onSwitchToGuest: () -> Unit,
  onOpenWelcomeAuth: () -> Unit,
  onOpenSettings: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }
  val strings = LocalAlunStrings.current

  var isLoadingAuth by remember { mutableStateOf(false) }
  var authError by remember { mutableStateOf<String?>(null) }
  var authInfo by remember { mutableStateOf<String?>(null) }
  var showSpotifyConfigDialog by remember { mutableStateOf(false) }
  var spotifyClientIdInput by remember { mutableStateOf("") }

  // Inline Gmail Login / Register inside AccountMenuSheet when guest
  var gmailTab by rememberSaveable { mutableIntStateOf(0) }
  var nameInput by rememberSaveable { mutableStateOf("") }
  var emailInput by rememberSaveable { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  val triggerGoogleAuth: (forYtMusic: Boolean) -> Unit = { forYtMusic ->
    authError = null
    authInfo = strings.authGoogleStatusOpening
    isLoadingAuth = true
    var capturedSession: GoogleAccountSession? = null
    AuthHelper.onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      scope = scope,
      strings = strings,
      onStatusChanged = { status -> authInfo = status },
      onAccountReceived = { capturedSession = it },
      onAuthSuccess = {
        isLoadingAuth = false
        val session = capturedSession
        if (session != null) {
          val msg = strings.authGoogleSuccess(session.displayName)
          authInfo = msg
          try {
            if (forYtMusic) onYtMusicConnected(session, msg) else onAuthSuccess(session, msg)
            if (!forYtMusic) onDismiss()
          } catch (t: Throwable) {
            authError = t.localizedMessage ?: strings.authGoogleFailedFallback
          }
        } else {
          authInfo = null
          authError = strings.authGoogleFailedFallback
        }
      },
      onAuthError = { msg ->
        isLoadingAuth = false
        authInfo = null
        authError = msg
      },
      onAuthCancelled = {
        isLoadingAuth = false
        authInfo = strings.authGoogleStatusCancelled
      },
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 22.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = strings.accountMenuTitle,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )

      AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (isSignedIn && !photoUrl.isNullOrBlank()) {
            AsyncImage(
              model = photoUrl,
              contentDescription = displayName ?: strings.accountUserFallback,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(52.dp).clip(CircleShape),
            )
          } else {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
              modifier = Modifier.size(52.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector =
                    if (isSignedIn) Icons.Filled.CloudDone else Icons.Outlined.PersonOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text =
                if (isSignedIn) (displayName ?: strings.accountUserFallback)
                else strings.guestModeLabel,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (isSignedIn) {
                  email
                    ?: if (isCloudBacked) strings.accountConnectedViaGoogle
                    else strings.accountConnectedLocal
                } else {
                  strings.accountLocalSqliteDesc
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isSignedIn) {
              Text(
                text =
                  if (isCloudBacked) strings.accountCloudSyncCount(cloudTracksCount)
                  else strings.accountConnectedLocal,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      Text(
        text = strings.accountConnectedServicesTitle,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )

      AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(26.dp),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Spotify",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (isSpotifySignedIn) strings.accountSpotifyConnected(spotifyDisplayName ?: "Spotify")
                else strings.accountSpotifyConnectDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isSpotifySignedIn) {
            OutlinedButton(
              onClick = onDisconnectSpotify,
              modifier = Modifier.testTag("account_disconnect_spotify"),
            ) {
              Text(strings.accountDisconnect)
            }
          } else {
            Button(
              onClick = {
                if (isSpotifyConfigured) onConnectSpotify(null)
                else showSpotifyConfigDialog = true
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954), contentColor = Color.Black),
              modifier = Modifier.testTag("account_connect_spotify"),
            ) {
              Text(strings.accountLogin)
            }
          }
        }
      }

      AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = Color(0xFFFF0033),
            modifier = Modifier.size(26.dp),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "YouTube Music",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (isYtMusicConnected && isCloudBacked) strings.accountYtConnected(email ?: displayName ?: "Google")
                else strings.accountYtConnectDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isYtMusicConnected && isCloudBacked) {
            OutlinedButton(
              onClick = onDisconnectYtMusic,
              modifier = Modifier.testTag("account_disconnect_yt_music"),
            ) {
              Text(strings.accountDisconnect)
            }
          } else {
            Button(
              onClick = {
                if (isCloudBacked) {
                  onYtMusicConnected(
                    GoogleAccountSession(
                      uid = "google_active",
                      displayName = displayName ?: strings.accountUserFallback,
                      email = email,
                      photoUrl = photoUrl,
                      providerId = "google.com",
                      isFirebaseBacked = true,
                    ),
                    strings.authGoogleSuccess(displayName ?: strings.accountUserFallback),
                  )
                } else {
                  triggerGoogleAuth(true)
                }
              },
              enabled = !isLoadingAuth,
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0033), contentColor = Color.White),
              modifier = Modifier.testTag("account_connect_yt_music"),
            ) {
              Text(strings.accountLogin)
            }
          }
        }
      }

      if (isSignedIn) {
        if (isCloudBacked) {
          FilledTonalButton(
            onClick = onSyncLibrary,
            enabled = !isSyncing,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_sync_button"),
          ) {
            if (isSyncing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isSyncing) strings.accountSyncing else strings.accountSyncNow)
          }
        }

        OutlinedButton(
          onClick = {
            AuthHelper.signOut(context, credentialManager, scope) {
              onDisconnectYtMusic()
              onSwitchToGuest()
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_switch_guest_button"),
        ) {
          Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(strings.accountSwitchGuest)
        }

        Button(
          onClick = {
            AuthHelper.signOut(context, credentialManager, scope) {
              onDisconnectYtMusic()
              onSignOut()
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_sign_out_button"),
        ) {
          Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(strings.accountSignOut)
        }
      } else {
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val modeTabs = listOf(strings.authTabLogin, strings.authTabRegister)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              modeTabs.forEachIndexed { idx, label ->
                SegmentedButton(
                  selected = gmailTab == idx,
                  onClick = {
                    gmailTab = idx
                    authError = null
                  },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = modeTabs.size),
                  label = { Text(label, maxLines = 1) },
                )
              }
            }

            if (gmailTab == 1) {
              OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text(strings.authNameLabel) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }

            OutlinedTextField(
              value = emailInput,
              onValueChange = { emailInput = it },
              label = { Text(strings.authEmailLabel) },
              placeholder = { Text(strings.authEmailPlaceholder) },
              leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = passwordInput,
              onValueChange = { passwordInput = it },
              label = { Text(strings.authPasswordLabel) },
              leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
              trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                  Icon(
                    if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = null,
                  )
                }
              },
              visualTransformation =
                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            if (authError != null) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("account_sheet_error_banner"),
              ) {
                Text(
                  text = authError!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }

            if (authInfo != null) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("account_sheet_info_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (isLoadingAuth) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      strokeWidth = 2.dp,
                    )
                  }
                  Text(
                    text = authInfo!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }

            Button(
              onClick = {
                authError = null
                isLoadingAuth = true
                if (gmailTab == 0) {
                  AuthHelper.signInWithEmail(
                    context = context,
                    email = emailInput,
                    password = passwordInput,
                    scope = scope,
                    strings = strings,
                    onSuccess = { session, successMsg ->
                      isLoadingAuth = false
                      onAuthSuccess(session, successMsg)
                      onDismiss()
                    },
                    onError = { msg ->
                      isLoadingAuth = false
                      authError = msg
                    },
                  )
                } else {
                  AuthHelper.registerWithEmail(
                    context = context,
                    displayName = nameInput,
                    email = emailInput,
                    password = passwordInput,
                    scope = scope,
                    strings = strings,
                    onSuccess = { session, successMsg ->
                      isLoadingAuth = false
                      onAuthSuccess(session, successMsg)
                      onDismiss()
                    },
                    onError = { msg ->
                      isLoadingAuth = false
                      authError = msg
                    },
                  )
                }
              },
              enabled = !isLoadingAuth,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_gmail_submit_button"),
            ) {
              if (isLoadingAuth) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  if (gmailTab == 0) Icons.Filled.Login else Icons.Filled.PersonAdd,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(if (gmailTab == 0) strings.authEmailLoginBtn else strings.authEmailRegisterBtn)
            }
          }
        }

        FilledTonalButton(
          onClick = { triggerGoogleAuth(false) },
          enabled = !isLoadingAuth,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_login_google_button"),
        ) {
          if (isLoadingAuth) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isLoadingAuth) strings.authGoogleStatusOpening else strings.authGoogleBtn)
        }

        OutlinedButton(
          onClick = {
            onOpenWelcomeAuth()
            onDismiss()
          },
          enabled = !isLoadingAuth,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_back_to_welcome_button"),
        ) {
          Text(strings.accountBackToWelcome)
        }
      }

      FilledTonalButton(
        onClick = {
          onDismiss()
          onOpenSettings()
        },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_open_settings_button"),
      ) {
        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(strings.accountOpenSettings)
      }

      Spacer(modifier = Modifier.height(6.dp))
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
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val clean = spotifyClientIdInput.trim()
            if (clean.isNotBlank()) {
              showSpotifyConfigDialog = false
              onConnectSpotify(clean)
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
