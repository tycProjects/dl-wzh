package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AspectRatioPreset
import com.example.model.BuiltInTemplates
import com.example.model.VideoProject
import com.example.model.VideoTemplatePreset
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonEmeraldBright
import com.example.ui.theme.TileBlue
import com.example.ui.theme.TileMagenta
import com.example.ui.theme.TileOrange
import com.example.ui.theme.TilePurple
import com.example.ui.theme.TileSky
import com.example.ui.theme.TileTeal
import com.example.viewmodel.AppSettingsState
import com.example.viewmodel.EditorToolTab
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeProjectsScreen(
    projects: List<VideoProject>,
    settings: AppSettingsState,
    onCreateProject: (title: String, aspectRatio: AspectRatioPreset, initialTab: EditorToolTab) -> Unit,
    onCreateFromTemplate: (VideoTemplatePreset) -> Unit,
    onOpenProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onClearCache: () -> Unit
) {
    var currentTab by remember { mutableIntStateOf(0) } // 0=Home, 1=Projects, 2=Settings
    var showCreateDialog by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val bg = MaterialTheme.colorScheme.background
    val surface = MaterialTheme.colorScheme.surface
    val border = MaterialTheme.colorScheme.outline

    Scaffold(
        containerColor = bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = surface,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "হোম") },
                    label = { Text(if (settings.isBanglaLanguage) "হোম" else "Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonEmerald,
                        selectedTextColor = NeonEmerald,
                        indicatorColor = NeonEmerald.copy(alpha = 0.16f)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.FolderOpen, contentDescription = "প্রজেক্ট") },
                    label = { Text(if (settings.isBanglaLanguage) "প্রজেক্ট" else "Projects") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonEmerald,
                        selectedTextColor = NeonEmerald,
                        indicatorColor = NeonEmerald.copy(alpha = 0.16f)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "সেটিংস") },
                    label = { Text(if (settings.isBanglaLanguage) "সেটিংস" else "Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = NeonEmerald,
                        selectedTextColor = NeonEmerald,
                        indicatorColor = NeonEmerald.copy(alpha = 0.16f)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            when (currentTab) {
                0 -> HomeDashboardTab(
                    projects = projects,
                    isBangla = settings.isBanglaLanguage,
                    onNewProjectClick = { showCreateDialog = true },
                    onOpenProjectsTab = { currentTab = 1 },
                    onOpenTemplates = { showTemplatesSheet = true },
                    onQuickToolCreate = { tab ->
                        onCreateProject("নতুন প্রজেক্ট", AspectRatioPreset.RATIO_9_16, tab)
                    },
                    onSelectTemplate = onCreateFromTemplate,
                    onOpenSettings = { currentTab = 2 },
                    onOpenProject = onOpenProject,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                )

                1 -> ProjectsArchiveTab(
                    projects = projects,
                    onCreateNew = { showCreateDialog = true },
                    onOpenProject = onOpenProject,
                    onDeleteProject = onDeleteProject,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                )

                2 -> SettingsScreenTab(
                    settings = settings,
                    onToggleTheme = onToggleTheme,
                    onToggleLanguage = onToggleLanguage,
                    onClearCache = onClearCache,
                    onShowAbout = { showAboutDialog = true },
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, ratio ->
                showCreateDialog = false
                onCreateProject(title, ratio, EditorToolTab.MEDIA)
            }
        )
    }

    if (showTemplatesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTemplatesSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "সব ভিডিও টেমপ্লেট",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                BuiltInTemplates.all.forEach { tpl ->
                    TemplateRowCard(
                        template = tpl,
                        onClick = {
                            showTemplatesSheet = false
                            onCreateFromTemplate(tpl)
                        }
                    )
                }
            }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = surface,
            title = { Text("Deshi Edit v1.0.0") },
            text = {
                Text(
                    "Deshi Edit একটি সম্পূর্ণ অফলাইন-রেডি মোবাইল ভিডিও এডিটিং অ্যাপ। এতে ভিডিও ট্রিম, স্প্লিট, কাটআউট ও ক্রোমাকি, অপাসিটি কন্ট্রোল, অডিও মিক্স, ভয়েস ওভার, গ্লো ও কাস্টম কালার টেক্সট, স্টিকার ওভারলে, ইফেক্ট, অ্যানিমেশন এবং সরাসরি HD থেকে 4K (60 FPS) MP4 এক্সপোর্ট সুবিধা রয়েছে।",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { showAboutDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
                ) {
                    Text("ঠিক আছে")
                }
            }
        )
    }
}

