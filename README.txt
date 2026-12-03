Ubuntu Mobile - Android Studio project
1. Unzip, then in Android Studio choose File > Open and select this folder.
2. Let Gradle sync (it downloads what it needs).
3. Build > Build APK(s)  (or press Run with your phone plugged in).
The desktop itself is app/src/main/assets/ubuntu-mobile.html.
If you already have an APK project, just replace its HTML with that file
and make sure MainActivity.kt provides the "Android" bridge (apps + launch).
