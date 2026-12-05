# Fortress — مشروع Android أصلي

لعبة نقر عربية بسيطة مع محرك فحوصات أمني أصلي عبر JNI. المشروع يستخدم Kotlin وAndroid SDK وC++17 وCMake، ولا يعتمد على مكتبات واجهات خارجية.

## تنبيه قبل التشغيل: بصمة التوقيع عنصر نائب

في `app/src/main/cpp/native-lib.cpp` استبدل:

```cpp
constexpr char EXPECTED_SHA256_HASH[] = "REPLACE_WITH_EXPECTED_SHA256_HASH";
```

ببصمة SHA-256 لشهادة **مفتاح التوقيع الذي سيوقّع APK**. استخدم 64 خانة سداسية عشرية كبيرة، بلا نقطتين أو مسافات. يرسل Kotlin بصمة الشهادة الحالية إلى JNI؛ عدم التطابق يؤدي عمدًا إلى استدعاء `nativeKillProcess()` وإنهاء التطبيق، لذلك لن تعمل النسخة قبل استبدال العنصر النائب.

للحصول على بصمة مفتاح debug الافتراضي بعد أن ينشئ Android Studio ملف المفتاح، نفّذ على Linux/macOS:

```bash
keytool -list -v -keystore "$HOME/.android/debug.keystore" \
  -alias androiddebugkey -storepass android -keypass android
```

انسخ قيمة `SHA256`، واحذف النقطتين، وحوّلها إلى أحرف كبيرة، ثم ضعها بين علامتي الاقتباس في C++. في Windows يكون ملف المفتاح عادةً في `%USERPROFILE%\\.android\\debug.keystore` ويمكن تشغيل الأمر نفسه من Terminal بعد تعديل المسار. أعد البناء بعد التعديل.

مفتاح debug ومفتاح release عادةً مختلفان، لذا سيحتاج كل توقيع إلى البصمة المطابقة. قبل نشر APK، استخدم بصمة شهادة التوقيع النهائية؛ إذا كان التوزيع عبر Google Play App Signing، فالتطبيق المثبت من المتجر يكون موقّعًا بشهادة توقيع التطبيق في Play، لا بالضرورة بشهادة مفتاح الرفع.

## المتطلبات

- Android Studio حديث أو بيئة Android تدعم Gradle Kotlin DSL.
- JDK 17 أو أحدث.
- Android SDK Platform 35.
- Android NDK `27.0.12077973` وCMake `3.22.1` (يمكن تثبيتهما من SDK Manager).
- اتصال إنترنت أول مرة لتنزيل Gradle ومكونات Android الناقصة.

## البناء

افتح مجلد المشروع `Fortress` في Android Studio، ودع Gradle Sync ينتهي، وثبّت مكونات SDK/NDK/CMake التي يطلبها Android Studio، ثم اختر **Build > Build APK(s)**.

أو من الطرفية داخل مجلد المشروع:

```bash
./gradlew assembleDebug
```

في Windows:

```bat
gradlew.bat assembleDebug
```

الناتج المعتاد: `app/build/outputs/apk/debug/app-debug.apk`.

لبناء إصدار Release بعد إعداد التوقيع النهائي:

```bash
./gradlew assembleRelease
```

يُفعّل إعداد Release تصغير R8 والموارد (`minifyEnabled` و`shrinkResources`). إعداد توقيع Release ليس مضمّنًا؛ اربط مفتاحك الخاص محليًا ولا تضع أسراره في المستودع.

## السلوك المضمّن

- يبدأ عدّاد النقاط من صفر، ويزيد نقطة لكل ضغطة.
- زر تغيير اللون معطّل إلى أن تصل إلى 5 نقاط؛ عندها يُفعّل ويتحول الزر الرئيسي إلى الأحمر.
- عند 10 نقاط، يبدأ الضغط على زر اللون بتدوير ألوان الزر الرئيسي: أزرق، أحمر، أخضر.
- يستخرج Kotlin بصمة SHA-256 لشهادة توقيع APK من `PackageManager` ويمرّرها إلى دالة C++.
- يفحص C++ مسارات `su` و`magisk` المحددة، ونتيجة `ptrace(PTRACE_TRACEME, 0, 1, 0)`، و`/proc/self/maps` بحثًا عن `frida`, `xposed`, `substrate`, `gum-js-loop`, `gmain`, `linjector`.
- تعذّر قراءة `/proc/self/maps` يُعامل كفشل أمني. عند فشل أي فحص يستدعي C++ دالة Kotlin `nativeKillProcess()` التي تنفذ `finishAndRemoveTask()` و`System.exit(0)`.
- لا يطلب التطبيق أذونات Android؛ لا يحتاج إلى اتصال إنترنت أو سجل نسخ/حفظ لهذه اللعبة.

## الملفات الرئيسية

- `app/src/main/java/com/example/fortress/MainActivity.kt` — واجهة اللعبة ومنطقها واستخراج البصمة.
- `app/src/main/cpp/native-lib.cpp` — فحوصات C++ وJNI وإيقاف التطبيق.
- `app/src/main/cpp/CMakeLists.txt` — إعداد المكتبة وربط `log`.
- `app/src/main/AndroidManifest.xml` — يحدد `debuggable=false` و`allowBackup=false` وRTL.
- `app/build.gradle.kts` — إعداد NDK/CMake وR8 للإصدار Release.
- `app/proguard-rules.pro` — يتضمن قاعدة JNI المطلوبة ويحافظ على اسم `MainActivity` ودالة الإغلاق.
