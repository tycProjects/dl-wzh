# Changelog

## 2.0.3 – size (still UNBUILT)
- Telegram link set to https://t.me/KorieRepository (single constant `AppConfig.TELEGRAM_URL`).
- APK size: moved Real-ESRGAN x4 Photo (33 MB) and rife.onnx (22 MB) out of the APK into `optional-models/`; both are one-tap importable inside the app. Bundled now: AnimeVideo v3 x2/x3/x4, Real-ESRGAN x4 Anime, built-in HD ONNX model. Only English resources. Estimated APK about 40 MB (estimate, not measured).
- The fp16 ncnn models do not compress, so the only real way to hit the size target was not bundling the two largest files.
- Importing a model now auto-selects it. The model catalog hides bundled models whose files are not present, and the Smooth video row says "Not added" instead of "Built in" when rife.onnx is missing.

## 2.0.2 – UI/landscape fixes (still UNBUILT)
- Rotation was hard-locked to portrait in the manifest (`screenOrientation="portrait"`); removed. State survives rotation because the activity handles configuration changes itself.
- Workspace: responsive layout (landscape = preview left / controls right; portrait = pinned preview, scrolling cards). Model picker is now a popup instead of an inline list that pushed the preview out of view. Shows a real output-size estimate and warns when an anime model is chosen.
- Processing: photo no longer sits at 30% alpha behind the text; real progress bar; responsive.
- Result: before/after slider handle no longer sticks half off-screen on the Before/After tabs; two-finger pinch-zoom and pan (up to 8x) to inspect detail; landscape side panel; removed a fake 650 ms save delay; display scaling moved off the main thread (cause of the flicker after enhancement); display cap raised 1600 -> 4096 px so the preview matches the saved file much more closely.
- Quality finding: the blocky/painted landscape-photo result in the recording came from running an AnimeVideo/anime model on a real photo. Default model is now Real-ESRGAN x4 Photo (when the native engine loads). No sharpening or effects were added.
- Telegram: the project only ever contained `AppConfig.TELEGRAM_URL` (previously a leftover Tyce link). It is now blank and the menu row is hidden until you provide the real link.

## 2.0.1 – (still UNBUILT)
- ncnn model import: pick a .param + .bin together (sorted by file content, not name), choose 2×/3×/4×, name it. The import is verified by really loading it in the engine and running a test image; the output scale must match what you chose or the import is rejected. Imported models appear in the dropdown and can be removed.
- Imagine-style Enhance workspace: after choosing a photo you land on a screen with the preview, Model dropdown, Photo detail, Output size chips (2×/Original/Custom), Enhance and New Image buttons. Photo detail is applied when you press Enhance.
- Restyled shared components: rounder cards, soft shadows, tonal chips, gradient primary button, theme-aware dialogs.
- Smooth video: the built-in `rife.onnx` already ships in assets; Replace/Reset work. GPEN: no GPEN file exists in any provided archive, so it is still user-supplied via Add.

## 2.0 – Alter Enhancer (UNBUILT, untested on device – see TESTING.md)
- Rebranded Tyce Enhancer → Alter Enhancer (label, splash, exit dialog). Package/applicationId `com.tyce.enhancer` kept on purpose.
- Added Imagine's ncnn engine (`libengine_jni.so`, `libncnn.so`) and its 5 models: AnimeVideo v3 ×2/×3/×4, Real-ESRGAN ×4 Anime, Real-ESRGAN ×4 Photo. `com.kaminari.imagine.Engine` is kept as-is because the native symbols depend on that name.
- New model dropdown (name, description, real file size), Output size (2×/4× per Quality, Original, Custom), Save format (JPEG/PNG/WebP + quality preset).
- **Quality root causes fixed**: removed the unconditional extra sharpening pass (`Finish.sharpen`) that was applied on top of the model's own sharpening; output is resampled at most once and never above what the model produced; default save is JPEG 92 instead of 100% PNG.
- Appearance: System / Light / Dark / AMOLED Black (#000000), persisted, applied live, per-theme window background to avoid white flashes.
- Cloud & API keys: modular `CloudProvider`; Replicate (`nightmareai/real-esrgan`) implemented with key validation. Keys encrypted with an Android Keystore AES-GCM key and excluded from backup.
- "How to get API keys" section with official Replicate links.
- Telegram and Instagram links via `AppConfig.kt` (Instagram hidden until you set a URL). Opens the app first, browser fallback.
