package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.AppLanguage
import com.example.data.repository.AuthRepository
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MemoraBrandLogo
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraOcean
import kotlinx.coroutines.launch

@Composable
fun LanguagePickerScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinue: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            strongSurface = true,
            contentPadding = PaddingValues(28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MemoraBrandLogo(size = 64.dp)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = s.appName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.inkPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = s.chooseLanguageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.chooseLanguageSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LanguageOptionCard(
                        title = "Tiếng Việt",
                        subtitle = "Vietnamese",
                        selected = currentLanguage == AppLanguage.VI,
                        onClick = { onSelectLanguage(AppLanguage.VI) },
                        modifier = Modifier.weight(1f).testTag("pick_lang_vi")
                    )
                    LanguageOptionCard(
                        title = "English",
                        subtitle = "Tiếng Anh",
                        selected = currentLanguage == AppLanguage.EN,
                        onClick = { onSelectLanguage(AppLanguage.EN) },
                        modifier = Modifier.weight(1f).testTag("pick_lang_en")
                    )
                }

                Spacer(Modifier.height(24.dp))
                GlassButton(
                    text = s.continueBtn,
                    onClick = onContinue,
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    modifier = Modifier.fillMaxWidth().testTag("language_continue_button")
                )
            }
        }
    }
}

@Composable
private fun LanguageOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) MemoraOcean.copy(alpha = 0.16f) else palette.glassSurface
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MemoraOcean else palette.glassBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MemoraGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}

private data class OnboardingSlide(
    val icon: ImageVector,
    val title: String,
    val desc: String
)

@Composable
fun OnboardingSlidesScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onComplete: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val slides = listOf(
        OnboardingSlide(Icons.Rounded.PhotoCamera, s.slide1Title, s.slide1Desc),
        OnboardingSlide(Icons.Rounded.Lock, s.slide2Title, s.slide2Desc),
        OnboardingSlide(Icons.Rounded.Collections, s.slide3Title, s.slide3Desc)
    )
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LanguageTogglePill(language = language, onToggle = onToggleLanguage)
            TextButton(
                onClick = onComplete,
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text(s.skip, color = palette.inkSecondary)
            }
        }

        Spacer(Modifier.weight(1f))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()
        ) { page ->
            val slide = slides[page]
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                shape = RoundedCornerShape(30.dp),
                strongSurface = true,
                contentPadding = PaddingValues(30.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(MemoraBrandGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = slide.desc,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(slides.size) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(if (active) 28.dp else 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MemoraOcean else palette.inkSecondary.copy(alpha = 0.3f)
                        )
                )
            }
        }

        Spacer(Modifier.weight(1f))

        val isLast = pagerState.currentPage == slides.lastIndex
        GlassButton(
            text = if (isLast) s.getStarted else s.next,
            onClick = {
                if (isLast) onComplete()
                else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            },
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().testTag("onboarding_next_button")
        )
    }
}

@Composable
fun GoogleSignInScreen(
    authRepo: AuthRepository,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            LanguageTogglePill(language = language, onToggle = onToggleLanguage)
        }

        Spacer(Modifier.weight(1f))

        GlassCard(
            modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            strongSurface = true,
            contentPadding = PaddingValues(28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MemoraBrandLogo(size = 72.dp)
                Spacer(Modifier.height(18.dp))
                Text(
                    text = s.signInTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = s.tagline,
                    style = MaterialTheme.typography.titleSmall,
                    color = MemoraOcean,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = s.signInSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )

                if (errorMessage != null) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MemoraDanger.copy(alpha = 0.14f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MemoraDanger
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                GlassButton(
                    text = if (isLoading) s.signingIn else s.signInWithGoogle,
                    isLoading = isLoading,
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        authRepo.onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button")
                )
            }
        }

        Spacer(Modifier.weight(1f))
    }
}

@Composable
fun UsernameSetupScreen(
    suggestedName: String,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    isBusy: Boolean,
    errorText: String?,
    onClaim: (username: String, displayName: String, bio: String) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    var displayName by remember(suggestedName) { mutableStateOf(suggestedName) }
    var username by remember {
        mutableStateOf(
            suggestedName.lowercase().replace(Regex("[^a-z0-9_.]"), "").take(18)
        )
    }
    var bio by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            strongSurface = true,
            contentPadding = PaddingValues(26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemoraBrandLogo(size = 52.dp)
                LanguageTogglePill(language = language, onToggle = onToggleLanguage)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = s.setupProfileTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.inkPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.setupProfileSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Spacer(Modifier.height(20.dp))

            GlassInput(
                value = displayName,
                onValueChange = { displayName = it.take(50) },
                label = s.displayNameLabel,
                leadingIcon = Icons.Rounded.Person,
                modifier = Modifier.testTag("setup_display_name_input")
            )
            Spacer(Modifier.height(12.dp))
            GlassInput(
                value = username,
                onValueChange = { username = it.lowercase().take(24) },
                label = s.usernameLabel,
                placeholder = s.usernameHint,
                leadingIcon = Icons.Rounded.AlternateEmail,
                modifier = Modifier.testTag("setup_username_input")
            )
            Spacer(Modifier.height(12.dp))
            GlassInput(
                value = bio,
                onValueChange = { bio = it.take(200) },
                label = s.bioLabel,
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.testTag("setup_bio_input")
            )

            if (!errorText.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MemoraDanger
                )
            }

            Spacer(Modifier.height(22.dp))
            GlassButton(
                text = s.finishSetup,
                isLoading = isBusy,
                onClick = { onClaim(username, displayName, bio) },
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.fillMaxWidth().testTag("finish_profile_setup_button")
            )
        }
    }
}