@Composable
private fun HomeDashboardTab(
    projects: List<VideoProject>,
    isBangla: Boolean,
    onNewProjectClick: () -> Unit,
    onOpenProjectsTab: () -> Unit,
    onOpenTemplates: () -> Unit,
    onQuickToolCreate: (EditorToolTab) -> Unit,
    onSelectTemplate: (VideoTemplatePreset) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.deshi_edit_icon),
                        contentDescription = "Deshi Edit লোগো",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
                                append("Deshi ")
                            }
                            withStyle(SpanStyle(color = NeonEmerald, fontWeight = FontWeight.Bold)) {
                                append("Edit")
                            }
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "সেটিংস",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Big Neon Green "নতুন প্রজেক্ট" Hero CTA Button matching mockup
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(listOf(NeonEmeraldBright, NeonEmerald))
                    )
                    .clickable(onClick = onNewProjectClick)
                    .testTag("create_new_project_button")
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x2604140B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ContentCut,
                                contentDescription = null,
                                tint = Color(0xFF04140B),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (isBangla) "নতুন প্রজেক্ট" else "New Project",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF04140B)
                            )
                            Text(
                                text = if (isBangla) "(ভিডিও এডিট করুন)" else "(Edit Video, Audio & Overlays)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF082917)
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color(0xFF04140B),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Colorful 2x3 Quick-Action Tiles matching mockup
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TileBlue,
                        icon = Icons.Default.FolderOpen,
                        label = if (isBangla) "প্রজেক্ট খুলুন" else "Open Project",
                        onClick = onOpenProjectsTab
                    )
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TilePurple,
                        icon = Icons.Default.Star,
                        label = if (isBangla) "টেমপ্লেট" else "Templates",
                        onClick = onOpenTemplates
                    )
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TileMagenta,
                        icon = Icons.Default.Mic,
                        label = if (isBangla) "ভয়েস ওভার" else "Voice Over",
                        onClick = { onQuickToolCreate(EditorToolTab.AUDIO) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TileOrange,
                        icon = Icons.Default.EmojiEmotions,
                        label = if (isBangla) "স্টিকার" else "Stickers",
                        onClick = { onQuickToolCreate(EditorToolTab.STICKER) }
                    )
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TileTeal,
                        icon = Icons.Default.MusicNote,
                        label = if (isBangla) "মিউজিক" else "Music",
                        onClick = { onQuickToolCreate(EditorToolTab.AUDIO) }
                    )
                    QuickTileButton(
                        modifier = Modifier.weight(1f),
                        color = TileSky,
                        icon = Icons.Default.AutoAwesome,
                        label = if (isBangla) "ইফেক্ট" else "Effects",
                        onClick = { onQuickToolCreate(EditorToolTab.EFFECT) }
                    )
                }
            }
        }

        // Popular Templates Section matching mockup
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "জনপ্রিয় টেমপ্লেট" else "Popular Templates",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenTemplates) {
                    Text(if (isBangla) "সব দেখুন >" else "See All >", color = NeonEmerald)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(BuiltInTemplates.all, key = { it.id }) { tpl ->
                    TemplatePosterCard(
                        template = tpl,
                        onClick = { onSelectTemplate(tpl) }
                    )
                }
            }
        }

        // Recent Projects Preview
        if (projects.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "সাম্প্রতিক প্রজেক্ট" else "Recent Projects",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onOpenProjectsTab) {
                        Text("${projects.size}টি >", color = ElectricCyan)
                    }
                }
            }

            items(projects.take(3), key = { it.id }) { proj ->
                ProjectListCard(
                    project = proj,
                    onClick = { onOpenProject(proj.id) },
                    onDelete = null
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickTileButton(
    modifier: Modifier = Modifier,
    color: Color,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = color,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TemplatePosterCard(
    template: VideoTemplatePreset,
    onClick: () -> Unit
) {
    val accent = Color(template.accentHex)
    Box(
        modifier = Modifier
            .width(142.dp)
            .height(176.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.65f), Color(0xFF0A0E0C))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(template.aspectRatio.ratioLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }

        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = template.titleBn,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = template.subtitleBn,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD6E0DA)
            )
        }
    }
}

