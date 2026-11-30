# Carrom Aim Assistant — Android starter project

This is an Android Studio Kotlin starter project for a transparent floating aiming-guide prototype.

## Included
- Android overlay permission flow
- Floating transparent drawing view
- Ghost-ball/contact-point calculation
- Example striker-to-target and target-to-pocket guide lines
- Basic angle and power estimate

## Important limitations
- The coordinates are demonstration values; they are not detected from Carrom Pool.
- There is no automatic screenshot capture, computer vision, board calibration UI, or live coin tracking yet.
- The overlay is non-touchable and does not control the game or move the striker.
- The geometry is a simplified aiming estimate, not a complete collision/friction physics simulation.

## Build
1. Open this folder in Android Studio.
2. Allow Gradle to sync and install the required Android SDK 35.
3. Build > Build APK(s).
4. Install the debug APK on your Android device.
5. Open the app and grant "Display over other apps" permission.

The project uses Android Gradle Plugin 8.7.3 and Kotlin 2.0.21.
