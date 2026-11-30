# SADEK STORAGE CLEANER — Flutter starter

## কী কাজ করে
- Android internal storage-এর মোট/খালি জায়গার তথ্য দেখায়।
- Android file picker দিয়ে আপনি নিজে যে ফাইল নির্বাচন করেন, সেগুলোর নাম ও আকার দেখায়।
- নির্বাচিত ফাইলগুলোর মধ্যে বড় ফাইল (৫০ MB বা বেশি) এবং SHA-256 hash দিয়ে ডুপ্লিকেট শনাক্ত করে।
- ব্যবহারকারীর নিশ্চিতকরণের পর নির্বাচিত ও অ্যাক্সেসযোগ্য ফাইল মুছতে চেষ্টা করে।
- Android-এর Storage Settings খোলে।

## গুরুত্বপূর্ণ সীমাবদ্ধতা
- এটি অন্য অ্যাপের private data/cache মুছতে পারে না।
- Android 11+ এ সাধারণ অ্যাপের ফাইল অ্যাক্সেস সীমিত; কিছু provider থেকে পাওয়া ফাইলের path সরাসরি delete করা নাও যেতে পারে।
- Android-এর নিজস্ব Files/Storage UI-তে অতিরিক্ত অনুমোদন প্রয়োজন হতে পারে।
- অ্যাপটি ফাইল কোথাও আপলোড করে না।
- এটি প্রাথমিক Flutter project starter; APK নয়।

## সেটআপ
1. Termux-এ Flutter সেটআপ করা কঠিন হলে GitHub Actions/Cloud IDE ব্যবহার করা যায়।
2. `flutter create sadek_storage_cleaner` চালিয়ে নতুন project তৈরি করুন।
3. এই ZIP-এর `lib/main.dart`, `pubspec.yaml`, `android/app/src/main/AndroidManifest.xml` এবং Kotlin `MainActivity.kt`-কে একই path-এ রাখুন/replace করুন।
4. `android/app/build.gradle` বা `build.gradle.kts`-এর `namespace` এবং `applicationId` দুটোই `com.example.sadek_storage_cleaner` করুন।
5. `flutter pub get`
6. `flutter run` অথবা `flutter build apk --release`

## কোনো broad storage permission নেই
এই starter `MANAGE_EXTERNAL_STORAGE` বা পুরোনো `READ/WRITE_EXTERNAL_STORAGE` permission চায় না। File picker ব্যবহারকারীকে ফাইল বেছে নেওয়ার সুযোগ দেয়।
