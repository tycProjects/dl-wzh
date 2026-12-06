package com.example.ui.screens

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.state.HubStreamState
import com.example.ui.state.HubTab
import com.example.ui.state.PrimeHubViewModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline
import kotlinx.coroutines.delay

private data class NavDestinationItem(
  val tab: HubTab,
  val labelRes: Int,
  val icon: ImageVector,
  val testTag: String,
)

private val hubNavItems =
  listOf(
    NavDestinationItem(HubTab.CHATS, R.string.nav_chats, Icons.Rounded.ChatBubble, "nav_chats"),
    NavDestinationItem(HubTab.REELS, R.string.nav_reels, Icons.Rounded.PlayCircle, "nav_reels"),
    NavDestinationItem(HubTab.QR, R.string.nav_qr, Icons.Rounded.QrCode2, "nav_qr"),
    NavDestinationItem(HubTab.FAMILY, R.string.nav_family, Icons.Rounded.FamilyRestroom, "nav_family"),
    NavDestinationItem(HubTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, "nav_settings"),
  )

@Composable
fun PrimeHubScaffold(
  viewModel: PrimeHubViewModel,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val activeChatId by viewModel.activeChatId.collectAsStateWithLifecycle()
  val showHiddenChats by viewModel.showHiddenChats.collectAsStateWithLifecycle()
  val showPrivacyScreen by viewModel.showPrivacyScreen.collectAsStateWithLifecycle()
  val privacyPrefs by viewModel.privacyPrefs.collectAsStateWithLifecycle()
  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
  val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
  val smartReplies by viewModel.smartReplies.collectAsStateWithLifecycle()
  val smartRepliesLoading by viewModel.smartRepliesLoading.collectAsStateWithLifecycle()
  val aiError by viewModel.aiFeedbackError.collectAsStateWithLifecycle()
  val translatingMessageId by viewModel.translatingMessageId.collectAsStateWithLifecycle()
  val languageCloneState by viewModel.languageCloneState.collectAsStateWithLifecycle()
  val callSummaryState by viewModel.callSummaryState.collectAsStateWithLifecycle()
  val photoStoryState by viewModel.photoStoryState.collectAsStateWithLifecycle()
  val kharchaState by viewModel.kharchaState.collectAsStateWithLifecycle()
  val calendarState by viewModel.calendarState.collectAsStateWithLifecycle()
  val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
  val activeReelCommentsTarget by viewModel.activeReelIdForComments.collectAsStateWithLifecycle()
  val reelCommentsState by viewModel.reelCommentsState.collectAsStateWithLifecycle()
  val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
  val sosAlertsState by viewModel.sosAlertsState.collectAsStateWithLifecycle()
  val currentCoordinates by viewModel.currentCoordinates.collectAsStateWithLifecycle()
  val isLiveLocationSharing by viewModel.isLiveLocationSharing.collectAsStateWithLifecycle()
  val bannerMessage by viewModel.actionStatusBanner.collectAsStateWithLifecycle()

  LaunchedEffect(bannerMessage) {
    if (bannerMessage != null) {
      delay(3400)
      viewModel.clearBanner()
    }
  }

  val profile = (profileState as? HubStreamState.Success)?.data
  val chats = (chatsState as? HubStreamState.Success)?.data.orEmpty()
  val activeChat = chats.firstOrNull { it.id == activeChatId }

  val showMainChrome = activeChat == null && !showPrivacyScreen

  BoxWithConstraints(modifier = modifier.fillMaxSize().background(ObsidianBlack)) {
    val useNavigationRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useNavigationRail && showMainChrome) {
        NavigationRail(
          containerColor = DeepOnyx,
          contentColor = PureGold,
          modifier = Modifier.fillMaxHeight().statusBarsPadding(),
        ) {
          hubNavItems.forEach { item ->
            val selected = selectedTab == item.tab
            NavigationRailItem(
              selected = selected,
              onClick = { viewModel.selectTab(item.tab) },
              icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
              label = { Text(stringResource(item.labelRes)) },
              colors =
                NavigationRailItemDefaults.colors(
                  selectedIconColor = ObsidianBlack,
                  selectedTextColor = PureGold,
                  indicatorColor = PureGold,
                  unselectedIconColor = MutedGold,
                  unselectedTextColor = MutedGold,
                ),
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
          if (!useNavigationRail && showMainChrome) {
            NavigationBar(
              containerColor = DeepOnyx,
              tonalElevation = 0.dp,
            ) {
              hubNavItems.forEach { item ->
                val selected = selectedTab == item.tab
                NavigationBarItem(
                  selected = selected,
                  onClick = { viewModel.selectTab(item.tab) },
                  icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                  label = {
                    Text(
                      text = stringResource(item.labelRes),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                    )
                  },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = ObsidianBlack,
                      selectedTextColor = PureGold,
                      indicatorColor = PureGold,
                      unselectedIconColor = MutedGold,
                      unselectedTextColor = MutedGold,
                    ),
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(ObsidianBlack)
              .statusBarsPadding()
              .padding(innerPadding),
        ) {
          when {
            activeChat != null -> {
              ChatDetailScreen(
                chat = activeChat,
                messagesState = activeMessagesState,
                privacyPrefs = privacyPrefs,
                smartReplies = smartReplies,
                smartRepliesLoading = smartRepliesLoading,
                aiFeedbackError = aiError,
                translatingMessageId = translatingMessageId,
                languageCloneState = languageCloneState,
                callSummaryState = callSummaryState,
                photoStoryState = photoStoryState,
                onBack = viewModel::closeChat,
                onSendMessage = { text, type, voiceProfile, mediaCaption, destructSeconds ->
                  viewModel.sendChatMessage(
                    chatId = activeChat.id,
                    text = text,
                    messageType = type,
                    voiceProfile = voiceProfile,
                    mediaCaption = mediaCaption,
                    destructSeconds = destructSeconds,
                  )
                },
                onToggleSecretMode = { viewModel.toggleSecretMode(activeChat) },
                onToggleHiddenChat = { viewModel.toggleHiddenChat(activeChat) },
                onThemeSelected = { themeId -> viewModel.updateChatTheme(activeChat.id, themeId) },
                onFetchSmartReplies = { msgs ->
                  viewModel.fetchSmartReplies(activeChat.contactName, msgs)
                },
                onTranslateMessage = { msg, target ->
                  viewModel.translateMessage(activeChat.id, msg, target)
                },
                onMarkPhotoDestroyed = { msgId ->
                  viewModel.markSelfDestructPhotoDestroyed(activeChat.id, msgId)
                },
                onRunLanguageClone = viewModel::runLanguageClone,
                onResetLanguageClone = viewModel::resetLanguageClone,
                onSummarizeCall = { transcript ->
                  viewModel.summarizeCallRecording(activeChat.id, transcript)
                },
                onResetCallSummary = viewModel::resetCallSummary,
                onGeneratePhotoToVideo = { bmp, hint ->
                  viewModel.generatePhotoToVideo(activeChat.id, bmp, hint)
                },
                onResetPhotoStory = viewModel::resetPhotoStory,
              )
            }

            selectedTab == HubTab.CHATS -> {
              ChatListScreen(
                chatsState = chatsState,
                statusesState = statusesState,
                privacyPrefs = privacyPrefs,
                showHiddenChats = showHiddenChats,
                onToggleHiddenChats = viewModel::setShowHiddenChats,
                onOpenChat = viewModel::openChat,
                onCreateGroup = viewModel::createFamilyGroupChat,
                onAddStatusWithMusic = viewModel::addStatusWithMusic,
              )
            }

            selectedTab == HubTab.REELS -> {
              ReelsScreen(
                reelsState = reelsState,
                activeReelIdForComments = activeReelCommentsTarget,
                reelCommentsState = reelCommentsState,
                onToggleLike = viewModel::toggleReelLike,
                onOpenComments = viewModel::setReelCommentsTarget,
                onAddComment = viewModel::addReelComment,
              )
            }

            selectedTab == HubTab.QR -> {
              QrCodeScreen(
                displayName = profile?.displayName ?: "Royal Member",
                phoneNumber = profile?.phoneNumber.orEmpty(),
                onConnectQrContact = viewModel::connectQrContact,
              )
            }

            selectedTab == HubTab.FAMILY -> {
              FamilyDashboardScreen(
                currentCoordinates = currentCoordinates,
                isLiveLocationSharing = isLiveLocationSharing,
                prayerAlertsEnabled = privacyPrefs.prayerAlertsEnabled,
                kharchaState = kharchaState,
                calendarState = calendarState,
                sosAlertsState = sosAlertsState,
                onUpdateLocation = viewModel::updateLiveLocation,
                onTriggerSos = viewModel::triggerSosEmergency,
                onTogglePrayerAlerts = viewModel::setPrayerAlerts,
                onAddKharcha = viewModel::addKharcha,
                onDeleteKharcha = viewModel::deleteKharcha,
                onAddCalendarEvent = viewModel::addCalendarEvent,
                onDeleteCalendarEvent = viewModel::deleteCalendarEvent,
              )
            }

            selectedTab == HubTab.SETTINGS && showPrivacyScreen -> {
              PrivacyScreen(
                privacyPrefs = privacyPrefs,
                onSetFaceLock = viewModel::setFaceLock,
                onSetFingerprintLock = viewModel::setFingerprintLock,
                onSetHideChatsVault = viewModel::setHideChatsVault,
                onSetSelfDestructTimer = viewModel::setSelfDestructTimer,
                onSetGhostMode = viewModel::setGhostMode,
                onSetScreenshotBlock = viewModel::setScreenshotBlock,
                onSetAppLock = viewModel::setAppLock,
                onBack = { viewModel.openPrivacyScreen(false) },
              )
            }

            else -> {
              SettingsScreen(
                profile = profile,
                privacyPrefs = privacyPrefs,
                calendarState = calendarState,
                onOpenPrivacyScreen = { viewModel.openPrivacyScreen(true) },
                onSelectTheme = { themeId -> viewModel.updateChatTheme(null, themeId) },
                onUpdateAutoReply = viewModel::updateAutoReply,
                onAddBirthdayReminder = { title, date, notes ->
                  viewModel.addCalendarEvent(title, date, "BIRTHDAY", notes)
                },
                onTriggerCloudBackup = viewModel::triggerCloudBackup,
                onSignOut = onSignOut,
              )
            }
          }

          androidx.compose.animation.AnimatedVisibility(
            visible = !bannerMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp, start = 20.dp, end = 20.dp),
          ) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(CharcoalSurface)
                  .border(1.dp, PureGold, RoundedCornerShape(50))
                  .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
              Text(
                text = bannerMessage.orEmpty(),
                style = MaterialTheme.typography.labelLarge.copy(color = IvoryText),
              )
            }
          }
        }
      }
    }
  }
}
