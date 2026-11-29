package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.domain.model.AiProviderType
import com.example.domain.model.ApiConfig
import com.example.domain.model.ChatRole
import com.example.ui.components.AnimatedGradientBorderBox
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.ColorfulToolGradients
import com.example.ui.components.IqEditBadgeLogo
import com.example.ui.components.MarkdownText
import com.example.ui.components.NeuralWaveformIndicator
import com.example.ui.components.OrbitalEnergySpinner
import com.example.ui.components.PulsingStatusOrb
import com.example.ui.components.rememberSpringPressScale
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VioletAccent
import kotlinx.coroutines.delay

private data class StarterPrompt(val title: String, val prompt: String)

private val starterPrompts = listOf(
    StarterPrompt("Identity", "Who created you?"),
    StarterPrompt("বাংলা গল্প", "বাংলায় ভবিষ্যতের ঢাকা শহর নিয়ে একটি ছোট ও অনুপ্রেরণাদায়ক গল্প লিখো।"),
    StarterPrompt("Kotlin Code", "Write a clean Kotlin coroutine function with retry logic and explain how it works."),
    StarterPrompt("Science Brief", "Explain how quantum computers differ from classical computers in simple terms.")
)

@Composable
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    isGenerating: Boolean,
    streamingText: String,
    chatError: String?,
    editingMessage: ChatMessageEntity?,
    apiConfig: ApiConfig,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onEditMessage: (ChatMessageEntity) -> Unit,
    onCancelEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalIqEditColors.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            inputText = editingMessage.content
        }
    }

    LaunchedEffect(messages.size, streamingText.length, isGenerating, chatError) {
        val totalItems = messages.size + (if (isGenerating) 1 else 0) + (if (chatError != null) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    AuroraAmbientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // Top Header Bar
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showDrawerButton) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_drawer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = stringResource(R.string.cd_open_drawer)
                            )
                        }
                    }
                    IqEditBadgeLogo(size = 34.dp, animated = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "IQ Edit",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isPreview = apiConfig.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE
                        val modelBadge = if (isPreview) {
                            "Preview Mode • Add API Key for Live AI"
                        } else {
                            "${apiConfig.provider.displayName} • ${apiConfig.chatModel}"
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PulsingStatusOrb(
                                color = if (isPreview) extra.warningBannerText else PrimaryGreen,
                                size = 6.dp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = modelBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isPreview) extra.warningBannerText else PrimaryGreen
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddComment,
                            contentDescription = "New Chat",
                            tint = PrimaryGreen
                        )
                    }
                }
            }

            // Notice Banner when in Preview Mode without a configured API key
            if (apiConfig.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = extra.warningBannerBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, extra.warningBannerText.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = extra.warningBannerText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Preview Mode active. Add your Google AI Studio, Vertex Express (AQ.), or OpenAI key in API Settings for live responses.",
                            style = MaterialTheme.typography.bodySmall.copy(color = extra.warningBannerText),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenApiSettings) {
                            Text(
                                text = "API Settings",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = PrimaryGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // Message Feed or Empty Hero State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (messages.isEmpty() && !isGenerating && chatError == null) {
                    ChatEmptyState(
                        isLive = apiConfig.provider != AiProviderType.IQ_EDIT_CLOUD_FIREBASE && apiConfig.hasApiKey,
                        onStarterSelected = { prompt -> onSendMessage(prompt) },
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                            val isLastAssistant = msg.role == ChatRole.ASSISTANT.name &&
                                index == messages.indexOfLast { it.role == ChatRole.ASSISTANT.name }
                            MessageBubble(
                                message = msg,
                                isLastAssistant = isLastAssistant && !isGenerating,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                    onCopyFeedback("Response copied to clipboard")
                                },
                                onEdit = { onEditMessage(msg) },
                                onRegenerate = onRegenerate,
                                onCopyCode = onCopyFeedback
                            )
                        }

                        if (isGenerating) {
                            item(key = "streaming_bubble") {
                                StreamingAssistantBubble(
                                    text = streamingText,
                                    onCopyCode = onCopyFeedback
                                )
                            }
                        }

                        if (chatError != null) {
                            item(key = "error_card") {
                                ChatErrorCard(
                                    message = chatError,
                                    onRetry = onRegenerate,
                                    onOpenApiSettings = onOpenApiSettings
                                )
                            }
                        }
                    }
                }
            }

            // Editing Banner
            AnimatedVisibility(visible = editingMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrimaryGreen.copy(alpha = 0.12f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Editing message — resending will update replies below it",
                        style = MaterialTheme.typography.bodySmall.copy(color = PrimaryGreen),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        onCancelEdit()
                        inputText = ""
                    }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel edit", tint = PrimaryGreen)
                    }
                }
            }

            // Composer Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (inputText.isNotBlank()) PrimaryGreen.copy(alpha = 0.45f) else extra.subtleBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.chat_input_hint),
                                style = MaterialTheme.typography.bodyMedium.copy(color = extra.mutedText)
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(20.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!isGenerating) {
                                    val toSend = inputText
                                    if (toSend.isNotBlank()) inputText = ""
                                    onSendMessage(toSend)
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGreen,
                            unfocusedBorderColor = extra.subtleBorder,
                            focusedContainerColor = extra.cardElevated,
                            unfocusedContainerColor = extra.cardElevated
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    val sendInteraction = remember { MutableInteractionSource() }
                    val sendScale = rememberSpringPressScale(sendInteraction)

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .scale(sendScale)
                            .clip(CircleShape)
                            .background(
                                if (isGenerating) {
                                    Brush.linearGradient(listOf(extra.cardElevated, extra.cardElevated))
                                } else {
                                    Brush.linearGradient(listOf(PrimaryGreen, CyanGlow))
                                }
                            )
                            .clickable(
                                interactionSource = sendInteraction,
                                indication = null,
                                enabled = !isGenerating
                            ) {
                                val toSend = inputText
                                if (toSend.isNotBlank()) inputText = ""
                                onSendMessage(toSend)
                            }
                            .testTag("send_message_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isGenerating) {
                            OrbitalEnergySpinner(size = 34.dp)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = PureBlack,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatEmptyState(
    isLive: Boolean,
    onStarterSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalIqEditColors.current
    val floatTransition = rememberInfiniteTransition(label = "hero_float")
    val floatOffset by floatTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )

    var revealList by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        revealList = true
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AnimatedGradientBorderBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(182.dp),
                cornerRadius = 22.dp,
                borderWidth = 1.8.dp,
                containerColor = PureBlack,
                colors = listOf(PrimaryGreen, CyanGlow, VioletAccent, PrimaryGreenGlow, PrimaryGreen)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(21.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner),
                        contentDescription = "IQ Edit neural workspace banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.88f))
                                )
                            )
                            .padding(18.dp)
                    ) {
                        // Top status pill
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(1.dp, PrimaryGreen.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PulsingStatusOrb(
                                color = if (isLive) PrimaryGreen else extra.warningBannerText,
                                size = 7.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isLive) "Neural Engine Active" else "Setup Needed",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = PureWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.align(Alignment.BottomStart),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IqEditBadgeLogo(
                                size = 50.dp,
                                animated = true,
                                modifier = Modifier.graphicsLayer { translationY = floatOffset }
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "IQ Edit",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Think Smarter. Create Better.",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = CyanGlow)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Try asking in English or বাংলা",
                style = MaterialTheme.typography.titleSmall.copy(color = extra.mutedText),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        itemsIndexed(starterPrompts) { idx, starter ->
            val gradientColors = ColorfulToolGradients[idx % ColorfulToolGradients.size]
            val interactionSource = remember { MutableInteractionSource() }
            val scale = rememberSpringPressScale(interactionSource)

            AnimatedVisibility(
                visible = revealList,
                enter = fadeIn(tween(320, delayMillis = idx * 75)) +
                    slideInVertically(
                        animationSpec = spring(dampingRatio = 0.78f),
                        initialOffsetY = { it / 3 }
                    )
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scale(scale)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(interactionSource = interactionSource, indication = null) {
                            onStarterSelected(starter.prompt)
                        }
                        .testTag("starter_prompt_$idx"),
                    shape = RoundedCornerShape(16.dp),
                    color = extra.cardElevated.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        gradientColors.first().copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            gradientColors[0].copy(alpha = 0.25f),
                                            gradientColors[1].copy(alpha = 0.25f)
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    gradientColors[0].copy(alpha = 0.5f),
                                    RoundedCornerShape(11.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = gradientColors[0],
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = starter.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = gradientColors[0],
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = starter.prompt,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageEntity,
    isLastAssistant: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onCopyCode: (String) -> Unit
) {
    val extra = LocalIqEditColors.current
    val isUser = message.role == ChatRole.USER.name

    if (isUser) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 520.dp),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
                color = extra.userBubble,
                border = androidx.compose.foundation.BorderStroke(1.dp, PrimaryGreen.copy(alpha = 0.35f))
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (extra.isDark) PureWhite else Color(0xFF064E3B)
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_message),
                        modifier = Modifier.size(14.dp),
                        tint = extra.mutedText
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit & Resend", style = MaterialTheme.typography.labelSmall.copy(color = extra.mutedText))
                }
            }
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = extra.assistantBubble.copy(alpha = 0.94f),
            border = androidx.compose.foundation.BorderStroke(1.dp, extra.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IqEditBadgeLogo(size = 24.dp, animated = false)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "IQ Edit",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = PrimaryGreen,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (message.isPlaceholder) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(extra.warningBannerBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Preview Mode",
                                style = MaterialTheme.typography.labelSmall.copy(color = extra.warningBannerText)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                MarkdownText(
                    markdown = message.content,
                    onCopiedCode = onCopyCode
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_response),
                            tint = extra.mutedText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", style = MaterialTheme.typography.labelSmall.copy(color = extra.mutedText))
                    }
                    if (isLastAssistant) {
                        TextButton(onClick = onRegenerate) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.cd_regenerate_response),
                                tint = PrimaryGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate", style = MaterialTheme.typography.labelSmall.copy(color = PrimaryGreen))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    text: String,
    onCopyCode: (String) -> Unit
) {
    val extra = LocalIqEditColors.current
    AnimatedGradientBorderBox(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        borderWidth = 1.6.dp,
        containerColor = extra.assistantBubble,
        colors = listOf(PrimaryGreen, CyanGlow, VioletAccent, PrimaryGreenGlow, PrimaryGreen),
        durationMillis = 2800
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IqEditBadgeLogo(size = 26.dp, animated = true)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "IQ Edit",
                    style = MaterialTheme.typography.labelLarge.copy(color = PrimaryGreen, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.width(10.dp))
                NeuralWaveformIndicator()
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (text.isBlank()) "Thinking..." else "Streaming...",
                    style = MaterialTheme.typography.labelSmall.copy(color = CyanGlow)
                )
            }
            if (text.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                MarkdownText(markdown = text, onCopiedCode = onCopyCode)
            }
        }
    }
}

@Composable
private fun ChatErrorCard(
    message: String,
    onRetry: () -> Unit,
    onOpenApiSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Response Error",
                    style = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onErrorContainer)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onErrorContainer)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                ) {
                    Text("Retry")
                }
                TextButton(onClick = onOpenApiSettings) {
                    Text("Check API Settings")
                }
            }
        }
    }
}
