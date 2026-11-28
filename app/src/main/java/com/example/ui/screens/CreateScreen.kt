package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.media.MediaProcessor
import com.example.data.model.AudienceType
import com.example.data.model.CreateDraft
import com.example.data.model.CropAspect
import com.example.data.model.MediaFilter
import com.example.data.model.PublicProfile
import com.example.data.model.SharedAlbum
import com.example.data.model.UserAccount
import com.example.ui.components.AvatarView
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.audienceLabel
import com.example.ui.i18n.filterLabel
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraOcean
import com.example.viewmodel.CreateUiState
import java.io.File

@Composable
fun CreateScreen(
    currentUser: UserAccount,
    state: CreateUiState,
    drafts: List<CreateDraft>,
    friendsProfiles: List<PublicProfile>,
    albums: List<SharedAlbum>,
    onToggleStoryMode: (Boolean) -> Unit,
    onAddPickedUris: (List<Uri>) -> Unit,
    onAddCapturedUri: (Uri) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onUpdateFilter: (MediaFilter) -> Unit,
    onRotate90: () -> Unit,
    onUpdateAspect: (CropAspect) -> Unit,
    onUpdateTrim: (Float, Float) -> Unit,
    onCaptionChange: (String) -> Unit,
    onHashtagsChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onAudienceChange: (AudienceType) -> Unit,
    onToggleSpecificFriend: (String) -> Unit,
    onSelectAlbumId: (String?) -> Unit,
    onQuickCreateAlbum: (title: String, invitedUids: List<String>, onCreated: (String) -> Unit) -> Unit,
    onSaveDraft: () -> Unit,
    onLoadDraft: (CreateDraft) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onPublish: () -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    var showCameraModal by remember { mutableStateOf(false) }
    var showDraftsModal by remember { mutableStateOf(false) }
    var showSpecificFriendsModal by remember { mutableStateOf(false) }
    var showPermissionPrompt by remember { mutableStateOf(false) }
    var showPhotoEditorModal by remember { mutableStateOf(false) }
    var showQuickAlbumModal by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) onAddPickedUris(uris)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showPermissionPrompt = false
            showCameraModal = true
        } else {
            showPermissionPrompt = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 20.dp,
                start = 14.dp,
                end = 14.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Mode & Drafts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.createTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.inkPrimary
            )
            TextButton(onClick = { showDraftsModal = true }) {
                Icon(Icons.Rounded.Drafts, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("${s.draftsTitle} (${drafts.size})", color = MemoraOcean)
            }
        }

        // Post / 24h Story Mode Switch
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !state.isStoryMode,
                onClick = { onToggleStoryMode(false) },
                label = { Text(s.createPostMode) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MemoraOcean,
                    selectedLabelColor = Color.White
                )
            )
            FilterChip(
                selected = state.isStoryMode,
                onClick = { onToggleStoryMode(true) },
                label = { Text(s.createStoryMode) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MemoraOcean,
                    selectedLabelColor = Color.White
                )
            )
        }

        // Source Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassButton(
                text = s.pickMedia,
                onClick = {
                    multiPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                icon = Icons.Rounded.PhotoLibrary,
                modifier = Modifier.weight(1f).testTag("pick_media_button")
            )
            GlassButton(
                text = s.openCamera,
                onClick = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) showCameraModal = true
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                icon = Icons.Rounded.CameraAlt,
                isPrimary = false,
                modifier = Modifier.testTag("open_camera_button")
            )
        }

        if (showPermissionPrompt) {
            GlassCard(shape = RoundedCornerShape(20.dp)) {
                Text(s.cameraPermissionNeeded, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                Spacer(Modifier.height(8.dp))
                GlassButton(
                    text = s.grantPermission,
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    isPrimary = false
                )
            }
        }

        if (state.mediaItems.isEmpty()) {
            EmptyStateGlassCard(
                icon = Icons.Rounded.Collections,
                title = s.createEmptyTitle,
                description = s.createEmptyDesc
            )
        } else {
            val activeItem = state.mediaItems.getOrNull(state.selectedIndex) ?: state.mediaItems.first()
            val activeFilter = MediaFilter.fromRaw(activeItem.filterName)
            val activeAspect = CropAspect.entries.firstOrNull { it.name == activeItem.aspectName } ?: CropAspect.ORIGINAL
            val colorFilter = remember(activeFilter) {
                MediaProcessor.composeColorMatrix(activeFilter)?.let { ColorFilter.colorMatrix(it) }
            }

            // Live Preview Card
            GlassCard(contentPadding = PaddingValues(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(activeAspect.ratio ?: 1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeItem.isVideo) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AsyncImage(
                                model = Uri.parse(activeItem.uriString),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(10.dp)
                            )
                        }
                    } else {
                        AsyncImage(
                            model = Uri.parse(activeItem.uriString),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .rotate(activeItem.rotationDegrees.toFloat())
                        )
                        Surface(
                            onClick = { showPhotoEditorModal = true },
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.62f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("photo_edit_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = s.editPhotoBtn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Multi-item Thumbnail Strip
                if (state.mediaItems.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.mediaItems.forEachIndexed { idx, item ->
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (idx == state.selectedIndex) 2.5.dp else 1.dp,
                                        color = if (idx == state.selectedIndex) MemoraOcean else palette.glassBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectIndex(idx) }
                            ) {
                                AsyncImage(
                                    model = Uri.parse(item.uriString),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { onRemoveAt(idx) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Editor Tools
            GlassCard {
                Text(s.editTools, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Spacer(Modifier.height(8.dp))

                if (activeItem.isVideo) {
                    Text(
                        text = "${s.trimVideo}: ${(activeItem.trimStartFraction * 100).toInt()}% – ${(activeItem.trimEndFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary
                    )
                    RangeSlider(
                        value = activeItem.trimStartFraction..activeItem.trimEndFraction,
                        onValueChange = { range -> onUpdateTrim(range.start, range.endInclusive) },
                        valueRange = 0f..1f
                    )
                } else {
                    // Filters
                    Text(s.filterLabel, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MediaFilter.entries.forEach { f ->
                            FilterChip(
                                selected = activeFilter == f,
                                onClick = { onUpdateFilter(f) },
                                label = { Text(s.filterLabel(f)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    // Aspect + Rotate
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CropAspect.entries.forEach { aspect ->
                            val label = when (aspect) {
                                CropAspect.ORIGINAL -> s.filterOriginal
                                CropAspect.SQUARE -> "1:1"
                                CropAspect.PORTRAIT -> "4:5"
                                CropAspect.WIDE -> "16:9"
                            }
                            FilterChip(
                                selected = activeAspect == aspect,
                                onClick = { onUpdateAspect(aspect) },
                                label = { Text(label) }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = onRotate90,
                            label = { Text(s.rotate90) },
                            leadingIcon = { Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        // Caption, Hashtags, Location, Audience
        GlassCard {
            GlassInput(
                value = state.caption,
                onValueChange = { onCaptionChange(it.take(1000)) },
                label = s.captionLabel,
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.testTag("create_caption_input")
            )
            if (!state.isStoryMode) {
                Spacer(Modifier.height(10.dp))
                GlassInput(
                    value = state.hashtagsText,
                    onValueChange = { onHashtagsChange(it.take(200)) },
                    label = s.hashtagsLabel,
                    leadingIcon = Icons.Rounded.Tag
                )
                Spacer(Modifier.height(10.dp))
                GlassInput(
                    value = state.location,
                    onValueChange = { onLocationChange(it.take(100)) },
                    label = s.locationLabel,
                    leadingIcon = Icons.Rounded.LocationOn
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(s.audienceLabel, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudienceType.entries.forEach { aud ->
                    FilterChip(
                        selected = state.audience == aud,
                        onClick = {
                            onAudienceChange(aud)
                            if (aud == AudienceType.SPECIFIC) showSpecificFriendsModal = true
                        },
                        label = { Text(s.audienceLabel(aud)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MemoraOcean,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            if (state.audience == AudienceType.SPECIFIC) {
                TextButton(onClick = { showSpecificFriendsModal = true }) {
                    Text(s.selectedFriendsCount(state.selectedFriendUids.size), color = MemoraOcean)
                }
            }

            if (!state.isStoryMode) {
                Spacer(Modifier.height(14.dp))
                Text(s.addToAlbumOptional, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedAlbumId == null,
                        onClick = { onSelectAlbumId(null) },
                        label = { Text(s.noAlbumOption) },
                        modifier = Modifier.testTag("album_option_none"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MemoraOcean,
                            selectedLabelColor = Color.White
                        )
                    )
                    albums.forEach { album ->
                        FilterChip(
                            selected = state.selectedAlbumId == album.id,
                            onClick = { onSelectAlbumId(album.id) },
                            label = { Text(album.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MemoraOcean,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showQuickAlbumModal = true },
                        label = { Text(s.quickNewAlbum) },
                        modifier = Modifier.testTag("quick_new_album_chip")
                    )
                }
            }
        }

        if (state.isPublishing) {
            GlassCard {
                Text(s.publishing, style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = MemoraGreen
                )
            }
        }

        if (!state.error.isNullOrBlank()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("create_error_banner"),
                strongSurface = true
            ) {
                Text(
                    text = state.error,
                    color = MemoraDanger,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.uploadFailedRetryHint,
                    color = palette.inkSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                GlassButton(
                    text = s.retry,
                    onClick = onPublish,
                    icon = Icons.Rounded.Refresh,
                    enabled = state.mediaItems.isNotEmpty() && !state.isPublishing,
                    modifier = Modifier.fillMaxWidth().testTag("retry_publish_button")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassButton(
                text = s.saveDraft,
                onClick = onSaveDraft,
                isPrimary = false,
                enabled = !state.isPublishing && (state.mediaItems.isNotEmpty() || state.caption.isNotBlank()),
                modifier = Modifier.weight(1f)
            )
            GlassButton(
                text = if (state.error != null) s.retry else s.publishNow,
                onClick = onPublish,
                icon = Icons.Rounded.AutoAwesome,
                isLoading = state.isPublishing,
                enabled = state.mediaItems.isNotEmpty() && !state.isPublishing,
                modifier = Modifier.weight(1.3f).testTag("publish_moment_button")
            )
        }
    }

    if (showCameraModal) {
        CameraCaptureDialog(
            onDismiss = { showCameraModal = false },
            onCaptured = { uri ->
                showCameraModal = false
                onAddCapturedUri(uri)
            }
        )
    }

    if (showPhotoEditorModal) {
        val activeItem = state.mediaItems.getOrNull(state.selectedIndex)
        if (activeItem != null && !activeItem.isVideo) {
            PhotoEditorModal(
                uriString = activeItem.uriString,
                initialFilter = MediaFilter.fromRaw(activeItem.filterName),
                initialAspect = CropAspect.entries.firstOrNull { it.name == activeItem.aspectName } ?: CropAspect.ORIGINAL,
                initialRotation = activeItem.rotationDegrees,
                onDismiss = { showPhotoEditorModal = false },
                onApply = { newFilter, newAspect, newRotation ->
                    onUpdateFilter(newFilter)
                    onUpdateAspect(newAspect)
                    val steps = (((newRotation - activeItem.rotationDegrees) % 360) + 360) % 360 / 90
                    repeat(steps) { onRotate90() }
                    showPhotoEditorModal = false
                }
            )
        } else {
            showPhotoEditorModal = false
        }
    }

    if (showDraftsModal) {
        GlassModal(onDismiss = { showDraftsModal = false }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.draftsTitle, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                IconButton(onClick = { showDraftsModal = false }) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close)
                }
            }
            if (drafts.isEmpty()) {
                Text(
                    text = s.createEmptyDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.glassSurface)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = draft.caption.ifBlank { "${draft.mediaItems.size} media" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.inkPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = s.audienceLabel(AudienceType.fromRaw(draft.audienceName)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                            TextButton(onClick = {
                                onLoadDraft(draft)
                                showDraftsModal = false
                            }) { Text(s.loadDraft, color = MemoraOcean) }
                            IconButton(onClick = { onDeleteDraft(draft.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MemoraDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpecificFriendsModal) {
        GlassModal(onDismiss = { showSpecificFriendsModal = false }) {
            Text(s.selectSpecificFriends, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            Spacer(Modifier.height(10.dp))
            if (friendsProfiles.isEmpty()) {
                Text(s.noFriendsForSpecific, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(friendsProfiles, key = { it.uid }) { friend ->
                        val checked = state.selectedFriendUids.contains(friend.uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleSpecificFriend(friend.uid) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleSpecificFriend(friend.uid) })
                            AvatarView(displayName = friend.displayName, avatarBase64 = friend.avatarData, size = 34.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(friend.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                Text("@${friend.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassButton(
                text = s.confirm,
                onClick = { showSpecificFriendsModal = false },
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showQuickAlbumModal) {
        QuickCreateAlbumModal(
            friendsProfiles = friendsProfiles,
            onDismiss = { showQuickAlbumModal = false },
            onCreate = { title, invited ->
                onQuickCreateAlbum(title, invited) { newAlbumId ->
                    onSelectAlbumId(newAlbumId)
                    showQuickAlbumModal = false
                }
            }
        )
    }
}

@Composable
private fun QuickCreateAlbumModal(
    friendsProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var invited by remember { mutableStateOf(setOf<String>()) }

    GlassModal(onDismiss = onDismiss) {
        Text(s.createAlbum, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
        Spacer(Modifier.height(12.dp))
        GlassInput(
            value = title,
            onValueChange = { title = it.take(60) },
            label = s.albumTitleLabel,
            modifier = Modifier.testTag("quick_album_title_input")
        )

        if (friendsProfiles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(s.inviteFriends, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            LazyColumn(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                items(friendsProfiles, key = { it.uid }) { f ->
                    val checked = invited.contains(f.uid)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { invited = if (checked) invited - f.uid else invited + f.uid }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = {
                            invited = if (checked) invited - f.uid else invited + f.uid
                        })
                        AvatarView(displayName = f.displayName, avatarBase64 = f.avatarData, size = 32.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${f.displayName} (@${f.username})",
                            color = palette.inkPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton(text = s.cancel, onClick = onDismiss, isPrimary = false, modifier = Modifier.weight(1f))
            GlassButton(
                text = s.confirm,
                onClick = { onCreate(title, invited.toList()) },
                enabled = title.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("quick_album_confirm_button")
            )
        }
    }
}

@Composable
private fun CameraCaptureDialog(
    onDismiss: () -> Unit,
    onCaptured: (Uri) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val s = LocalStrings.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            val previewView = remember { PreviewView(context) }

            LaunchedEffect(Unit) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val capture = ImageCapture.Builder().build()
                        imageCapture = capture
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                    } catch (_: Exception) {
                    }
                }, ContextCompat.getMainExecutor(context))
            }

            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(20.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = s.close, tint = Color.White)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(MemoraBrandGradient)
                    .border(4.dp, Color.White, CircleShape)
                    .clickable {
                        val capture = imageCapture ?: return@clickable
                        val file = File(context.cacheDir, "memora_${System.currentTimeMillis()}.jpg")
                        val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                        capture.takePicture(
                            opts,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    onCaptured(Uri.fromFile(file))
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    onDismiss()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = s.takePhoto, tint = Color.White)
            }
        }
    }
}

@Composable
private fun PhotoEditorModal(
    uriString: String,
    initialFilter: MediaFilter,
    initialAspect: CropAspect,
    initialRotation: Int,
    onDismiss: () -> Unit,
    onApply: (MediaFilter, CropAspect, Int) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    var draftFilter by remember(uriString) { mutableStateOf(initialFilter) }
    var draftAspect by remember(uriString) { mutableStateOf(initialAspect) }
    var draftRotation by remember(uriString) { mutableStateOf(initialRotation) }

    val colorFilter = remember(draftFilter) {
        MediaProcessor.composeColorMatrix(draftFilter)?.let { ColorFilter.colorMatrix(it) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundBase)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                strongSurface = true,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("photo_editor_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkPrimary)
                    }
                    Text(
                        text = s.photoEditorTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary
                    )
                    TextButton(
                        onClick = {
                            draftFilter = MediaFilter.ORIGINAL
                            draftAspect = CropAspect.ORIGINAL
                            draftRotation = 0
                        },
                        modifier = Modifier.testTag("photo_editor_reset")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.resetEdit, color = MemoraOcean)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(draftAspect.ratio ?: 1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = Uri.parse(uriString),
                        contentDescription = s.photoEditorTitle,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(draftRotation.toFloat())
                    )
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                strongSurface = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(s.filterLabel, style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaFilter.entries.forEach { f ->
                        FilterChip(
                            selected = draftFilter == f,
                            onClick = { draftFilter = f },
                            label = { Text(s.filterLabel(f)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MemoraOcean,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(s.cropLabel, style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CropAspect.entries.forEach { aspect ->
                        val label = when (aspect) {
                            CropAspect.ORIGINAL -> s.filterOriginal
                            CropAspect.SQUARE -> "1:1"
                            CropAspect.PORTRAIT -> "4:5"
                            CropAspect.WIDE -> "16:9"
                        }
                        FilterChip(
                            selected = draftAspect == aspect,
                            onClick = { draftAspect = aspect },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MemoraOcean,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { draftRotation = (draftRotation + 90) % 360 },
                        label = { Text(s.rotate90) },
                        leadingIcon = { Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassButton(
                        text = s.cancel,
                        onClick = onDismiss,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = s.applyEdit,
                        onClick = { onApply(draftFilter, draftAspect, draftRotation) },
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.weight(1f).testTag("photo_editor_apply")
                    )
                }
            }
        }
    }
}
