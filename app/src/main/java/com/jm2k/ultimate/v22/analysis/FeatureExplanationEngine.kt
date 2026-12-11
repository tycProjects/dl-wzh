package com.jm2k.ultimate.v22.analysis

import com.jm2k.ultimate.v22.model.*

private data class DomainRule(
    val domain: FeatureDomain,
    val title: String,
    val description: String,
    val howItWorks: String,
    val keywords: List<String>,
    val deps: List<String>,
    val hiddenHint: String
)

class FeatureExplanationEngine {

    private val rules: List<DomainRule> = listOf(
        DomainRule(
            domain = FeatureDomain.GRAPHICS,
            title = "GRAPHICS",
            description = "Graphics pipeline and display surface configuration identified from library evidence.",
            howItWorks = "Established when native rendering/display symbols, graphics library dependencies, or graphics strings appear in the binary.",
            keywords = listOf("eglSwapBuffers", "vkCreateInstance", "Graphics", "Display", "Surface"),
            deps = listOf("libEGL.so", "libvulkan.so"),
            hiddenHint = "Unreferenced display/graphics flags in string tables may indicate inactive or debug-only graphics paths."
        ),
        DomainRule(
            domain = FeatureDomain.RENDERING,
            title = "RENDERING",
            description = "Shader, draw-call, and render-pass execution identified from library evidence.",
            howItWorks = "Binds scene geometry, shaders, and render targets to GPU commands when rendering symbols or strings are present.",
            keywords = listOf("glDrawElements", "Shader", "RenderPass", "FrameBuffer", "RenderTarget"),
            deps = listOf("libGLESv2.so"),
            hiddenHint = "Unused pass or shader names can hint at alternate or disabled rendering stages."
        ),
        DomainRule(
            domain = FeatureDomain.GAMEPLAY,
            title = "GAMEPLAY",
            description = "Core on-court simulation, shot/ball physics, and rule-state logic identified in the library.",
            howItWorks = "Evaluates simulation ticks, contest/physics parameters, and game rules when corresponding symbols or strings exist.",
            keywords = listOf("Gameplay", "ShotContest", "Stamina", "Possession", "Sliders"),
            deps = emptyList(),
            hiddenHint = "Hidden slider or rule tokens in unreferenced strings may point to unexposed simulation options."
        ),
        DomainRule(
            domain = FeatureDomain.PLAYER_SYSTEM,
            title = "PLAYER SYSTEM",
            description = "Player entity data structures, ratings, and lifecycle logic identified in the library.",
            howItWorks = "Tracks player records, attributes, and active on-court roles when matching evidence is present.",
            keywords = listOf("Player", "Attribute", "Rating", "Tendency", "Badge"),
            deps = emptyList(),
            hiddenHint = "Unreferenced player state identifiers may indicate legacy or hidden player system hooks."
        ),
        DomainRule(
            domain = FeatureDomain.PLAYER_CUSTOMIZATION,
            title = "PLAYER CUSTOMIZATION",
            description = "Player appearance, gear, accessories, and customization slots identified from library evidence.",
            howItWorks = "Maps customization selections and visual slots to character appearance parameters when evidenced.",
            keywords = listOf("PlayerCustom", "Accessory", "Tattoo", "Shoe", "Appearance"),
            deps = emptyList(),
            hiddenHint = "Unused appearance or slot names can indicate locked or unlinked customization items."
        ),
        DomainRule(
            domain = FeatureDomain.ANIMATION,
            title = "ANIMATION",
            description = "Motion clip selection, state transitions, and skeletal blending identified in the library.",
            howItWorks = "Selects and blends motion sequences according to entity state and timing when animation evidence is present.",
            keywords = listOf("Animation", "Anim", "Motion", "Dribble", "JumpShot"),
            deps = emptyList(),
            hiddenHint = "Unreferenced animation state names may point to unused or hidden motion transitions."
        ),
        DomainRule(
            domain = FeatureDomain.CAMERA,
            title = "CAMERA",
            description = "Court camera angles, zoom, and tracking behavior identified from library evidence.",
            howItWorks = "Computes camera framing and transforms from target position and camera mode parameters when evidenced.",
            keywords = listOf("Camera", "Broadcast", "Nosebleed", "CameraAngle", "Zoom"),
            deps = emptyList(),
            hiddenHint = "Additional camera angle strings may exist beyond standard menu presets."
        ),
        DomainRule(
            domain = FeatureDomain.SCOREBOARD,
            title = "SCOREBOARD",
            description = "Scoreboard-related functionality identified from library evidence.",
            howItWorks = "Updates score, period, shot-clock, and box-score state when scoreboard evidence is present in the binary.",
            keywords = listOf("Scoreboard", "ShotClock", "BoxScore", "Timeout", "Quarter"),
            deps = emptyList(),
            hiddenHint = "Unused scoreboard or broadcast strings may indicate alternate or hidden overlay states."
        ),
        DomainRule(
            domain = FeatureDomain.SHOT_METER,
            title = "SHOT METER",
            description = "Shot timing and meter feedback functionality identified from library evidence.",
            howItWorks = "Evaluates shot release timing and meter state when shot-meter strings or symbols are detected.",
            keywords = listOf("ShotMeter", "ReleaseTiming", "ShotFeedback", "Meter"),
            deps = emptyList(),
            hiddenHint = "Unreferenced meter timing tokens may indicate hidden or debug timing modes."
        ),
        DomainRule(
            domain = FeatureDomain.HUD,
            title = "HUD",
            description = "On-screen heads-up display indicators and live telemetry identified from library evidence.",
            howItWorks = "Renders live status indicators and gameplay cues over the active view when HUD evidence is present.",
            keywords = listOf("HUD", "Hud", "Overlay", "Indicator", "StaminaBar"),
            deps = emptyList(),
            hiddenHint = "Hidden HUD element names can appear alongside active overlay strings."
        ),
        DomainRule(
            domain = FeatureDomain.MENU_SYSTEM,
            title = "MENU SYSTEM",
            description = "Menu screens, navigation flow, and UI controls identified from library evidence.",
            howItWorks = "Manages screen states, menus, and user navigation actions when menu evidence is detected.",
            keywords = listOf("Menu", "Screen", "Navigation", "Dialog", "Button"),
            deps = emptyList(),
            hiddenHint = "Unreferenced screen or menu identifiers may point to hidden or unused menus."
        ),
        DomainRule(
            domain = FeatureDomain.AUDIO,
            title = "AUDIO",
            description = "Sound effects, crowd audio, and native audio output identified from library evidence.",
            howItWorks = "Routes audio streams and sound triggers through native audio APIs when audio evidence or dependencies exist.",
            keywords = listOf("Audio", "Sound", "Crowd", "Volume", "OpenSL", "AAudio"),
            deps = listOf("libOpenSLES.so", "libaaudio.so"),
            hiddenHint = "Unused sound event names may indicate unreferenced audio cues."
        ),
        DomainRule(
            domain = FeatureDomain.ROSTER,
            title = "ROSTER",
            description = "Team rosters, lineups, and player assignment data identified from library evidence.",
            howItWorks = "Loads and organizes team lineups and roster entries when roster evidence is present.",
            keywords = listOf("Roster", "Lineup", "DepthChart", "TeamInfo", "FreeAgent"),
            deps = emptyList(),
            hiddenHint = "Extra roster or lineup identifiers may exist in unreferenced strings."
        ),
        DomainRule(
            domain = FeatureDomain.PERFORMANCE,
            title = "PERFORMANCE",
            description = "Threading, memory management, and frame-pacing behavior identified from library evidence.",
            howItWorks = "Manages execution threads, memory pools, and timing budgets when performance evidence is present.",
            keywords = listOf("Thread", "Worker", "MemoryPool", "FrameTime", "FPS"),
            deps = emptyList(),
            hiddenHint = "Internal thread or pool tokens may hint at configurable execution paths."
        )
    )

