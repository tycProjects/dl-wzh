# Tournament User App (Kotlin + Jetpack Compose, no XML layouts, no WebView)
1. Open in Android Studio (Koala+). Edit `gradle.properties` -> `API_BASE_URL=https://yourdomain.com/` (https, trailing slash).
2. FCM (notifications only): Firebase console > add Android app `com.tournament.user` > put `google-services.json` in `app/`. Without it the app runs but gets no push.
3. Build APK: Build > Build APK(s)  or  `gradle assembleDebug` (GitHub Actions workflow included).
4. Replace launcher icon: put your logo in `res/drawable/ic_app.png` (delete ic_app.xml). Notification icon: `res/drawable/ic_stat_notify.xml` (white-on-transparent).
No server address screen: URL is compiled in. No secrets in the APK.

## Build on GitHub (no PC needed)
1. Create a PRIVATE repo, upload this folder (the `.github` folder must be included).
2. Settings > Secrets and variables > Actions:
   - Variable `API_BASE_URL` = https://your-server/   (trailing slash)
   - Secrets `KEYSTORE_B64`, `KS_PASS`, `KEY_ALIAS` (signing key, so updates install over old versions)
   - Secret `GOOGLE_SERVICES_JSON` = contents of google-services.json (for push)
3. Actions tab > "Build APK" > Run workflow > download the APK from Artifacts.
Make the keystore once:  keytool -genkeypair -v -keystore keystore.jks -alias myalias -keyalg RSA -keysize 2048 -validity 10000
then:  base64 -w0 keystore.jks   (paste into KEYSTORE_B64). Keep keystore.jks safe; losing it means users must reinstall.
