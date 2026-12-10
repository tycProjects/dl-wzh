package com.jm2k.ultimate.v21.catalog

import com.jm2k.ultimate.v21.model.BinaryPatchRule
import com.jm2k.ultimate.v21.model.FeatureCategory

data class FeatureBlueprint(
    val id: String,
    val name: String,
    val category: FeatureCategory,
    val description: String,
    val howItWorks: String,
    val stringIndicators: List<String>,
    val symbolIndicators: List<String>,
    val dependencyIndicators: List<String>,
    val potentialHiddenHint: String,
    val defaultLimitations: String,
    val patchRule: BinaryPatchRule? = null
)

object FeatureCatalog {
    val allBlueprints: List<FeatureBlueprint> = listOf(
        FeatureBlueprint(
            id = "graphics_render_pipeline",
            name = "Graphics Rendering & Frame Pacing Pipeline",
            category = FeatureCategory.GRAPHICS,
            description = "Controls shader passes, render target resolution scaling, and surface swap cadence in the native engine.",
            howItWorks = "Binds native rendering calls to Android graphics/EGL surfaces and frame timing callbacks.",
            stringIndicators = listOf("eglSwapBuffers", "vkQueuePresent", "RenderTarget", "Shader", "FrameRate", "VSync"),
            symbolIndicators = listOf("eglSwapBuffers", "glDrawElements", "vkCreateDevice"),
            dependencyIndicators = listOf("libEGL.so", "libGLESv2.so", "libvulkan.so"),
            potentialHiddenHint = "Inactive or debug-gated render flags may be referenced alongside swap/surface strings.",
            defaultLimitations = "Direct binary patching of render loops without verified offset/instruction mapping risks crashes or black frames."
        ),
        FeatureBlueprint(
            id = "player_customization",
            name = "Player Appearance & Gear Customization",
            category = FeatureCategory.PLAYER_CUSTOMIZATION,
            description = "Manages player body proportions, accessories, shoes, tattoos, and visual appearance presets.",
            howItWorks = "Maps player customization identifiers and asset slots to character mesh/texture tables.",
            stringIndicators = listOf("PlayerCustom", "Accessory", "Tattoo", "Shoe", "Appearance", "Hair"),
            symbolIndicators = listOf("PlayerCustom", "Appearance"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Unreferenced customization keys or locked preset IDs can indicate hidden/unused variants.",
            defaultLimitations = "Modifying customization structures requires matching asset tables and exact struct offsets."
        ),
        FeatureBlueprint(
            id = "player_attributes",
            name = "Player Ratings & Attribute Scaling",
            category = FeatureCategory.PLAYER_ATTRIBUTES,
            description = "Handles core skill ratings, badges, and attribute calculations used during game simulation.",
            howItWorks = "Reads player attribute fields and applies scaling formulas during matchups and progression.",
            stringIndicators = listOf("Attribute", "Badge", "Rating", "OVR", "Overall", "Tendency"),
            symbolIndicators = listOf("Attribute", "Rating", "Tendency"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Internal rating clamp/cap strings may point to hidden evaluation bounds.",
            defaultLimitations = "Attribute values may be validated or overwritten by roster/save data at runtime."
        ),
        FeatureBlueprint(
            id = "animations_system",
            name = "Motion & Animation Blending System",
            category = FeatureCategory.ANIMATIONS,
            description = "Selects, blends, and transitions dribble, shot, pass, and defensive motion clips.",
            howItWorks = "Evaluates motion state machines and blends skeletal animation channels per tick.",
            stringIndicators = listOf("Animation", "Anim", "Motion", "Dribble", "JumpShot", "Blend"),
            symbolIndicators = listOf("Anim", "Motion"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Unused animation state names can indicate unlinked or legacy motion clips.",
            defaultLimitations = "Altering animation state logic without verified machine tables can desync physics."
        ),
        FeatureBlueprint(
            id = "gameplay_mechanics",
            name = "On-Court Gameplay & Physics Rules",
            category = FeatureCategory.GAMEPLAY,
            description = "Governs shot contest, collision response, stamina drain, and possession state transitions.",
            howItWorks = "Executes per-frame simulation rules across court entities, ball physics, and game clock states.",
            stringIndicators = listOf("Gameplay", "ShotContest", "Stamina", "Collision", "Possession", "Sliders"),
            symbolIndicators = listOf("Gameplay", "Stamina"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Hidden slider or debug gameplay tokens may appear in unreferenced string tables.",
            defaultLimitations = "Gameplay constants are often obfuscated or inlined in stripped ARM64 machine code."
        ),
        FeatureBlueprint(
            id = "game_settings",
            name = "Game Settings & Difficulty Configuration",
            category = FeatureCategory.GAME_SETTINGS,
            description = "Stores and applies user preferences such as difficulty level, quarter length, and rulesets.",
            howItWorks = "Persists and loads configuration flags into active session parameters.",
            stringIndicators = listOf("Difficulty", "QuarterLength", "GameSettings", "Settings", "RuleSet"),
            symbolIndicators = listOf("Settings", "Difficulty"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Unused setting keys may reveal hidden toggles not exposed in menus.",
            defaultLimitations = "Settings keys may be hashed or bound to external save/profile schemas."
        ),
        FeatureBlueprint(
            id = "camera_system",
            name = "Court Camera & View Angles",
            category = FeatureCategory.CAMERA,
            description = "Controls camera tracking, zoom, height, angle presets, and dynamic focus transitions.",
            howItWorks = "Computes camera transform matrices from target coordinates and active view profile parameters.",
            stringIndicators = listOf("Camera", "Broadcast", "Nosebleed", "Zoom", "CameraAngle"),
            symbolIndicators = listOf("Camera"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Additional camera profile names may exist beyond standard menu choices.",
            defaultLimitations = "Camera bounds enforcement can clamp extreme angle/zoom edits."
        ),
        FeatureBlueprint(
            id = "scoreboard_ui",
            name = "In-Game Scoreboard & Broadcast Overlay",
            category = FeatureCategory.SCOREBOARD,
            description = "Displays score, shot clock, timeouts, fouls, and quarter/period indicators during play.",
            howItWorks = "Pushes live game-state telemetry into HUD/scoreboard layout elements.",
            stringIndicators = listOf("Scoreboard", "ShotClock", "Timeout", "Quarter", "BoxScore"),
            symbolIndicators = listOf("Scoreboard", "ShotClock"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Legacy or alternate broadcast overlay strings may appear in unused UI strings.",
            defaultLimitations = "Visual layout assets often reside outside the .so binary in UI/data packages."
        ),
        FeatureBlueprint(
            id = "shot_meter",
            name = "Shot Meter & Release Timing Feedback",
            category = FeatureCategory.SHOT_METER,
            description = "Tracks shot release timing windows, meter fill state, and visual/haptic feedback cues.",
            howItWorks = "Samples release input timing against shot window thresholds and updates meter state.",
            stringIndicators = listOf("ShotMeter", "ReleaseTiming", "ShotFeedback", "Meter"),
            symbolIndicators = listOf("ShotMeter", "ReleaseTiming"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Alternative meter mode identifiers may appear alongside timing strings.",
            defaultLimitations = "Shot timing validation is tightly coupled to gameplay simulation state."
        ),
        FeatureBlueprint(
            id = "audio_engine",
            name = "Audio Mixer, Crowd & Sound Effects",
            category = FeatureCategory.AUDIO,
            description = "Manages sound channels, arena crowd audio, commentary/SFX triggers, and volume routing.",
            howItWorks = "Routes audio buffers and event triggers through native audio/OpenSL/AAudio/FMOD layers.",
            stringIndicators = listOf("Audio", "Sound", "Crowd", "Volume", "OpenSL", "AAudio"),
            symbolIndicators = listOf("Audio", "Sound"),
            dependencyIndicators = listOf("libOpenSLES.so", "libaaudio.so"),
            potentialHiddenHint = "Unreferenced sound cue names may point to unused or alternate audio hooks.",
            defaultLimitations = "Audio bank assets are typically stored in external audio archives rather than code."
        ),
        FeatureBlueprint(
            id = "ui_and_menu",
            name = "User Interface & Menu Navigation",
            category = FeatureCategory.UI_AND_MENU,
            description = "Handles screen transitions, menu states, modal dialogs, and touch/controller input routing.",
            howItWorks = "Dispatches UI navigation events and binds screen controllers to game states.",
            stringIndicators = listOf("Menu", "Screen", "Dialog", "Navigation", "Button"),
            symbolIndicators = listOf("Menu", "Screen"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Debug or unused screen identifiers can appear in string tables.",
            defaultLimitations = "Menu flow depends on matching view definitions and state guards."
        ),
        FeatureBlueprint(
            id = "roster_system",
            name = "Roster, Lineups & Team Management",
            category = FeatureCategory.ROSTER,
            description = "Loads team rosters, starting lineups, contracts, and depth charts.",
            howItWorks = "Parses team/player records and populates active roster slots for modes and exhibitions.",
            stringIndicators = listOf("Roster", "Lineup", "DepthChart", "TeamInfo", "FreeAgent"),
            symbolIndicators = listOf("Roster", "Lineup"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Extra roster slot or mode identifiers may exist in unreferenced strings.",
            defaultLimitations = "Roster changes without schema alignment can fail validation or crash mode loading."
        ),
        FeatureBlueprint(
            id = "performance_scaling",
            name = "Performance, Threading & Memory Scaling",
            category = FeatureCategory.PERFORMANCE,
            description = "Manages worker threads, memory pools, cache budgets, and frame pacing across devices.",
            howItWorks = "Coordinates thread scheduling, memory allocation pools, and frame-time budgets.",
            stringIndicators = listOf("Thread", "Worker", "MemoryPool", "Cache", "FPS", "FrameTime"),
            symbolIndicators = listOf("Thread", "MemoryPool"),
            dependencyIndicators = emptyList(),
            potentialHiddenHint = "Internal frame-cap or thread-count tokens may hint at configurable performance paths.",
            defaultLimitations = "No arbitrary 141 MB file limit exists here; actual runtime scaling requires verified engine hooks."
        )
    )
}
