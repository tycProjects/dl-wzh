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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Source
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.GitHubRepository
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.FileBlue
import com.example.ui.theme.FolderYellow
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ProjectsViewModel
import com.example.ui.viewmodel.RepoVisibilityFilter

@Composable
fun ProjectsScreen(
  onOpenProject: (GitHubRepository) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: ProjectsViewModel = hiltViewModel(),
) {
  val projects by viewModel.filteredProjects.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val filter by viewModel.visibilityFilter.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
  val pendingByRepo by viewModel.pendingCountByRepo.collectAsStateWithLifecycle()
  val uriHandler = LocalUriHandler.current

  Box(
    modifier = modifier.fillMaxSize().background(CharcoalBg),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "GitHub Projects",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
          )
          IconButton(
            onClick = viewModel::refresh,
            enabled = !isLoading,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("projects_refresh_button"),
          ) {
            if (isLoading) {
              CircularProgressIndicator(
                color = GitHubGreenBright,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Refresh repositories",
                tint = TextPrimary,
              )
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = viewModel::updateSearchQuery,
          placeholder = { Text("Search repositories...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
          singleLine = true,
          colors = darkInputColors(),
          modifier = Modifier.fillMaxWidth().testTag("projects_search_input"),
        )
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          RepoVisibilityFilter.entries.forEach { option ->
            val selected = filter == option
            FilterChip(
              selected = selected,
              onClick = { viewModel.updateVisibilityFilter(option) },
              label = {
                Text(
                  when (option) {
                    RepoVisibilityFilter.ALL -> "All"
                    RepoVisibilityFilter.PUBLIC -> "Public"
                    RepoVisibilityFilter.PRIVATE -> "Private"
                  }
                )
              },
              colors =
                FilterChipDefaults.filterChipColors(
                  containerColor = DarkGrayCard,
                  labelColor = TextSecondary,
                  selectedContainerColor = ElevatedCard,
                  selectedLabelColor = TextPrimary,
                ),
            )
          }
        }
      }

      if (errorMessage != null) {
        item {
          StatusBannerCard(
            message = errorMessage!!,
            accentColor = DeleteRed,
            actionLabel = "Retry",
            onAction = viewModel::refresh,
          )
        }
      }

      if (projects.isEmpty() && !isLoading) {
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
                imageVector = Icons.Default.Source,
                contentDescription = null,
                tint = FileBlue,
                modifier = Modifier.size(36.dp),
              )
              Spacer(Modifier.height(10.dp))
              Text(
                text = "No matching repositories",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Create a new repository from Home or adjust your search filter.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        items(projects, key = { it.fullName }) { repo ->
          val pendingCount = pendingByRepo[repo.fullName] ?: 0
          ProjectCard(
            repo = repo,
            pendingCount = pendingCount,
            onOpen = { onOpenProject(repo) },
            onOpenBrowser = { uriHandler.openUri(repo.htmlUrl) },
          )
        }
      }
    }
  }
}

@Composable
private fun ProjectCard(
  repo: GitHubRepository,
  pendingCount: Int,
  onOpen: () -> Unit,
  onOpenBrowser: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("project_card_${repo.name}"),
    colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
    border = BorderStroke(1.dp, SubtleBorder),
    shape = RoundedCornerShape(14.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = if (repo.isPrivate) Icons.Default.Lock else Icons.Default.Public,
          contentDescription = if (repo.isPrivate) "Private" else "Public",
          tint = if (repo.isPrivate) FolderYellow else GitHubGreenBright,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
          text = repo.fullName,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onOpenBrowser,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Default.OpenInBrowser,
            contentDescription = "Open ${repo.name} on GitHub",
            tint = FileBlue,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      if (!repo.description.isNullOrBlank()) {
        Spacer(Modifier.height(4.dp))
        Text(
          text = repo.description,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.height(10.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = ElevatedCard,
          border = BorderStroke(1.dp, SubtleBorder),
        ) {
          Text(
            text = if (repo.isPrivate) "Private" else "Public",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = ElevatedCard,
          border = BorderStroke(1.dp, SubtleBorder),
        ) {
          Text(
            text = repo.defaultBranch,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMono,
            color = FileBlue,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        if (pendingCount > 0) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = ModifiedAmber.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, ModifiedAmber.copy(alpha = 0.5f)),
          ) {
            Text(
              text = "$pendingCount pending",
              style = MaterialTheme.typography.labelSmall,
              color = ModifiedAmber,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Spacer(Modifier.weight(1f))
        if (repo.updatedAt.isNotBlank()) {
          Text(
            text = "Updated ${repo.updatedAt.take(10)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }
      }
    }
  }
}
