# FAIZAN File Manager Pro

یہ Android Studio کا starter project ہے، جس میں premium dark/glass mobile UI اور HTML file manager شامل ہے۔

## شامل فیچرز
- Device file picker سے فائلیں منتخب کرنا
- نام کے ذریعے search اور category filters
- Image / video / PDF preview (جہاں Android/browser اجازت دے)
- Download، share، rename، remove اور file details
- ZIP بنانا اور ZIP extract کرنا (JSZip CDN کے ذریعے)
- Folder picker (browser/Android support کے مطابق)
- Storage overview منتخب فائلوں کے مجموعی سائز کے ساتھ

## Android APK بنانا
1. ZIP extract کریں۔
2. Android Studio میں `FAIZAN_FILE_MANAGER_PRO` فولڈر کھولیں۔
3. Gradle sync مکمل ہونے دیں۔
4. Build > Build Bundle(s) / APK(s) > Build APK(s) منتخب کریں۔
5. APK عام طور پر `app/build/outputs/apk/debug/app-debug.apk` میں ہوگا۔

## HTML چلانا
`app/src/main/assets/index.html` کو browser میں کھولیں۔ ZIP features کے لیے internet connection درکار ہے کیونکہ JSZip CDN استعمال ہو رہا ہے۔

## اہم حدود
- یہ source project ہے؛ تیار شدہ APK اس ZIP میں شامل نہیں۔
- Android پر فائلوں کی رسائی صرف system file picker اور صارف کی اجازت سے ہوتی ہے۔
- موجودہ فہرست session-based ہے؛ app بند ہونے پر منتخب فائلوں کی فہرست محفوظ نہیں رہتی۔
- Private Folder صرف معلوماتی placeholder ہے، encrypted vault نہیں۔ حساس فائلیں اس میں محفوظ نہ کریں۔
- Storage overview منتخب فائلوں کا سائز دکھاتا ہے، پورے فون کی حقیقی storage نہیں۔
