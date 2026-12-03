# Ronaldo Bongo — input fixes

This is a fixed copy of the attached `FCL (4).zip`; the uploaded archive was left untouched.

- The pass-through overlay now uses the device-reported Android 12+ obscuring-opacity limit (with a small margin). This lets taps and mouse clicks reach the game under the visual overlay. The sprite may appear slightly dimmer while pass-through is on.
- The optional 1 px outside-click observer is fully transparent.
- KeyMapper text-change events trigger only a generic hand animation; the app does not read event text or window content. For per-key animation in a game, use Key Mapper's Intent → Broadcast receiver action `com.example.ronaldobongo.PRESS`, with string extra `key` (for example `W`), and turn on Key Mapper's “Do not remap” so the game still receives the original key. Turn off “Bắt phím vật lý” in Ronaldo Bongo when using these broadcasts to avoid duplicate motion.
- Relative mouse tracking for hidden-pointer FPS cannot safely run as a pass-through observer: Android says requested `AccessibilityService.onMotionEvent` sources are not sent to the rest of the system. The FPS tracking switch therefore stays off so camera movement and clicks remain with the game. Use the KeyMapper CLICK broadcast for click animation if needed.
- `TYPE_VIEW_TEXT_CHANGED` is used only as a generic animation signal; no text/content is inspected or saved.

Build with Android Studio by opening this folder. A local APK was not built because Java/Gradle executables are unavailable in this environment.