    fun detectAndExplain(report: ElfLibraryReport): List<DiscoveredGameFeature> {
        if (!report.isValidElf) {
            return rules.map { r ->
                DiscoveredGameFeature(
                    id = r.domain.name.lowercase(),
                    name = r.title,
                    domain = r.domain,
                    description = r.description,
                    howItWorks = "Cannot establish behavior because the imported file is not a valid ELF library.",
                    evidence = emptyList(),
                    relatedFunctions = emptyList(),
                    dependencies = r.deps,
                    availability = FeatureAvailability.UNKNOWN,
                    compatibility = "Incompatible: invalid ELF structure.",
                    verificationStatus = "Unverified (invalid ELF)",
                    hiddenEvidenceNote = null
                )
            }
        }

        val symNames = report.symbols.map { it.name }
        val neededLower = report.neededLibraries.map { it.lowercase() }.toSet()

        return rules.map { rule ->
            val matchedStrings = rule.keywords.filter { kw ->
                report.stringTableEntries.any { s -> s.contains(kw, ignoreCase = true) }
            }
            val matchedFuncs = symNames.filter { sym ->
                rule.keywords.any { kw -> sym.contains(kw, ignoreCase = true) }
            }.distinct().take(10)
            val matchedDeps = rule.deps.filter { d -> neededLower.contains(d.lowercase()) }

            val ev = ArrayList<String>()
            if (matchedStrings.isNotEmpty()) ev.add("Strings: ${matchedStrings.joinToString(", ")}")
            if (matchedFuncs.isNotEmpty()) ev.add("Symbols/Functions: ${matchedFuncs.joinToString(", ")}")
            if (matchedDeps.isNotEmpty()) ev.add("Dependencies: ${matchedDeps.joinToString(", ")}")

            val hasEvidence = ev.isNotEmpty()
            val isArm64Elf64 = report.architecture == TargetArch.ARM64_V8A && report.elfClass == ElfClass.ELF64

            // V22 does not ship unverified/fake unlock transformations; features with evidence are DETECTED
            // (or UNSUPPORTED on non-ARM64/ELF32), and never falsely labeled AVAILABLE or UNLOCKED.
            val availability = when {
                !hasEvidence -> FeatureAvailability.UNKNOWN
                !isArm64Elf64 -> FeatureAvailability.UNSUPPORTED
                else -> FeatureAvailability.DETECTED
            }

            val compat = when {
                !hasEvidence -> "No evidence found in ${report.fileName}"
                !isArm64Elf64 -> "Architecture/class (${report.architecture.label}, ${report.elfClass.label}) differs from primary ARM64-v8a ELF64 target"
                else -> "Evidence observed on ARM64-v8a ELF64; no verified safe transformation shipped in V22"
            }

            val howItWorksText = if (hasEvidence) {
                rule.howItWorks
            } else {
                "Not established in this library because no matching symbols, strings, or dependencies were found."
            }

            val hiddenNote = if (hasEvidence && report.isStripped) {
                "Stripped binary: ${rule.hiddenHint}"
            } else null

            DiscoveredGameFeature(
                id = rule.domain.name.lowercase(),
                name = rule.title,
                domain = rule.domain,
                description = rule.description,
                howItWorks = howItWorksText,
                evidence = ev,
                relatedFunctions = matchedFuncs,
                dependencies = if (rule.deps.isEmpty()) listOf("None declared") else rule.deps,
                availability = availability,
                compatibility = compat,
                verificationStatus = "Evidence inspected only; no unlock/transformation executed",
                hiddenEvidenceNote = hiddenNote
            )
        }
    }
}
