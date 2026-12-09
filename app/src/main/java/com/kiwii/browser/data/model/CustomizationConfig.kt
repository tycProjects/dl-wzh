package com.kiwii.browser.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ToolbarPosition { TOP, BOTTOM, FLOATING_PILL }

@Serializable
enum class OmniboxStyle { PILL, SQUIRCLE, SHARP, GLASS_OUTLINE }

@Serializable
enum class TabLayoutMode { GRID, LIST, STACK }

@Serializable
enum class IconPackStyle { ROUNDED, OUTLINED, SHARP, FILLED }

@Serializable
enum class FontStyleOption { SYSTEM_SANS, EXPRESSIVE_SERIF, MONOSPACE, ROUNDED_DISPLAY }

@Serializable
enum class ToolbarActionButton {
    BACK,
    FORWARD,
    HOME,
    REFRESH,
    TABS,
    EXTENSIONS,
    ADBLOCK_SHIELD,
    BOOKMARK,
    READER_MODE,
    SHARE,
    ACCOUNT,
    CUSTOMIZE_STUDIO
}

@Serializable
data class CustomizationConfig(
    // Colors & Material 3 Expressive Palette
    val useDynamicColor: Boolean = true,
    val darkThemeOverride: Boolean? = null,
    val amoledPureBlack: Boolean = false,
    val seedColorHex: Long = 0xFF64B536,
    val customToolbarColorHex: Long? = null,
    val customOmniboxColorHex: Long? = null,
    val customAccentColorHex: Long? = null,
    val customBackgroundHex: Long? = null,

    // Pixel-level Geometry & Typography
    val cornerRadiusDp: Float = 24f,
    val toolbarElevationDp: Float = 6f,
    val borderStrokeDp: Float = 1f,
    val uiDensityScale: Float = 1.0f,
    val fontStyle: FontStyleOption = FontStyleOption.SYSTEM_SANS,
    val expressiveMotionEnabled: Boolean = true,

    // Layout & Component Placement
    val toolbarPosition: ToolbarPosition = ToolbarPosition.BOTTOM,
    val omniboxStyle: OmniboxStyle = OmniboxStyle.PILL,
    val tabLayoutMode: TabLayoutMode = TabLayoutMode.GRID,
    val showTabStripOnTop: Boolean = false,
    val compactMode: Boolean = false,

    // Icons & Visible Components
    val iconPackStyle: IconPackStyle = IconPackStyle.ROUNDED,
    val visibleToolbarButtons: List<ToolbarActionButton> = listOf(
        ToolbarActionButton.BACK,
        ToolbarActionButton.FORWARD,
        ToolbarActionButton.HOME,
        ToolbarActionButton.TABS,
        ToolbarActionButton.EXTENSIONS,
        ToolbarActionButton.CUSTOMIZE_STUDIO
    ),
    val showSearchEngineChipInOmnibox: Boolean = true,
    val showShieldBadgeInOmnibox: Boolean = true,
    val showAccountAvatarInOmnibox: Boolean = true,
    val showProgressIndicator: Boolean = true,

    // New Tab Page Customization
    val showNtpGreeting: Boolean = true,
    val showNtpSearchBar: Boolean = true,
    val showNtpSpeedDial: Boolean = true,
    val showNtpQuickExtensions: Boolean = true,
    val ntpColumns: Int = 4,

    // Gestures
    val swipeOmniboxToSwitchTabs: Boolean = true,
    val pullToRefreshEnabled: Boolean = true
) {
    companion object {
        fun presetKiWiiFresh() = CustomizationConfig(
            useDynamicColor = false,
            seedColorHex = 0xFF64B536,
            cornerRadiusDp = 26f,
            toolbarPosition = ToolbarPosition.BOTTOM,
            omniboxStyle = OmniboxStyle.PILL,
            iconPackStyle = IconPackStyle.ROUNDED
        )

        fun presetExpressiveBerry() = CustomizationConfig(
            useDynamicColor = false,
            seedColorHex = 0xFFD81B60,
            cornerRadiusDp = 28f,
            toolbarPosition = ToolbarPosition.FLOATING_PILL,
            omniboxStyle = OmniboxStyle.SQUIRCLE,
            fontStyle = FontStyleOption.ROUNDED_DISPLAY,
            iconPackStyle = IconPackStyle.FILLED
        )

        fun presetMidnightAmoled() = CustomizationConfig(
            useDynamicColor = false,
            darkThemeOverride = true,
            amoledPureBlack = true,
            seedColorHex = 0xFF00E5FF,
            cornerRadiusDp = 18f,
            borderStrokeDp = 1.5f,
            toolbarPosition = ToolbarPosition.BOTTOM,
            omniboxStyle = OmniboxStyle.GLASS_OUTLINE,
            iconPackStyle = IconPackStyle.OUTLINED
        )

        fun presetRetroSharp() = CustomizationConfig(
            useDynamicColor = false,
            seedColorHex = 0xFFFF8F00,
            cornerRadiusDp = 2f,
            borderStrokeDp = 2f,
            toolbarElevationDp = 0f,
            fontStyle = FontStyleOption.MONOSPACE,
            toolbarPosition = ToolbarPosition.TOP,
            omniboxStyle = OmniboxStyle.SHARP,
            iconPackStyle = IconPackStyle.SHARP
        )
    }
}
