# Sound Booster Android

Android Studio projesi: Kotlin + WebView + gerçek Android ekran üstü pencere (WindowManager).

## Açma ve APK derleme
1. ZIP'i çıkarın.
2. Android Studio'da `SoundBoosterAndroid` klasörünü açın.
3. Gradle senkronizasyonunu tamamlayın (JDK 17, Android SDK Platform 35).
4. Redmi 14C'de geliştirici seçeneklerinden USB hata ayıklamayı açın veya APK'yı cihaza aktarın.
5. `Build > Build Bundle(s) / APK(s) > Build APK(s)` seçin.

## İlk çalıştırma
- Android 13+ bildirim izni sorulur.
- Uygulamadaki **Yüzen kontrolü başlat** düğmesine basın.
- Android'in **Diğer uygulamaların üzerinde göster** ayarını açın.
- Bildirim alanında kalıcı Sound Booster bildirimi görünür; bu, foreground service'in çalıştığını belirtir.
- Yeniden başlatma seçeneği HTML arayüzündeki onay kutusundan açılır. MIUI/HyperOS pil ve otomatik başlatma politikaları nedeniyle cihaz ayarlarından ayrıca izin vermek gerekebilir.

## Ses davranışı ve sınırlar
- Mevcut HTML arayüzü WebView içinde çalışır; Web Audio API zinciri, yüklenen ses dosyası oynatıldığında işler.
- 0–500% kontrolü HTML/Web Audio GainNode seviyesidir. 100% üzerindeki değerler kırpılma ve hoparlör bozulması yaratabilir; Limiter mevcut zincirde etkin varsayılan gelir.
- Yüzen paneldeki **Telefon medya sesi** kontrolü Android `AudioManager.STREAM_MUSIC` seviyesini yalnızca sistemin izin verdiği 0–100% aralığında değiştirir.
- Bu uygulama YouTube, Spotify veya diğer uygulamaların dahili ses akışını yakalayıp Equalizer/Bass Booster üzerinden işlemez. Android'in genel ses çıkışını başka uygulamalar için işlemek için bu projede bulunmayan sistem düzeyi ses yakalama/erişilebilirlik veya OEM ayrıcalıkları gerekir.
- Android/MIUI, yeniden başlatma sonrası otomatik servis başlatmayı veya arka plan çalışmasını kısıtlayabilir. Kullanıcı tarafından başlatma ve overlay izni temel akıştır.

## İçerik
- `MainActivity.kt`: WebView, dosya seçici, izin akışları ve JavaScript köprüsü.
- `OverlayService.kt`: gerçek `TYPE_APPLICATION_OVERLAY` yüzen düğme, sürükleme, konum saklama, kontrol paneli ve foreground notification.
- `BootReceiver.kt`: kullanıcı etkinleştirirse açılışta overlay servisini başlatmayı dener.
- `app/src/main/assets/Sound-Booster.html`: sağlanan HTML'nin Android overlay entegrasyonlu sürümü.