@Composable
private fun TemplateRowCard(
    template: VideoTemplatePreset,
    onClick: () -> Unit
) {
    val accent = Color(template.accentHex)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = accent)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(template.titleBn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(template.subtitleBn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = NeonEmerald)
        }
    }
}

@Composable
private fun ProjectsArchiveTab(
    projects: List<VideoProject>,
    onCreateNew: () -> Unit,
    onOpenProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সব প্রজেক্ট (${projects.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onCreateNew,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("নতুন", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onCreateNew),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(44.dp))
                        Text("এখনো কোনো প্রজেক্ট সেভ করা হয়নি", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "নতুন প্রজেক্ট তৈরি করে ভিডিও, অডিও ও ওভারলে এডিট করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(projects, key = { it.id }) { project ->
                ProjectListCard(
                    project = project,
                    onClick = { onOpenProject(project.id) },
                    onDelete = { onDeleteProject(project.id) }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreenTab(
    settings: AppSettingsState,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onClearCache: () -> Unit,
    onShowAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (settings.isBanglaLanguage) "সেটিংস" else "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Brand card matching mockup
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.deshi_edit_icon),
                        contentDescription = "Deshi Edit",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Deshi Edit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("v1.0.0 • Media3 Engine", style = MaterialTheme.typography.bodySmall, color = NeonEmerald)
                    }
                }
            }
        }

        // Settings rows matching mockup
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsActionRow(
                        icon = Icons.Default.Language,
                        title = "ভাষা নির্বাচন (Language)",
                        subtitle = if (settings.isBanglaLanguage) "বাংলা" else "English",
                        onClick = onToggleLanguage
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleTheme)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = NeonEmerald)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("থিম পরিবর্তন", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (settings.isDarkTheme) "ডার্ক মোড চালু" else "লাইট মোড চালু",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = settings.isDarkTheme, onCheckedChange = { onToggleTheme() })
                    }
                    SettingsActionRow(
                        icon = Icons.Default.Storage,
                        title = "স্টোরেজ ম্যানেজমেন্ট",
                        subtitle = "মোট ব্যবহৃত: ${formatFileSize(settings.storageBytes)}",
                        trailing = {
                            OutlinedButton(onClick = onClearCache) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ক্যাশ মুছুন")
                            }
                        },
                        onClick = onClearCache
                    )
                    SettingsActionRow(
                        icon = Icons.Default.Info,
                        title = "অ্যাপ সম্পর্কে",
                        subtitle = "Deshi Edit Video Studio",
                        onClick = onShowAbout
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = NeonEmerald)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProjectListCard(
    project: VideoProject,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val thumbPath = project.clips.firstOrNull()?.thumbnailPaths?.firstOrNull()
        ?: project.clips.firstOrNull()?.takeIf { it.isImage }?.filePath

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumbPath != null && File(thumbPath).exists()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = project.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.MovieCreation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = project.aspectRatio.ratioLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatTimecode(project.totalDurationMs)} • ${project.clips.size} ক্লিপ • ${project.audioTracks.size} অডিও",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonEmerald
                )
                Text(
                    text = formatUpdatedDate(project.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "খুলুন", tint = NeonEmerald)
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_project_${project.id}")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "মুছুন",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, AspectRatioPreset) -> Unit
) {
    var title by remember { mutableStateOf("আমার ভিডিও") }
    var selectedRatio by remember { mutableStateOf(AspectRatioPreset.RATIO_9_16) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "নতুন প্রজেক্ট সেটআপ",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("প্রজেক্টের নাম") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_title_input")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ভিডিও রেশিও বেছে নিন", style = MaterialTheme.typography.titleSmall)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectRatioPreset.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { preset ->
                                FilterChip(
                                    selected = selectedRatio == preset,
                                    onClick = { selectedRatio = preset },
                                    label = { Text("${preset.ratioLabel} (${preset.labelBn})", maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonEmerald.copy(alpha = 0.2f),
                                        selectedLabelColor = NeonEmerald
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, selectedRatio) },
                modifier = Modifier.testTag("confirm_create_project_button"),
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
            ) {
                Text("তৈরি করুন", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
