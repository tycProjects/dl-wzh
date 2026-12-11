#!/usr/bin/env python3
"""Offline structural/regression checks for the current Android Island source package."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
errors: list[str] = []
checks = 0

def require(condition: bool, message: str) -> None:
    global checks
    checks += 1
    if not condition:
        errors.append(message)

def read(rel: str) -> str:
    path = ROOT / rel
    if not path.is_file():
        errors.append(f"Missing required file: {rel}")
        return ""
    return path.read_text(encoding="utf-8")

# Parse every XML resource, not only the manifest.
for xml_path in ROOT.rglob("*.xml"):
    try:
        ET.parse(xml_path)
        checks += 1
    except ET.ParseError as exc:
        errors.append(f"Malformed XML: {xml_path.relative_to(ROOT)}: {exc}")

manifest_path = ROOT / "app/src/main/AndroidManifest.xml"
manifest_text = read("app/src/main/AndroidManifest.xml")
require(r"\\n" not in manifest_text, "Manifest contains a literal \\n sequence")
try:
    manifest_root = ET.parse(manifest_path).getroot()
    app = manifest_root.find("application")
    require(app is not None, "Manifest has no application element")
    if app is not None:
        component_names = {
            node.attrib.get(ANDROID + "name", "")
            for tag in ("activity", "activity-alias", "service", "receiver", "provider")
            for node in app.findall(tag)
        }
        app_name = app.attrib.get(ANDROID + "name", "")
        require(app_name == ".IslandApplication", "Application class declaration is missing or unexpected")
        for component in (
            ".ui.MainActivity", ".service.IslandAccessibilityService",
            ".service.WhatsAppNotificationListener",
        ):
            require(component in component_names, f"Manifest component missing: {component}")
except ET.ParseError:
    pass

# Current project identity: version is sourced from the Gradle module and VERSION.txt.
build = read("app/build.gradle.kts")
version_name = re.search(r'versionName\s*=\s*"([^"]+)"', build)
version_code = re.search(r"versionCode\s*=\s*(\d+)", build)
version_file = read("VERSION.txt").strip()
require(bool(version_name and version_name.group(1) == version_file), "VERSION.txt and Gradle versionName do not match")
require(bool(version_code and int(version_code.group(1)) > 0), "Gradle versionCode is missing or invalid")
require('namespace = "com.faris.island"' in build, "Unexpected Android namespace")
require('applicationId = "com.faris.island"' in build, "Unexpected applicationId")
require("compileSdk = 35" in build and "targetSdk = 35" in build and "minSdk = 26" in build,
        "SDK levels differ from the current project baseline (min 26 / target+compile 35)")

# Accessibility is intentionally enabled for explicit screen-reading actions. Do not silently
# downgrade this capability: ScreenReader and the AI screen-analysis flow depend on it.
a11y = ET.parse(ROOT / "app/src/main/res/xml/accessibility_service_config.xml").getroot()
require(a11y.attrib.get(ANDROID + "canRetrieveWindowContent") == "true",
        "Accessibility window-content capability is required by the explicit screen-reading feature")
require(a11y.attrib.get(ANDROID + "canTakeScreenshot") == "true",
        "Accessibility screenshot capability is required by the explicit screen-analysis feature")

# Diagnostics uses a bounded in-memory tail (not the historical MAX_ENTRIES name).
diag = read("app/src/main/java/com/android/island/util/IslandDiagnostics.kt")
for token in ("RAM_TAIL", "exportText", "snapshot", "recordingEnabled", "setEnabled", "recordError"):
    require(token in diag, f"Diagnostic recorder missing {token}")
require("entries.size >= RAM_TAIL" in diag and "entries.removeFirst()" in diag,
        "Diagnostic in-memory tail is not bounded")

# The expanded WhatsApp surface must use the banner width selected by settings.
root_ui = read("app/src/main/java/com/android/island/island/IslandRoot.kt")
require("current is IslandActivity.WhatsApp -> waBannerW" in root_ui,
        "WhatsApp expanded panel is not tied to the WhatsApp banner width")

# Stage 9 observe-act regression: pending actions must run even if done=true.
policy = read("app/src/main/java/com/android/island/ai/AgentLoopPolicy.kt")
session = read("app/src/main/java/com/android/island/ai/AiSession.kt")
require("modelSaysDone && !hasActions" in policy, "done=true must not discard pending actions")
require("modelSaysDone = env.done" in session, "AiSession must pass the original done flag to loop policy")
require("shouldStopAfterActions(env.done, actions.isNotEmpty())" in session,
        "AI loop must observe action results before stopping")
loop_tests = read("app/src/test/java/com/android/island/ai/AgentLoopPolicyTest.kt")
for test_name in ("continuesUntilThirtySixStepLimit", "stopsAtThirtySixStepLimit",
                  "continuesUntilFiveMinuteTimeLimit", "stopsAtFiveMinuteTimeLimit"):
    require(test_name in loop_tests, f"Observe-act boundary test missing: {test_name}")

# Stage 9 news de-duplication and canonical URL regression guards.
web_search = read("app/src/main/java/com/android/island/ai/WebSearch.kt")
require("internal fun canonicalUrl" in web_search, "Canonical URL helper is missing")
require("seenTitles.add(titleKey)" in web_search and "seenUrls.add(urlKey)" in web_search,
        "News title/URL deduplication guards are missing")
require('startsWith("utm_")' in web_search and "fbclid" in web_search,
        "Common tracking query parameters are not stripped")

# Shell safety boundaries remain explicit and testable.
shell_policy = read("app/src/main/java/com/android/island/ai/ShellPolicy.kt")
for token in ("FATAL_COMMANDS", "CONFIRM_COMMANDS", "PROTECTED_ROOTS", "Risk.FATAL"):
    require(token in shell_policy, f"Shell policy guard missing {token}")

# Public API catalog and validation must be present; no assumption that catalog entries are free.
public_apis = read("app/src/main/java/com/android/island/ai/PublicApis.kt")
require("MAX_REDIRECTS" in public_apis and "MAX_BODY" in public_apis,
        "Public API response/redirect bounds are missing")
require("Hanya https yang diizinkan" in public_apis and "tidak tercantum dalam katalog" in public_apis,
        "Public API host/scheme allow-list validation is missing")
require((ROOT / "app/src/main/assets/public_apis.txt").is_file(), "Public API catalog asset is missing")

# Gradle wrapper metadata should point to the project's pinned distribution.
wrapper = read("gradle/wrapper/gradle-wrapper.properties")
require("gradle-8.9-bin.zip" in wrapper, "Gradle wrapper is not pinned to Gradle 8.9")

# Stage 68: the jelly overshoot reserve must stay a SINGLE shared formula so the window owner
# (service) and the renderer (IslandRoot) can never disagree and cut the jelly crest flat.
window_tuning = read("app/src/main/java/com/android/island/core/WindowTuning.kt")
for token in ("jellyOvershootFraction", "jellyRoomReserveDp", "drawWindowRequiredHeightDp"):
    require(token in window_tuning, f"Shared jelly-reserve helper missing: {token}")
root_ui = read("app/src/main/java/com/android/island/island/IslandRoot.kt")
require("drawWindowRequiredHeightDp(" in root_ui and "jellyPrMax" in root_ui,
        "IslandRoot must derive the jelly crest amplitude (jellyPrMax) from the shared window budget")
service_src = read("app/src/main/java/com/android/island/service/IslandAccessibilityService.kt")
require("drawWindowRequiredHeightDp(" in service_src,
        "IslandAccessibilityService must size the draw window through the shared budget")
require("coerceAtMost(120" not in root_ui,
        "The old hard-capped 120dp jelly slack must not return (it cut tall panels)")

# Stage 72: breathing clocks were intentionally retired; keep only event-driven entrance and static aura.
micro = read("app/src/main/java/com/android/island/island/MicroMotion.kt")
for token in ("fun Modifier.enterOnce", "fun Modifier.staticAura"):
    require(token in micro, f"Static/event-driven motion helper missing in MicroMotion: {token}")
ai_panel = read("app/src/main/java/com/android/island/island/AiPanel.kt")
require("rememberInfiniteTransition" not in ai_panel,
        "AiPanel must not run recomposition-based infinite transitions")
require("aiStaticRim" in ai_panel and "aiBreathRim" not in ai_panel,
        "AiPanel must use a constant rim, not a breathing rim")
call_banner = read("app/src/main/java/com/android/island/island/CallBanner.kt")
require("staggerIn(enter" in call_banner and "staticAura" in call_banner and "breatheGlow" not in call_banner,
        "Call banner must use a one-shot entrance and static (non-breathing) aura")
wa_banner = read("app/src/main/java/com/android/island/island/WhatsAppBanner.kt")
require("staticAura" in wa_banner and "staggerIn(enter" in wa_banner and "breathingAura" not in wa_banner,
        "WhatsApp banner must use static aura and event-driven entrance")
compact = read("app/src/main/java/com/android/island/island/CompactIsland.kt")
require("private fun StatusDot(" in compact and "BreathDot" not in compact and "breath =" not in compact and "breath:" not in compact,
        "Compact status dot must be a plain dot with no breathing halo")

# Stage 136: all four capsule corners share an X/Y-compensated compact endpoint;
# Stage137/138 close hand-off: generic morph surface fades out while the selected
# CompactIsland shape fades in underneath it; the layer must remain shadow-free.
require("islandMorphCornerRadiusDp" in root_ui and "physicalRadiusDp * density" in root_ui and
        "scaleX.coerceAtLeast(0.001f)" in root_ui and "scaleY.coerceAtLeast(0.001f)" in root_ui,
        "Capsule morph must compensate all four X/Y corner radii for the current non-uniform scale")
motion = read("app/src/main/java/com/android/island/island/IslandMotion.kt")
require("fun closeMotionSurfaceAlpha" in motion and "smooth(reveal.coerceIn(0f, 1f), 0.03f, 0.22f)" in motion and
        "fun closeShadowAlpha" in motion and "fun closeCompactHandoffAlpha" in motion and
        "shadowElevation = 0f" in root_ui and
        "No independent black backing is drawn here" in root_ui,
        "Stage144: glass stays opaque while contracting, yields only at the capsule, and never casts a shadow")
require("p < 0.90f" in root_ui and "islandMorphCornerRadiusDp" in root_ui,
        "Compact receiver must mount early and the morph corner radius must follow current scale")
require("morphAlpha: (() -> Float)? = null" in read("app/src/main/java/com/android/island/island/LiquidGlass.kt") and
        "CompositingStrategy.ModulateAlpha" in read("app/src/main/java/com/android/island/island/LiquidGlass.kt"),
        "Liquid glass body must expose a shared, non-offscreen morph alpha")
expanded_ui = read("app/src/main/java/com/android/island/island/ExpandedIsland.kt")
require(".shadow(" not in expanded_ui and
        "shadowProgress = if (open) morphReveal else 0f" in expanded_ui and
        "* 9f * shadowProgress" in expanded_ui,
        "Expanded media shadow must be smaller and leave before the glass material")
require("val closeStart = (0.88f + index * 0.024f).coerceAtMost(1f)" in expanded_ui and
        "val closeEnd = closeStart - 0.14f" in expanded_ui,
        "Stage144: expanded items must leave (release phase) before the shell height contracts")
require("alpha = 1f - smooth(progress.value.coerceIn(0f, 1f), .15f, .62f)" not in root_ui,
        "The second opaque black skin must not be reintroduced beneath the morph shell")
liquid_glass = read("app/src/main/java/com/android/island/island/LiquidGlass.kt")
service = read("app/src/main/java/com/android/island/service/IslandAccessibilityService.kt")
require("private val windowShrinkAllowed = true" in service and "SHRINK_AFTER_MS = 2_500L" in service,
        "Drawing window must shrink after the idle capsule timeout")
require("NativeTrim.trimWhenIdle(" in service,
        "Window shrink must request an idle renderer trim after resize settles")
native_trim = read("app/src/main/java/com/android/island/util/NativeTrim.kt")
require("trimArtCaches()" in native_trim,
        "Idle trim must release expanded-only artwork and lens resources")
statusbar = read("app/src/main/java/com/android/island/system/StatusBarIconController.kt")
require("disableForUser" in statusbar and 'getMethod(\n            "disable"' in statusbar,
        "Shizuku must prefer explicit per-user disable and retain legacy fallback")

# Stage 135: independent close choreography and immutable morph outlines.
motion = read("app/src/main/java/com/android/island/island/IslandMotion.kt")
require("fun closeContentProgress" in motion and "smooth(reveal.coerceIn(0f, 1f), 0.70f, 0.94f)" in motion,
        "Stage144: content release window must finish before the shell starts to contract")
require("fun closeShellHeightProgress" in motion and "fun closeShellWidthProgress" in motion and
        "val hP = closeShellHeightProgress(reveal)" in root_ui and "val wP = closeShellWidthProgress(reveal)" in root_ui and
        ".coerceIn(rx, 1f)" in root_ui and ".coerceIn(ry, 1f)" in root_ui,
        "Stage144: close shell must use height-leads / width-tucks progress, clamped to [capsule..expanded]")
require("val CloseEase = CubicBezierEasing(0.40f, 0.0f, 0.15f, 1.0f)" in motion and
        "fun closeTweenMs" in motion and "tween(durationMillis = closeTweenMs(speed), easing = CloseEase)" in motion,
        "Stage144: close must be a time-based tween (slow start, long landing), not a front-loaded spring")
require("fun closeTuckPulse" in motion and "fun closeTuckAmplitude" in motion and
        "closeReceiverScaleX(p, tuckAmp)" in root_ui and "closeReceiverScaleY(p, tuckAmp)" in root_ui,
        "Stage144: compact receiver gets one bounded swallow pulse only")
require("closeJellyPulse(reveal) * 90f" not in root_ui and "jellyPulse * 90f" not in root_ui.split("if (!opening) {")[1].split("} else if (jellyOption)")[0],
        "Stage144: close must not translate the shell by a jelly pulse (no overhang below the card)")
require("scaleX = 0.90f + 0.10f * t" not in root_ui and "scaleY = 0.86f + 0.14f * t" not in root_ui,
        "Stage144: expanded content must not be squeezed non-uniformly on close")
require(root_ui.count("CompositingStrategy.ModulateAlpha") >= 2,
        "Stage144: morph shell and content layers must use ModulateAlpha (no full-panel offscreen alpha buffers)")
require("morphAlpha = glassMorphAlpha" in read("app/src/main/java/com/android/island/island/ExpandedIsland.kt") and
        "morphAlpha: (() -> Float)? = null" in read("app/src/main/java/com/android/island/island/FluidGlass.kt") and
        "morphAlpha: (() -> Float)? = null" in read("app/src/main/java/com/android/island/island/UnifiedGlassEngine.kt"),
        "Album backdrop, glass body and edge must share the collapse alpha")
require("val path = androidx.compose.ui.graphics.Path().apply" in liquid_glass and "MorphPathCache" not in liquid_glass,
        "Morph outlines must not share a mutable process-wide Path")
motion_tests = read("app/src/test/java/com/android/island/island/IslandMotionTest.kt")
require("closeContentRetractsBeforeSurfaceFinishesMorphing" in motion_tests and
        "closeJellyPulseIsSmallAndReturnsExactlyToRest" in motion_tests,
        "Stage 135 close choreography regression tests are missing")


# Stage139: manual replay is event-driven and does not dismiss source notifications on horizontal swipe.
bus = read("app/src/main/java/com/android/island/core/IslandBus.kt")
banner = read("app/src/main/java/com/android/island/island/WhatsAppBanner.kt")
listener = read("app/src/main/java/com/android/island/service/WhatsAppNotificationListener.kt")
require("fun startWhatsAppReplay()" in bus and "replayIndex = nextIndex" in bus and
        "fun endWhatsAppReplay()" in bus and "replayMode: Boolean" in bus,
        "Notification replay cursor/state is incomplete")
require("onClick = { IslandBus.startWhatsAppReplay() }" in root_ui and
        "IslandBus.endWhatsAppReplay()" in root_ui and
        "if (!state.replayMode && islandState == IslandState.BANNER" in root_ui,
        "Replay indicator/swipe callbacks or no-timeout behavior are missing")
require("whatsappAvatarMissing" in banner and "useLightInk = if (whatsappAvatarMissing) true" in banner and
        "sbn.packageName !in whatsAppPackages" in listener,
        "WhatsApp missing-avatar fallback must stay transparent with white text; other apps keep icon fallback")

# Stage 142 refinement: strict receiving bounds, dual-edge legibility, and bounded image ownership.
require("fun closeReceiverScaleX" in motion and "fun closeReceiverScaleY" in motion,
        "Compact receiver must have explicit endpoint-bounded squash helpers")
require("0.04f * amplitude.coerceIn(0f, 1f) * closeTuckPulse(reveal))).coerceIn(0f, 1f)" in motion and
        "0.024f * amplitude.coerceIn(0f, 1f) * closeTuckPulse(reveal))).coerceIn(0f, 1f)" in motion,
        "Compact receiver must never scale past its endpoint")
text_outline = read("app/src/main/java/com/android/island/island/TextOutline.kt")
require("contrastAssist" in text_outline and "fun inkNeedsDarkEdge" in text_outline and
        "Color.Black.copy(alpha = 0.62f)" in text_outline and "Color.White.copy(alpha = 0.78f)" in text_outline and
        "tabularNumbers" in text_outline and "Shadow(" in text_outline,
        "Stage144: WHITE/BLACK/ADAPTIVE text must use one luminance-derived thin edge + soft shadow, no opaque plate")
require("contrastAssist = themeMode != \"OUTLINE\"" in expanded_ui,
        "Adaptive media title/artist/lyric text must use lightweight contrast assistance")
bitmap_scale = read("app/src/main/java/com/android/island/util/BitmapScale.kt")
require("ThreadLocal.withInitial" in bitmap_scale and "FILTER_BITMAP_FLAG" in bitmap_scale and
        "scratch.source.set" in bitmap_scale and "scratch.destination.set" in bitmap_scale,
        "Bitmap scaling must reuse thread-local Paint/Rect scratch objects rather than allocate per draw")
baked_surface = read("app/src/main/java/com/android/island/island/BakedSurface.kt")
require("baked = null" in baked_surface and "Never manually recycle a bitmap which may still be queued" in baked_surface,
        "BakedSurface must drop stale capture references without recycling a bitmap still in flight")
require("ScreenState.awaitVisible()" in read("app/src/main/java/com/android/island/island/PlaybackClock.kt"),
        "Expanded playback interpolation must suspend while screen is off or locked")
require("glowAlpha > 0.02f && media.isPlaying && open" in expanded_ui,
        "Expanded lyric glow/shine/progress glow must stop when paused or the panel is closing/hidden")
require("durationMillis = (760f / speed).toInt().coerceIn(460, 1450)" in motion and "2.85f" in motion,
        "Stage144: opening pacing unchanged; close duration is derived from closeTweenMs")
micro = read("app/src/main/java/com/android/island/island/MicroMotion.kt")
require("Brush.radialGradient" in micro and "inkNeedsDarkEdge(haloColor.toArgb())" in micro and
        "drawCircle(Color.Black.copy(alpha = 0.22f)" not in micro,
        "Stage144: playback/action icons use one soft radial scrim (no hard rings, no filled plate)")
ai_panel = read("app/src/main/java/com/android/island/island/AiPanel.kt")
require("private fun Modifier.aiNeonChrome" in ai_panel and "fun Modifier.neonEdgeGlow" not in ai_panel and
        "fun Modifier.aiStaticRim" not in ai_panel and "alpha = if (open) 1f else closeContentProgress(openProgress())" in ai_panel,
        "Stage144: AI panel chrome is one cached draw node and only its inner content fades on close")
require("openProgress = openProgress," in expanded_ui, "Stage144: AI panel must receive the shared close progress")
liquid_untouched = read("app/src/main/java/com/android/island/island/LiquidGlass.kt")
require("fun Modifier.glassBody" in liquid_untouched or "glassBody" in liquid_untouched,
        "Liquid glass sources must remain present and untouched")
listener = read("app/src/main/java/com/android/island/service/WhatsAppNotificationListener.kt")
require("MediaController.Callback()" in listener and "onPlaybackStateChanged" in listener and
        "onMetadataChanged" in listener,
        "Media state must continue to be sourced from callbacks rather than a controller polling loop")

if errors:
    print("FAIL")
    for error in errors:
        print(" - " + error)
    print(f"{checks} checks evaluated; {len(errors)} failed")
    sys.exit(1)
print(f"PASS: {checks} structural and regression checks")
