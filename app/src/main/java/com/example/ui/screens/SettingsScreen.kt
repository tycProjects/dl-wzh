package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AudienceType
import com.example.data.model.PublicProfile
import com.example.data.model.ThemeMode
import com.example.data.model.UserAccount
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassModal
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.audienceLabel
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraOcean

@Composable
fun SettingsScreen(
    currentUser: UserAccount,
    googleEmail: String?,
    currentLanguage: AppLanguage,
    currentThemeMode: ThemeMode,
    publicProfiles: List<PublicProfile>,
    isBusy: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onUpdateSettings: (
        defaultAudience: AudienceType?,
        discoverable: Boolean?,
        notifyLikes: Boolean?,
        notifyComments: Boolean?,
        notifyFriends: Boolean?,
        notifyMessages: Boolean?
    ) -> Unit,
    onUnblockUser: (String) -> Unit,
    onLogOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val profileByUid = remember(publicProfiles) { publicProfiles.associateBy { it.uid } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            strongSurface = true,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.close,
                            tint = palette.inkPrimary
                        )
                    }
                    Text(
                        text = s.settings,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary
                    )
                }
                LanguageTogglePill(
                    language = currentLanguage,
                    onToggle = {
                        val next = if (currentLanguage == AppLanguage.VI) AppLanguage.EN else AppLanguage.VI
                        onSelectLanguage(next)
                    }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Language & Theme
            item {
                GlassCard(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = MemoraOcean)
                        Spacer(Modifier.width(8.dp))
                        Text(s.languageSetting, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            AppLanguage.VI to "Tiếng Việt",
                            AppLanguage.EN to "English"
                        ).forEach { (lang, label) ->
                            val selected = currentLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_lang_${lang.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MemoraOcean,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MemoraOcean)
                        Spacer(Modifier.width(8.dp))
                        Text(s.themeSetting, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to s.themeSystem,
                            ThemeMode.LIGHT to s.themeLight,
                            ThemeMode.DARK to s.themeDark
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = currentThemeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MemoraOcean,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Privacy & Default Audience
            item {
                val defaultAud = AudienceType.fromRaw(currentUser.defaultAudience)
                GlassCard(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MemoraOcean)
                        Spacer(Modifier.width(8.dp))
                        Text(s.defaultAudienceSetting, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudienceType.entries.forEach { aud ->
                            FilterChip(
                                selected = defaultAud == aud,
                                onClick = { onUpdateSettings(aud, null, null, null, null, null) },
                                label = { Text(s.audienceLabel(aud)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MemoraOcean,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = s.privacyDiscoverable,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = s.privacyDiscoverableDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Switch(
                            checked = currentUser.discoverable,
                            onCheckedChange = { checked ->
                                onUpdateSettings(null, checked, null, null, null, null)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = MemoraOcean),
                            modifier = Modifier.testTag("settings_discoverable_switch")
                        )
                    }
                }
            }

            // Notifications
            item {
                GlassCard(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MemoraOcean)
                        Spacer(Modifier.width(8.dp))
                        Text(s.notifSettingsTitle, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        label = s.notifLikesToggle,
                        checked = currentUser.notifyLikes,
                        onCheckedChange = { onUpdateSettings(null, null, it, null, null, null) }
                    )
                    SettingSwitchRow(
                        label = s.notifCommentsToggle,
                        checked = currentUser.notifyComments,
                        onCheckedChange = { onUpdateSettings(null, null, null, it, null, null) }
                    )
                    SettingSwitchRow(
                        label = s.notifFriendsToggle,
                        checked = currentUser.notifyFriends,
                        onCheckedChange = { onUpdateSettings(null, null, null, null, it, null) }
                    )
                    SettingSwitchRow(
                        label = s.notifMessagesToggle,
                        checked = currentUser.notifyMessages,
                        onCheckedChange = { onUpdateSettings(null, null, null, null, null, it) }
                    )
                }
            }

            // Blocked Users
            item {
                GlassCard(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = MemoraOcean)
                        Spacer(Modifier.width(8.dp))
                        Text(s.blockedUsersTitle, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (currentUser.blockedUids.isEmpty()) {
                        Text(
                            text = s.noBlockedUsers,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    } else {
                        currentUser.blockedUids.forEach { blockedUid ->
                            val prof = profileByUid[blockedUid]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = prof?.let { "${it.displayName} (@${it.username})" } ?: blockedUid,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                                TextButton(onClick = { onUnblockUser(blockedUid) }) {
                                    Text(s.unblockUser, color = MemoraOcean)
                                }
                            }
                        }
                    }
                }
            }

            // Account Actions
            item {
                GlassCard(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Text(s.accountSection, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("@${currentUser.username}")
                            if (!googleEmail.isNullOrBlank()) {
                                append(" • $googleEmail")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    GlassButton(
                        text = s.logOut,
                        onClick = onLogOut,
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        isPrimary = false,
                        modifier = Modifier.fillMaxWidth().testTag("settings_logout_button")
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("settings_delete_account_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MemoraDanger)
                        Spacer(Modifier.width(6.dp))
                        Text(s.deleteAccount, color = MemoraDanger)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        GlassModal(onDismiss = { showDeleteConfirm = false }) {
            Text(s.deleteAccount, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.deleteAccountConfirm, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = s.cancel,
                    onClick = { showDeleteConfirm = false },
                    isPrimary = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    isLoading = isBusy,
                    modifier = Modifier.weight(1f).testTag("confirm_delete_account_button")
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalMemoraColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MemoraOcean)
        )
    }
}
