package com.kiwii.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kiwii.browser.browser.TabState
import com.kiwii.browser.data.Account

/** Round avatar: Google photo if we have one, otherwise a coloured initial. */
@Composable
fun Avatar(account: Account, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val bg = account.color.toColor()
    if (!account.photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = account.photoUrl,
            contentDescription = account.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape).background(bg),
        )
    } else {
        Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Text(
                account.name.firstOrNull()?.uppercase() ?: "?",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.45f).sp,
            )
        }
    }
}

/** Favicon if the page gave us one, otherwise the first letter of its host. */
@Composable
fun SiteBadge(tab: TabState?, url: String, title: String, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    val icon = tab?.favicon
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = modifier.size(size).clip(CircleShape))
    } else {
        val letter = (com.kiwii.browser.browser.UrlUtils.host(url).ifBlank { title }).firstOrNull()?.uppercase() ?: "K"
        Box(
            modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(letter, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Full-screen page with a back arrow. Used by every overlay screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KScreen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = floatingActionButton,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { KIcon("back", description = "Back") } },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        content = content,
    )
}
