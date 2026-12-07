REVOX STUDIOS 39.0 — بناء أندرويد من الهاتف

هذا مجلد مشروع Android Gradle حقيقي، وليس ملف APK جاهزاً. يحتوي على واجهة REVOX كاملة داخل app/src/main/assets ويعرضها تطبيق Android WebView محلياً.

البناء من الهاتف:
1) فك ضغط REVOX_STUDIOS_V39_PHONE_BUILD.zip.
2) افتح CodeAssist أو بيئة Android IDE على الهاتف.
3) اختر Import / Open Existing Gradle Project وحدد مجلد android-phone (المجلد الذي يحتوي settings.gradle).
4) اسمح بتنزيل Gradle Plugin وAndroid SDK إذا طلب التطبيق ذلك. يلزم اتصال إنترنت أول مرة لتنزيل أدوات البناء.
5) شغّل مهمة :app:assembleDebug أو اضغط Build APK.
6) ملف APK الناتج عادةً: app/build/outputs/apk/debug/app-debug.apk.
7) انقل APK إلى هاتفك وثبّته بعد مراجعة مصدره.

متطلبات مقترحة: JDK 17، Android SDK Platform 35، Gradle 8.9+، وذاكرة ومساحة تخزين فارغتان كافيتان. البناء على الهاتف قد يكون بطيئاً؛ أغلق التطبيقات الأخرى أثناء البناء.

ملاحظات:
- لا توجد صلاحية INTERNET في Manifest؛ الواجهة تعمل محلياً ولا تحتاج خادماً.
- JavaScript وDOM Storage مفعّلان لأن الواجهة تعتمد عليهما.
- منتقي الملفات الأصلي مفعّل لاستيراد ملفات المستخدم داخل أدوات الويب.
- لا تتضمن هذه النسخة صلاحيات Shizuku أو الوصول الشامل للملفات أو تشغيل أوامر النظام. لا تدّعي أن أدوات الويب تستطيع تنفيذ هذه الوظائف.
- هذا مشروع Debug للتجربة. قبل النشر تحتاج إعداد توقيع Release ومراجعة سياسة Google Play واختبار الجهاز فعلياً.
