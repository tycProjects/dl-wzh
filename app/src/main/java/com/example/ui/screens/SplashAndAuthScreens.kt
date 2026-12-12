package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.FileBlue
import com.example.ui.theme.FolderYellow
import com.example.ui.theme.GitHubGreen
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SplashScreen() {
  Box(
    modifier = Modifier.fillMaxSize().background(CharcoalBg).safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Surface(
        modifier = Modifier.size(76.dp),
        shape = RoundedCornerShape(20.dp),
        color = DarkGrayCard,
        border = BorderStroke(1.dp, SubtleBorder),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.FolderZip,
            contentDescription = "ZipExplorer logo",
            tint = GitHubGreenBright,
            modifier = Modifier.size(40.dp),
          )
        }
      }
      Spacer(Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineLarge,
        color = TextPrimary,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Verifying GitHub session...",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Spacer(Modifier.height(24.dp))
      CircularProgressIndicator(
        color = GitHubGreenBright,
        strokeWidth = 3.dp,
        modifier = Modifier.size(28.dp),
      )
    }
  }
}

@Composable
fun GitHubLoginScreen(
  isOAuthConfigured: Boolean,
  isBusy: Boolean,
  errorMessage: String?,
  onContinueWithGitHub: () -> Unit,
  onDismissError: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xFF0A0E14), CharcoalBg, Color(0xFF090D12))
          )
        )
        .safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 520.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Card(
        modifier = Modifier.fillMaxWidth().height(180.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleBorder),
        colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          Image(
            painter = painterResource(id = R.drawable.img_auth_hero_1797055096892),
            contentDescription = "ZipExplorer architecture preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, CharcoalBg.copy(alpha = 0.85f))
                  )
                )
          )
          Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
            shape = CircleShape,
            color = DarkGrayCard.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, SubtleBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.Terminal,
                contentDescription = null,
                tint = GitHubGreenBright,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Git Data API + Safe ZIP Engine",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(28.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          modifier = Modifier.size(44.dp),
          shape = RoundedCornerShape(12.dp),
          color = DarkGrayCard,
          border = BorderStroke(1.dp, SubtleBorder),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.FolderZip,
              contentDescription = "ZipExplorer icon",
              tint = FolderYellow,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        Spacer(Modifier.width(12.dp))
        Text(
          text = stringResource(R.string.auth_welcome_title),
          style = MaterialTheme.typography.headlineLarge,
          color = TextPrimary,
        )
      }

      Spacer(Modifier.height(12.dp))
      Text(
        text = stringResource(R.string.auth_welcome_subtitle),
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(24.dp))

      if (errorMessage != null) {
        StatusBannerCard(
          message = errorMessage,
          accentColor = DeleteRed,
          actionLabel = "Dismiss",
          onAction = onDismissError,
        )
        Spacer(Modifier.height(16.dp))
      }

      if (!isOAuthConfigured) {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = ModifiedAmber.copy(alpha = 0.1f)),
          border = BorderStroke(1.dp, ModifiedAmber.copy(alpha = 0.5f)),
          shape = RoundedCornerShape(12.dp),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = "Configuration warning",
              tint = ModifiedAmber,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = "OAuth Setup Required",
                style = MaterialTheme.typography.titleMedium,
                color = ModifiedAmber,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.auth_config_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = "Callback URI: zipexplorer://oauth/callback",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = FileBlue,
              )
            }
          }
        }
        Spacer(Modifier.height(16.dp))
      }

      Button(
        onClick = onContinueWithGitHub,
        enabled = !isBusy,
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .testTag("continue_with_github_button"),
        shape = RoundedCornerShape(12.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = GitHubGreen,
            contentColor = TextPrimary,
            disabledContainerColor = GitHubGreen.copy(alpha = 0.4f),
          ),
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            color = TextPrimary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(10.dp))
          Text("Connecting to GitHub...", fontWeight = FontWeight.SemiBold)
        } else {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Login,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.auth_continue_github),
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }

      Spacer(Modifier.height(18.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Default.Lock,
          contentDescription = null,
          tint = TextSecondary,
          modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = "PKCE OAuth 2.0 via system browser. Passwords are never requested.",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
