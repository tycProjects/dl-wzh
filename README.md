# Sound Booster Android — Complete UI Redesign

Kotlin + Android WebView tabanlı Sound Booster projesinin arayüzü baştan tasarlanmıştır.

## Bu sürümde
- Dinamik Ada / Sound Island ana arayüzden çıkarılmıştır.
- Ana ekran; koyu, yeşil vurgulu, modern ses kontrol paneli olarak yenilenmiştir.
- Dairesel ses göstergesi ve 0–500% uygulama içi seviye kaydırıcısı eklenmiştir.
- Ses çıkışı, dosya oynatıcı, geliştirme seçenekleri, 10 bantlı EQ, ses testi ve ayarlar aynı görsel dilde yeniden düzenlenmiştir.
- Mobil ve geniş ekran düzenleri için responsive tasarım uygulanmıştır.
- Alt gezinme, tema geçişi ve mevcut JavaScript/Android köprüsü korunmuştur.
- Android overlay servisi, bildirim, otomatik başlatma ve Kotlin dosyaları bu UI çalışmasında değiştirilmemiştir.

## APK derleme
1. ZIP'i çıkarın.
2. Android Studio'da `SoundBoosterAndroid` klasörünü açın.
3. Gradle senkronizasyonunu tamamlayın (JDK 17 ve projedeki Android Gradle Plugin gereksinimleri).
4. `Build > Build Bundle(s) / APK(s) > Build APK(s)` seçin.

## Ses davranışı hakkında
- 0–500% kazanç ve EQ zinciri Web Audio API ile uygulama içinde yüklenen/oynatılan ses dosyasına uygulanır.
- Bu arayüz, YouTube/Spotify gibi diğer uygulamaların ses akışını otomatik olarak yükseltmez veya EQ uygulamaz.
- 100% üzerindeki yüksek kazançlar distorsiyon ve işitme riski oluşturabilir. Düşük seviyeden başlayın.
- Telefonun medya ses seviyesi ve yüzen panel Android servisi üzerinden yönetilir; cihaz/Android sürümü sınırları geçerlidir.
- Stereo Width kontrolü, mevcut ses motorunda gerçek bir efekt olarak uygulanmadığı için bu sürümde devre dışı gösterilir.

## Değişen dosya
- `app/src/main/assets/Sound-Booster.html` — arayüz ve Web Audio davranışı.

Kotlin servisleri, manifest ve Gradle yapılandırması korunmuştur.
