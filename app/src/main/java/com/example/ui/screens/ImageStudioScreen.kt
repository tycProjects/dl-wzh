package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.GeneratedImageEntity
import com.example.domain.model.AiProviderType
import com.example.domain.model.ApiConfig
import com.example.domain.model.ImageAspectRatio
import com.example.domain.model.ImageStylePreset
import com.example.ui.components.AnimatedGradientBorderBox
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.OrbitalEnergySpinner
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.ImageStudioUiState
import java.io.File

@Composable
fun ImageStudioScreen(
    uiState: ImageStudioUiState,
    history: List<GeneratedImageEntity>,
    apiConfig: ApiConfig,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onGenerate: (String, ImageStylePreset, ImageAspectRatio) -> Unit,
    onDownloadImage: (GeneratedImageEntity) -> Unit,
    onSelectHistoryImage: (GeneratedImageEntity) -> Unit,
    onDeleteHistoryImage: (GeneratedImageEntity) -> Unit,
    onOpenApiSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val extra = LocalIqEditColors.current

    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(ImageStylePreset.DIGITAL_ART) }
    var selectedAspect by remember { mutableStateOf(ImageAspectRatio.SQUARE_1_1) }

    val isImageApiConfigured = apiConfig.provider != AiProviderType.IQ_EDIT_CLOUD_FIREBASE &&
        apiConfig.hasApiKey &&
        apiConfig.imageModel.isNotBlank()

    AuroraAmbientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDrawerButton) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                    }
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = "Image Studio",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (isImageApiConfigured) "Connected: ${apiConfig.imageModel}" else "Setup Required",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isImageApiConfigured) PrimaryGreen else extra.warningBannerText
                        )
                    )
                }
            }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isImageApiConfigured) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = extra.warningBannerBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, extra.warningBannerText.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = extra.warningBannerText
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Image API Setup Required",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = extra.warningBannerText,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.image_setup_notice),
                                style = MaterialTheme.typography.bodySmall.copy(color = extra.warningBannerText)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onOpenApiSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Configure Image API", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Image Prompt") },
                    placeholder = { Text("Describe the scene, lighting, subject, and details...", color = extra.mutedText) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = extra.subtleBorder,
                        focusedContainerColor = extra.cardElevated,
                        unfocusedContainerColor = extra.cardElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_prompt_input")
                )
            }

            item {
                Text(
                    text = "Style Preset",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImageStylePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedStyle == preset,
                            onClick = { selectedStyle = preset },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryGreen
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Aspect Ratio",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImageAspectRatio.entries.forEach { ratio ->
                        FilterChip(
                            selected = selectedAspect == ratio,
                            onClick = { selectedAspect = ratio },
                            label = { Text(ratio.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryGreen
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                val isLoading = uiState is ImageStudioUiState.Loading
                Button(
                    onClick = { onGenerate(prompt, selectedStyle, selectedAspect) },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_image_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureBlack, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Synthesizing Image...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Image", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Preview Area
            item {
                ImagePreviewCard(
                    uiState = uiState,
                    aspectRatio = selectedAspect,
                    onDownload = onDownloadImage,
                    onRegenerate = {
                        val activePrompt = prompt.ifBlank {
                            (uiState as? ImageStudioUiState.Success)?.image?.prompt.orEmpty()
                        }
                        if (activePrompt.isNotBlank()) {
                            onGenerate(activePrompt, selectedStyle, selectedAspect)
                        }
                    }
                )
            }

            if (history.isNotEmpty()) {
                item {
                    Text(
                        text = "Generation History (${history.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                modifier = Modifier
                                    .width(168.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        prompt = item.prompt
                                        onSelectHistoryImage(item)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = extra.cardElevated,
                                border = androidx.compose.foundation.BorderStroke(1.dp, extra.subtleBorder)
                            ) {
                                Column {
                                    AsyncImage(
                                        model = File(item.localFilePath),
                                        contentDescription = item.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(128.dp)
                                    )
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = item.prompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${item.aspectRatio} • ${item.style}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = PrimaryGreen),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { onDeleteHistoryImage(item) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete image",
                                                    tint = extra.mutedText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
        }
    }
}

@Composable
private fun ImagePreviewCard(
    uiState: ImageStudioUiState,
    aspectRatio: ImageAspectRatio,
    onDownload: (GeneratedImageEntity) -> Unit,
    onRegenerate: () -> Unit
) {
    val extra = LocalIqEditColors.current
    AnimatedGradientBorderBox(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        borderWidth = 1.5.dp,
        containerColor = extra.cardElevated,
        colors = listOf(PrimaryGreen, CyanGlow, VioletAccent, PrimaryGreenGlow, PrimaryGreen)
    ) {
        AnimatedContent(
            targetState = uiState,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
            label = "image_preview_state"
        ) { state ->
            when (state) {
                ImageStudioUiState.Idle -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = CyanGlow.copy(alpha = 0.85f),
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Your generated artwork will appear here",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Choose a style and aspect ratio, then tap Generate Image.",
                            style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                        )
                    }
                }

                ImageStudioUiState.Loading -> {
                    val pulse = rememberInfiniteTransition(label = "imgPulse")
                    val alpha by pulse.animateFloat(
                        initialValue = 0.45f,
                        targetValue = 0.95f,
                        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                        label = "imgPulseAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio.ratioFloat.coerceIn(0.6f, 1.8f))
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        PrimaryGreen.copy(alpha = 0.16f),
                                        CyanGlow.copy(alpha = 0.08f),
                                        extra.cardElevated
                                    )
                                )
                            )
                            .alpha(alpha),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            OrbitalEnergySpinner(size = 64.dp)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Synthesizing AI Artwork...",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = CyanGlow,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                is ImageStudioUiState.Success -> {
                    Column(modifier = Modifier.padding(12.dp)) {
                        AsyncImage(
                            model = File(state.image.localFilePath),
                            contentDescription = state.image.prompt,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.image.prompt,
                            style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onDownload(state.image) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save")
                            }
                            OutlinedButton(
                                onClick = onRegenerate,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Regenerate")
                            }
                        }
                    }
                }

                is ImageStudioUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Image Generation Unavailable",
                            style = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = onRegenerate) {
                            Text("Try Again")
                        }
                    }
                }
            }
        }
    }
}
