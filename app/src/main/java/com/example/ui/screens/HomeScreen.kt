package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Source
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.GitHubRepository
import com.example.domain.model.GitHubUser
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.ElevatedCard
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
fun HomeScreen(
  user: GitHubUser,
  recentProjects: List<GitHubRepository>,
  totalProjectCount: Int,
  pendingChangesCount: Int,
  isRefreshing: Boolean,
  errorMessage: String?,
  onRefresh: () -> Unit,
  onCreateNewRepository: () -> Unit,
  onOpenProject: (GitHubRepository) -> Unit,
  onViewAllProjects: () -> Unit,
  modifier: Modifier = Modifier,
) {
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
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
          border = BorderStroke(1.dp, SubtleBorder),
          shape = RoundedCornerShape(16.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AsyncImage(
              model = user.avatarUrl,
              contentDescription = "GitHub profile avatar for ${user.login}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(54.dp).clip(CircleShape).background(ElevatedCard),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Welcome back",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
              Text(
                text = user.name?.takeIf { it.isNotBlank() } ?: user.login,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "@${user.login}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                color = FileBlue,
              )
            }
            IconButton(
              onClick = onRefresh,
              enabled = !isRefreshing,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("home_refresh_button"),
            ) {
              if (isRefreshing) {
                CircularProgressIndicator(
                  color = GitHubGreenBright,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(20.dp),
                )
              } else {
                Icon(
                  imageVector = Icons.Default.Refresh,
                  contentDescription = "Refresh repositories",
                  tint = TextSecondary,
                )
              }
            }
          }
        }
      }

      if (errorMessage != null) {
        item {
          StatusBannerCard(
            message = errorMessage,
            accentColor = DeleteRed,
            actionLabel = "Retry",
            onAction = onRefresh,
          )
        }
      }

      item {
        Button(
          onClick = onCreateNewRepository,
          modifier =
            Modifier.fillMaxWidth()
              .height(54.dp)
              .testTag("home_create_repository_button"),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = GitHubGreen,
              contentColor = TextPrimary,
            ),
        ) {
          Icon(imageVector = Icons.Default.Add, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.create_new_repository),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          MetricTile(
            title = "Repositories",
            value = totalProjectCount.toString(),
            icon = Icons.Default.Source,
            accent = FileBlue,
            modifier = Modifier.weight(1f).clickable { onViewAllProjects() },
          )
          MetricTile(
            title = "Pending Changes",
            value = pendingChangesCount.toString(),
            icon = Icons.Default.PendingActions,
            accent = if (pendingChangesCount > 0) ModifiedAmber else GitHubGreenBright,
            modifier = Modifier.weight(1f),
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent Projects",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          if (totalProjectCount > 0) {
            Text(
              text = "View All",
              style = MaterialTheme.typography.labelMedium,
              color = FileBlue,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clickable { onViewAllProjects() }
                  .padding(horizontal = 8.dp, vertical = 12.dp)
                  .testTag("view_all_projects_link"),
            )
          }
        }
      }

      if (recentProjects.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(14.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Default.FolderZip,
                contentDescription = null,
                tint = FolderYellow,
                modifier = Modifier.size(38.dp),
              )
              Spacer(Modifier.height(12.dp))
              Text(
                text = "No repositories synced yet",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text =
                  "Create a new repository from a ZIP archive or refresh to load your existing GitHub projects.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        items(recentProjects, key = { it.fullName }) { repo ->
          RecentProjectRow(repo = repo, onClick = { onOpenProject(repo) })
        }
      }
    }
  }
}

@Composable
private fun MetricTile(
  title: String,
  value: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
    border = BorderStroke(1.dp, SubtleBorder),
    shape = RoundedCornerShape(14.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = accent,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        color = TextPrimary,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
    }
  }
}

@Composable
private fun RecentProjectRow(
  repo: GitHubRepository,
  onClick: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag("recent_repo_${repo.name}"),
    colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
    border = BorderStroke(1.dp, SubtleBorder),
    shape = RoundedCornerShape(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (repo.isPrivate) Icons.Default.Lock else Icons.Default.Public,
        contentDescription = if (repo.isPrivate) "Private repository" else "Public repository",
        tint = if (repo.isPrivate) FolderYellow else GitHubGreenBright,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = repo.name,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!repo.description.isNullOrBlank()) {
          Text(
            text = repo.description,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = ElevatedCard,
        border = BorderStroke(1.dp, SubtleBorder),
      ) {
        Text(
          text = repo.defaultBranch,
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
      Spacer(Modifier.width(6.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "Open repository",
        tint = TextSecondary,
      )
    }
  }
}
