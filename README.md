# Legend Admin (Kotlin + Compose, Firebase)
Package: com.legendclub.admin | Firebase project: legend-club-99aeb (same database as the user app)

## First-time setup
1. Firebase console > Authentication > Email/Password ON.
2. Realtime Database > Rules > paste `firebase/database.rules.json` > Publish.
3. Open this app > Enter Admin Panel > choose a 4-digit PIN. The first PIN creates the admin and locks the admin list. Do it right after publishing the rules.
4. Dashboard > App Settings > "Server, push key & backup" > Import push key (Firebase > Project settings > Service accounts > Generate new private key). Needed for push notifications.
5. Dashboard > App Settings: bKash/Nagad numbers, minimum deposit/withdraw, refer values. Turn on "Auto-read bKash / Nagad SMS" on the phone that receives payments.
6. Categories, Sliders, Shop, Rule Categories, Support & Social: add your pictures and links (the user app shows what you add here).

## Notes
- Theme tab: pick a colour or mix your own, press APPLY TO WHOLE APP. User app updates within about a minute.
- App Update > App Shutdown ON: every user sees a "server problem" popup and cannot use the app until you switch it off.
- Gallery pictures are cropped (drag + pinch) then uploaded to Firebase Storage. If Storage is not available on your plan, paste an image link instead.
- Remove Account deletes the player's profile/balance. Their Firebase login record can only be deleted from the Firebase console (Authentication tab).
