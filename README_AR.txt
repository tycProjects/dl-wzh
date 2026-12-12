REVOX STUDIOS 44.0 Ultimate — مشروع Android جاهز

هذا مشروع Gradle كامل لتطبيق WebView محلي 100% (لا يحتاج إنترنت).

البناء:
1. افتح المجلد android-phone في Android Studio.
2. انتظر مزامنة Gradle.
3. Build → Build APK(s).
4. الناتج: app/build/outputs/apk/debug/app-debug.apk

أو من الطرفية:
  ./gradlew assembleDebug

الميزات الرئيسية في V44:
- مقدمة سينمائية جديدة
- واجهة عربية RTL فاخرة
- عشرات الأدوات المحلية (ملاحظات، مهام، عادات، تركيز، محرر كود، مختبرات تعليمية...)
- تخزين محلي فقط
- لا صلاحيات شبكة
- تحسينات أداء واستقرار WebView
- رسائل تنبيه (Toast) واضحة
- أيقونات لكل الكثافات

ملاحظات أمان:
- الأدوات الأمنية (Cyber Lab, Terminal, Jailbreak) تعليمية ومحاكاة فقط.
- لا تنفذ أوامر نظام حقيقية ولا تطلب صلاحيات خطيرة.


V49: يستخدم WebViewAssetLoader ويحمّل الصفحة من https://appassets.androidplatform.net/assets/index.html. أضيف androidx.webkit. تم رفع versionCode إلى 49. يوجد GitHub Actions workflow في .github/workflows/android.yml لبناء APK Debug.


V50: إضافة اتصال REVOX CLOUD متعدد المستخدمين إلى واجهة المساعد: رابط خادم HTTPS، تسجيل/إنشاء حساب، Bearer access token وتجديد refresh token، وزر إحصاءات للمدير. تم تحديث versionCode إلى 50 وversionName إلى 50.0. يتطلب تشغيل الحسابات نشر خادم V50 وإعداد PostgreSQL وتنفيذ migration.


V51 — Google Sign-In:
- يعتمد على Android Credential Manager وليس تسجيل الدخول داخل WebView.
- استبدل YOUR_WEB_CLIENT_ID في app/src/main/res/values/strings.xml بمعرّف OAuth Web Client من Google Cloud.
- للنسخة Debug استخدم package name `com.revox.studios.debug` وبصمة SHA-1 من signingReport. لنسخة Release استخدم `com.revox.studios` وبصمة شهادة Release.
- يجب أن يطابق Web Client ID قيمة GOOGLE_CLIENT_ID على خادم REVOX.
- يلزم بناء التطبيق من جديد بعد إدخال المعرّف.


V61 — إصلاح التنقل والمرافق
- تحديث رسائل المرافق عند الضغط على شريط التنقل (الرئيسية، الأدوات، مساحة العمل، النشاط، الإعدادات).
- توحيد رقم الإصدار الظاهر مع إعدادات بناء Android: versionCode 61 وversionName 61.0.
- تحديث مساحة التخزين المؤقت لدعم ملفات المقدمة والإعداد الأولي والمرافق.
- تمت مزامنة أصول Android من ملفات المشروع الأساسية.
