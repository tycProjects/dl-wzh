package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AuthSession
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.FileBlue
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
  session: AuthSession,
  pendingChangesCount: Int,
  onChangeGitHubAccount: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSignOutConfirm by remember { mutableStateOf(false) }
  var showSwitchAccountConfirm by remember { mutableStateOf(false) }

  if (showSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showSignOutConfirm = false },
      containerColor = DarkGrayCard,
      title = { Text("Sign out of GitHub?", color = TextPrimary) },
      text = {
        val warning =
          if (pendingChangesCount > 0) {
            "You currently have $pendingChangesCount unsynchronized local pending change(s). They will remain safely stored under @${session.user.login} until you sign back in."
          } else {
            "This will clear your local GitHub session from this device."
          }
        Text(warning, color = TextSecondary)
      },
      confirmButton = {
        Button(
          onClick = {
            showSignOutConfirm = false
            onSignOut()
          },
          colors = ButtonDefaults.buttonColors(containerColor = DeleteRed, contentColor = TextPrimary),
          modifier = Modifier.testTag("confirm_sign_out_button"),
        ) {
          Text(stringResource(R.string.sign_out))
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { showSignOutConfirm = false }) {
          Text("Back", color = TextPrimary)
        }
      },
    )
  }

  if (showSwitchAccountConfirm) {
    AlertDialog(
      onDismissRequest = { showSwitchAccountConfirm = false },
      containerColor = DarkGrayCard,
      title = { Text("Change GitHub Account?", color = TextPrimary) },
      text = {
        val extra =
          if (pendingChangesCount > 0) {
            "Your $pendingChangesCount pending change(s) for @${session.user.login} are isolated per account and will not be pushed to the new account."
          } else {
            "You will sign out of @${session.user.login} and authorize a new GitHub account via browser OAuth."
          }
        Text(extra, color = TextSecondary)
      },
      confirmButton = {
        Button(
          onClick = {
            showSwitchAccountConfirm = false
            onChangeGitHubAccount()
          },
          colors = ButtonDefaults.buttonColors(containerColor = FileBlue, contentColor = CharcoalBg),
          modifier = Modifier.testTag("confirm_switch_account_button"),
        ) {
          Text("Continue")
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { showSwitchAccountConfirm = false }) {
          Text("Back", color = TextPrimary)
        }
      },
    )
  }

  Box(
    modifier = modifier.fillMaxSize().background(CharcoalBg),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
          border = BorderStroke(1.dp, SubtleBorder),
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              AsyncImage(
                model = session.user.avatarUrl,
                contentDescription = "Avatar for ${session.user.login}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(62.dp).clip(CircleShape).background(ElevatedCard),
              )
              Spacer(Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = session.user.name?.takeIf { it.isNotBlank() } ?: session.user.login,
                  style = MaterialTheme.typography.titleLarge,
                  color = TextPrimary,
                )
                Text(
                  text = "@${session.user.login}",
                  style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                  color = FileBlue,
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                  color = GitHubGreenBright.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(6.dp),
                  border = BorderStroke(1.dp, GitHubGreenBright.copy(alpha = 0.5f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Default.VerifiedUser,
                      contentDescription = null,
                      tint = GitHubGreenBright,
                      modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "Authenticated via GitHub OAuth",
                      style = MaterialTheme.typography.labelSmall,
                      color = GitHubGreenBright,
                    )
                  }
                }
              }
            }

            if (session.scope.isNotBlank()) {
              Spacer(Modifier.height(12.dp))
              Text(
                text = "Granted scopes: ${session.scope}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = TextSecondary,
              )
            }
          }
        }
      }

      if (pendingChangesCount > 0) {
        item {
          StatusBannerCard(
            message =
              "$pendingChangesCount unsynchronized local change(s) stored safely for @${session.user.login}.",
            accentColor = ModifiedAmber,
          )
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
          border = BorderStroke(1.dp, SubtleBorder),
          shape = RoundedCornerShape(14.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Account Actions",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            OutlinedButton(
              onClick = { showSwitchAccountConfirm = true },
              border = BorderStroke(1.dp, FileBlue),
              shape = RoundedCornerShape(10.dp),
              modifier =
                Modifier.fillMaxWidth().height(50.dp).testTag("change_github_account_button"),
            ) {
              Icon(
                imageVector = Icons.Default.SwitchAccount,
                contentDescription = null,
                tint = FileBlue,
              )
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.change_github_account), color = FileBlue)
            }

            Button(
              onClick = { showSignOutConfirm = true },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = DeleteRed.copy(alpha = 0.16f),
                  contentColor = DeleteRed,
                ),
              border = BorderStroke(1.dp, DeleteRed.copy(alpha = 0.6f)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            ) {
              Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.sign_out))
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
          border = BorderStroke(1.dp, SubtleBorder),
          shape = RoundedCornerShape(14.dp),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Default.Security,
              contentDescription = null,
              tint = GitHubGreenBright,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
              Text(
                text = "Security Architecture",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text =
                  "OAuth tokens are encrypted with Android Keystore AES-GCM keys, authorization uses PKCE + CSRF state validation, and client secrets remain strictly on the OAuth backend.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      }
    }
  }
}
