# Aether Island (com.faris.island): peta arsitektur

Status: fix254. Kode diperiksa secara statis (parser tree-sitter untuk Kotlin dan Java: 0 error sintaks), tetapi **belum dikompilasi dengan Gradle dan belum diuji di HP**. Angka RAM, CPU, dan baterai belum diukur ulang sejak migrasi.

## 0. Perintah untuk AI atau sesi berikutnya (baca dulu)

Baca bagian 1 sampai 4 dokumen ini sebelum menyentuh kode. Lalu ikuti urutan ini:

1. **Verifikasi ke kode, bukan ke komentar, changelog, atau catatan lama.** Komentar dan catatan sudah terbukti sering usang (lihat bagian 5).
2. Sebelum mengedit, cari pemakai setiap simbol yang akan diubah: `grep -rn "NamaSimbol" app/src`. Cari di `main` dan `test`.
3. Hapus kode yang tidak punya pemakai sama sekali. Kode yang hanya dipakai tes **jangan dihapus tanpa keputusan user**; daftarnya ada di bagian 5.
4. Setelah menambah, menghapus, memindahkan berkas, atau mengubah peran sebuah berkas, jalankan:
   `python3 tools/architecture_map.py --update`
   Lalu perbarui bagian 2 sampai 4 bila alur atau keputusan ikut berubah. Penanda `AUTO:BEGIN` dan `AUTO:END` jangan dihapus.
5. Sebelum menyatakan selesai, jalankan:
   `python3 tools/check_project.py`
   Harus menampilkan `OK`. Pemeriksaan ini gagal bila ARCHITECTURE.md tidak sinkron atau ada error sintaks.
6. Jangan menghidupkan kembali Rust/JNI, dan jangan membypass pembatasan kontrol BitChord (lihat bagian 3).

Perintah singkat untuk meminta pembaruan: **"perbarui peta arsitektur"** berarti langkah 4 dan 5.

## 1. Aturan sektor

| Sektor | Bahasa | Boleh | Tidak boleh |
|---|---|---|---|
| UI dan render | Kotlin (Compose) | tampilan, animasi, `graphicsLayer`, `drawWithContent`, glue Android | pekerjaan data berat per frame |
| Mesin | Java (`engine/`) | jaringan, parsing, cache, identitas, aturan waktu, kebijakan | tampilan, bitmap, alokasi per frame |
| Native | tidak ada | tidak ada | Rust/JNI dihapus permanen (fix106) |

GPU hanya dipakai lewat Compose dan API grafis Android. Java tidak bisa menjalankan kode di GPU. Kotlin hanya merender dan menjalankan keputusan Java; Kotlin tidak boleh memuat aturan waktu baru.

## 2. Alur penting

### 2.1 Mode render (`core/DeviceProfile`)
- Tiga keadaan: `UNRESOLVED`, `NORMAL`, `LOW_END`. `UNRESOLVED` diperlakukan seperti Low-End sampai preferensi dibaca dari DataStore. Tidak ada render premium sebelum keadaan pasti.
- Satu-satunya pemicu Low-End adalah sakelar pengguna. Penghemat daya tidak mengubah mode render.
- Tick jam dekoratif 66 ms untuk equalizer (`equalizerTickMs`), posisi lirik 500 ms (`positionTickMs`), artwork maks 128 px (112 px di Low-End).

### 2.2 Morph buka-tutup dan pantulan (`island/IslandRoot`)
- `progress` adalah satu `Animatable`. Buka memakai pegas teredam kritis (`islandMorphSpring`). Tutup memakai pegas yang lebih lambat (`islandCloseMorphSpring`, durasinya sekitar 4,2 kali buka).
- **Pantulan bawah** adalah pegas terpisah, `bottomStretch`. Amplitudonya mengikuti elastisitas, mulai pada 50% waktu buka, lalu meluruh. Pantulan hanya mengubah `scaleY` shell di `graphicsLayer` dan tidak mengubah `progress`.
- Shell dan kapsul dibaca di fase draw (`graphicsLayer` dan `drawWithContent`), bukan di composition. Membaca `Animatable.value` di composition membuat seluruh pohon di-recompose tiap frame.
- Geometri tutup (`closeGeo`) dan cover tutup (`closeCover`) di-cache. Cover dihitung sekali per perubahan geometri (`CloseProfileCache`). Kapsul tetap opaque sampai cover, lalu memudar.
- Bentuk kapsul (`CapsuleKind`: PILL, NOTCH, SHARP_TOP) ditentukan **hanya** oleh pengaturan pengguna: `iphoneNotchEnabled` untuk NOTCH, lalu `sharpNotch` untuk SHARP_TOP, selain itu PILL. Deteksi cutout (`CutoutDetector`) hanya menentukan posisi dan ukuran, tidak pernah bentuk.
- Lebar host overlay (`sceneWidthDp`): lebar banner saat `BANNER`, lebar expanded saat terbuka atau `hostWide`, selain itu lebar kompak. Lebar tidak berubah di tengah frame.

### 2.3 Transisi dan penjadwalan (`core/IslandMotionController`, `core/IslandBus`)
- `IslandBus.state` adalah satu-satunya sumber kebenaran untuk tujuan tampilan (aktivitas mana yang tampil dan keadaan mana yang dituju).
- `IslandMotionController` hanya mengelola siklus transisi: snapshot panel yang sedang keluar (`outgoing`), stamp untuk menolak callback basi (`releaseOutgoing`), dan `closeInProgress`.
- `closeInProgress` dipakai dua tempat: `postBannerRaise` di `IslandBus` menunda pemunculan banner sampai tutup selesai, dan `applyLayout` di `IslandAccessibilityService` mempertahankan tinggi jendela overlay selama tutup masih berjalan. **Expand tidak ditunda**: ketukan langsung membalik morph di tempatnya (lihat `IslandBus.expand`).
- `holdsOverlay` menahan jendela overlay tetap terpasang sampai tutup selesai.

### 2.4 Jendela overlay (`service/IslandAccessibilityService`)
- Dua jendela: jendela gambar (`overlayView`) dan jendela sentuh (`touchView`).
- `applyLayout` hanya memanggil `updateViewLayout` bila posisi atau ukuran berubah. Tinggi jendela mengecil setelah grace 1200 ms sejak panel tutup, tetapi tetap dipertahankan selama `closeInProgress` masih true.
- Seret banner ke jendela melayang: kedua jendela dibuka layar penuh sementara (`setFloatDragFullscreen`), lalu dipulihkan.
- Pengaturan notch dan posisi dibaca lewat `CutoutProfile.resolve`. Gaya bentuk tidak dibaca dari sini.

### 2.5 Media dan kontrol pemutar (`core/Controls`, `service/WhatsAppNotificationListener`)
- Status media datang dari `MediaController.Callback` (event), bukan polling.
- Perintah dikirim lewat `MediaController.transportControls` lalu diverifikasi 600 ms kemudian (`sendVerified`).
- Repeat dan shuffle mengikuti pola yang sama: perintah dikirim, status dibaca balik dari pemutar, dan UI hanya berubah bila pemutar melaporkan mode baru (tidak ada pembaruan optimistik). Bila mode tidak berubah, tombol notifikasi "repeat" atau "shuffle_on"/"shuffle_off" dipakai sebagai cadangan. Ketersediaan tombol repeat dihitung dari bit `ACTION_SET_REPEAT_MODE` pada `PlaybackState` yang di-cache, dan dihitung ulang setiap kali state pemutar berubah.
- Jika perintah gagal, atau pemutar sudah tercatat menolak (`blockedPackages`), perintah dikirim sebagai tombol notifikasi pemutar lewat `notificationFallback`.
- Seek BitChord memakai tombol fast-forward atau rewind lewat Shizuku, dijalankan di `seekExecutor`, bukan di main thread.
- **Dilarang:** bypass hidden API atau cara lain untuk menembus pembatasan controller BitChord. Permintaan ini sudah ditolak dua kali; jalur yang sah adalah tombol notifikasi dan patch resmi ke BitChord.

### 2.6 Lirik (`engine/lyrics`, `media/LyricsProvider`)
- `LyricsService` mencoba penyedia berurutan dan berhenti di hasil pertama yang cocok: **LRCLIB, lalu BetterLyrics, lalu KuGou, lalu NetEase**. Pencarian memakai nama artis lengkap, lalu tiap nama artis terpisah (maks 3). Judul dan artis dibandingkan tanpa huruf besar-kecil dan tanda baca; cukup satu nama artis yang sama untuk diterima (`ARTIST_PARTIAL`).
- Kegagalan jaringan (`IOException`) di penyedia mana pun **tidak menghentikan** penyedia berikutnya. Kegagalan itu hanya membuat hasil "belum pasti", bukan "tidak ada lirik", sehingga tidak di-cache sebagai miss. Ini berlaku juga untuk LRCLIB, yang sebelumnya tidak dibungkus `try` (lihat bagian 5).
- Seleksi kandidat (`LyricsPicker`): judul harus cocok; kandidat dengan selisih durasi <= 3 detik diutamakan dulu, lalu kecocokan artis, lalu selisih durasi terkecil. Kandidat dengan selisih lebih dari 10 detik ditolak. Waktu baris lirik ditentukan oleh versi rekamannya, sehingga durasi yang jauh berbeda berarti lirik telat atau cepat.
- Cache disk di `LyricsCache`. Kuncinya memuat judul, artis, dan durasi (dibulatkan ke detik), karena versi lain dari lagu yang sama punya waktu baris berbeda. Hasil kosong dicache 10 menit.
- Jaringan TIDAK berjalan di dalam kunci. Kunci `CACHE_LOCK` hanya melindungi akses cache. Dulu seluruh pencarian dikunci, sehingga lagu baru menunggu lagu sebelumnya selesai.
- Parser LRC (`LrcParser`): beberapa stempel waktu per baris didukung ([00:10.00][00:50.00]Reff), dan tag `[offset:]` diterapkan ke semua baris. Konversi TTML di `TtmlToLrc`.
- Jam posisi `PlaybackClock` adalah satu sumber untuk semua permukaan. Berhenti saat layar mati, musik dijeda, atau tidak ada konsumen.

### 2.7 Artwork lagu (`media/ArtStore`, `media/ArtworkBrain`, `engine/art/ArtworkPolicy`)
- `ArtStore` memegang satu salinan artwork lagu aktif.
- `ArtworkPolicy` (Java) memutuskan KEEP, RELEASE, atau RECHECK. Tenggang sebelum pelepasan: 10 detik di Low-End, 20 detik saat dijeda, 45 detik saat berjalan. Minimum tahan 15 detik.
- `ArtworkBrain` menjalankan keputusan: `IslandBus.dropMediaArtwork`, lalu `ArtStore.clear`, lalu `dropInstanceArtwork` di listener. Urutan ini penting karena bus memegang referensi bitmap.
- Saat layar hidup lagi, artwork dekode ulang dari `controller.metadata` (`restoreIdleArtwork`).

### 2.8 Notifikasi WhatsApp dan panggilan
- `WhatsAppNotificationListener` menerima notifikasi, mendekode avatar dengan batas px (RGB_565 bila sumbernya opaque, selain itu ARGB_8888), dan mendorong aktivitas ke `IslandBus`.
- `WhatsAppBanner` menampilkan banner. Notifikasi WhatsApp dan notifikasi lain dengan `IslandActivity.WhatsApp` memakai kartu yang sama.
- `CallBanner` dan `CallIsland` menangani panggilan. Panggilan tidak membuka panel expanded.

### 2.9 Panel AI dan agen (`ai/`, `island/AiPanel`)
- `AiSession` mengelola percakapan. `AiClient` dan `ImageClient` memanggil penyedia, dengan jalur cadangan lewat `ApiFailoverPolicy` dan `ModelFallback`.
- Agen kendali HP: `AgentPlanner` menyusun rencana dari model. Loop observasi-tindakan dijalankan `AiSession` dan dibatasi `AgentLoopPolicy` serta `AgentStepGuard`. Pembacaan layar lewat `ScreenReader` dan `ScreenElements`.
- Tindakan perangkat di `DeviceActions`. Perintah shell lewat `ShellPolicy` lalu `system/ShizukuShell`.
- Panel AI hanya tampil di mode expanded dan mengikuti aturan `IslandBus` yang sama.

### 2.10 Shizuku dan shell (`system/`)
- `ShizukuShell.exec` menjalankan perintah lewat `IslandShellUserService` (AIDL `IIslandShellService`). Bila jalur itu gagal, `legacyCaptureResult` dipakai sebagai cadangan. `ShizukuRestart` menangani restart paksa.
- `IslandAssistService`, `IslandAssistSessionService`, dan `IslandAssistRecognitionService` dideklarasikan di manifest sebagai hook asisten sistem. Tidak ada pemanggil di kode aplikasi; ini bukan kode mati, tetapi jalur masuk dari sistem.

### 2.11 Aktivasi dan lisensi (`security/`, `server/`)
- Satu kode akses hanya bisa diaktifkan di satu HP. `ActivationClient` menghubungi server sekali saat kode pertama dimasukkan. Setelah itu aplikasi bekerja offline.
- Server: Cloudflare Worker dengan D1 (`server/worker.js`, `server/schema.sql`). Panduan di `server/PANDUAN-SERVER.md`.

## 3. Keputusan yang sudah diambil
- Rust/JNI dihapus (fix106). Parser lirik tetap penuh di Java. Jangan menghidupkan kembali Rust/JNI.
- Java tidak melakukan alokasi per frame. Keputusan waktu dan kebijakan ada di Java; render di Kotlin.
- Gaya kapsul hanya dari pengaturan pengguna. Deteksi cutout tidak boleh memaksa bentuk (fix253).
- Expand tidak menunggu tutup selesai. Ketukan membalik morph dari posisi sekarang.
- Kode mati dihapus bersama tesnya. Tes yang hanya menguji kode yang tidak dipakai produksi memberi rasa aman yang palsu dan dihapus (fix254).
- Pembatasan BitChord tidak diakali (lihat 2.5).

## 4. Dokumen lain
- `ARSITEKTUR-SEKTOR.md`: ringkasan batas sektor (bagian 1 di sini adalah versi yang lebih lengkap).
- `CHECKPOINT.md`: catatan serah-terima per sesi. Berguna untuk konteks, tetapi bisa usang; verifikasi ke kode.
- `point.md`: catatan perbaikan animasi buka-tutup pada fix141. Sudah usang terhadap kode sekarang; jangan dijadikan acuan.
- `tools/check_project.py`: pemeriksaan statis (sintaks, sinkronisasi peta, paket lama).
- `tools/verify_package.py`: **usang dan gagal dijalankan** pada pohon ini (memakai path `com/android/island` dan pemeriksaan kode lama). Jangan dijadikan dasar keputusan sampai diperbarui atau dihapus oleh user.

## 5. Yang belum dan yang perlu keputusan user

### 5.1 Kode yang hanya dipakai tes (belum dihapus; perlu keputusan)
- `ApiDomainValidator.sectorForUrl`, `AgentIntentClassifier.isDeviceCommand`, `GeminiTaskRouter.inferTask`, `ApiFailoverPolicy.shouldTryNextRoute`: fungsi kebijakan AI yang hanya dipanggil tes. Menghapusnya berarti memutuskan fitur itu tidak dipakai.
- `IslandMotion.DEFAULT_ANIMATION_SPEED`: konstanta yang hanya dipakai tes.
- `WebSearch.NewsBundle.failedFeeds`: dibangun di tiga tempat tetapi tidak pernah dibaca. Menghapusnya menyentuh pemanggil positional dan tes berita.

### 5.2 Perilaku yang belum terverifikasi
- **Sendatan pada animasi pantulan**: penyebab belum dipastikan. Sudah diperiksa dan tidak terbukti: loop equalizer dan progres (sudah di-gate), pemaksaan refresh rate (tidak ada), render effect atau metaball (tidak ada), pembacaan Animatable di composition (aman), pembuatan ulang geometri per frame (hanya saat target berubah). Kandidat yang belum dipastikan: perubahan tinggi jendela overlay setelah grace 1200 ms, dan clip plus shape yang dihitung ulang tiap frame di layer shell. Butuh rekaman frame (`dumpsys gfxinfo framestats` atau Perfetto) saat pantulan.
- Build Gradle, uji di HP, dan pengukuran RAM, CPU, serta baterai dengan `dumpsys meminfo` dan `dumpsys gfxinfo`.
- Avatar WhatsApp masih dirasterisasi di CPU per pesan. Mengganti ke `android.graphics.drawable.Icon` menyentuh sekitar 15 berkas dan belum dilakukan.

### 5.3 Temuan yang sudah diperbaiki (fix254)
- Penyedia LRCLIB melempar `IOException` yang tidak ditangkap, sehingga kegagalan jaringan LRCLIB menghentikan seluruh rantai penyedia lirik (`LyricsService`).
- Pencarian lirik dikunci secara global, sehingga lagu baru menunggu pencarian lagu lama. Kunci hanya melindungi cache sekarang.
- Kunci cache tidak memuat durasi, sehingga versi lagu yang salah bisa tersimpan dan dipakai ulang.
- Seleksi kandidat mengutamakan kecocokan artis di atas kecocokan durasi. Versi dengan artis penuh tetapi durasi beda beberapa detik bisa terpilih dan membuat lirik telat.
- Parser LRC membuang stempel waktu ganda (baris reff hilang atau tampil kotor) dan mengabaikan `[offset:]`.
- `IslandMotionController.expandAllowed`, `discardOutgoing`, dan callback `onCloseSettled` tidak dipakai produksi. Tesnya menguji fungsi mati itu, sehingga tes lulus tanpa membuktikan perilaku nyata. Dihapus, tes ditulis ulang untuk perilaku yang dipakai.
- Komentar yang salah atau usang (angka tick equalizer, ukuran artwork, komentar `whatsappHostWidth` yang menjelaskan kebijakan yang tidak dijalankan) diperbaiki agar sesuai kode.

## 6. Verifikasi
- Statis: `python3 tools/check_project.py` (sintaks tree-sitter, XML, paket lama, dan sinkronisasi peta).
- Peta: `python3 tools/architecture_map.py --check` (exit 1 bila usang) dan `--update` untuk menulis ulang bagian otomatis.
- Kompilasi lirik Java tanpa SDK: butuh stub `org.json`. Error yang tersisa hanya soal pustaka itu.
- Build dan uji sungguhan: Android Studio, lalu uji di perangkat dengan mode Normal dan Low-End.

## 7. Peta berkas (otomatis)

<!-- AUTO:BEGIN -->
_Bagian ini dibuat otomatis oleh `tools/architecture_map.py`. Jangan diedit tangan: jalankan `--update`._

Kolom: berkas, jumlah baris, kalimat pertama komentar header, dan deklarasi tingkat atas. Deklarasi dibaca dari kode, bukan dari komentar.

### Aplikasi utama (Kotlin/Java) (182 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `IslandApplication.kt` | 121 | (tanpa komentar header) | `IslandApplication` |
| `ai/AgentCommandPrefix.kt` | 29 | Decides whether a message is phone control (agent) or ordinary chat. | `AgentCommandPrefix` |
| `ai/AgentGoal.kt` | 174 | The planner (an LLM) can be wrong or verbose, so the stop rule is also derived from the user's own words, with no model call: the LAST verb of the… | `AgentGoal` |
| `ai/AgentIntentClassifier.kt` | 84 | Recognises a plain-language phone-control request ("buka whatsapp lalu buka kontak ummi", "cari di google ...") without needing the explicit ". | `AgentIntentClassifier` |
| `ai/AgentLoopPolicy.kt` | 98 | Decides whether the observe-act loop continues. | `AgentLoopPolicy` |
| `ai/AgentPlanner.kt` | 143 | action, the planner is asked to LOOK AT THE CURRENT SCREEN SNAPSHOT (the same accessibility block the agent itself would see), map what has to be… | `AgentPlanner` |
| `ai/AgentRecoveryPolicy.kt` | 131 | Deterministic recovery guidance shared by every model provider. | `AgentRecoveryPolicy` |
| `ai/AgentReplyPolicy.kt` | 25 | Prevents a generic post-action acknowledgement from replacing a useful explanation. | `AgentReplyPolicy` |
| `ai/AgentStepGuard.kt` | 84 | Every step the model writes a "thought" naming its target, e.g. | `AgentStepGuard` |
| `ai/AgentStepPrompt.kt` | 38 | "check the finish line first, then pick an exact target" routine is identical at every step. | `AgentStepPrompt` |
| `ai/AgentTaskParser.kt` | 74 | Deterministic fast path for a narrow, unambiguous task shape. | `AgentTaskParser` |
| `ai/AiActionProtocol.kt` | 362 | AI-first protocol. | `AiActionProtocol` |
| `ai/AiBasePrompt.kt` | 12 | Built-in chat rules for AI answers: formatting, answer length and downloadable files. | `AiBasePrompt` |
| `ai/AiClient.kt` | 959 | Minimal OpenAI-compatible chat-completions client. | `AiPart`, `ApiChatMessage`, `AiEndpoint`, `AiHttpException`, `GeminiModelDescriptor`, `GEMINI_DEFAULT_MODEL`, `AiClient` |
| `ai/AiCommandRouter.kt` | 437 | Instant device / web / shell command recognized locally (no model call required). | `AiAction`, `AiCommandRouter` |
| `ai/AiComposerActivity.kt` | 329 | Dedicated typing Activity. | `AiComposerActivity` |
| `ai/AiDatabase.kt` | 60 | SQLite database for AI data: chat history (chat_messages), the topic digest (chat_topics) and the encrypted memory (ai_memories). | `AiDatabase` |
| `ai/AiFallbackProfile.kt` | 54 | Explicitly configured cross-provider fallback. | `AiFallbackProfile` |
| `ai/AiFilePickerActivity.kt` | 141 | Proxy activity for the system file picker. | `AiFilePickerActivity` |
| `ai/AiLauncherActivity.kt` | 81 | Transparent one-shot entry point used to summon the AI island. | `AiLauncherActivity` |
| `ai/AiMemoryStore.kt` | 157 | Opt-in local memory in SQLite (table ai_memories). | `AiMemoryStore` |
| `ai/AiSession.kt` | 2772 | (tanpa komentar header) | `NEWS_TRANSLATE_SYSTEM`, `AiSession` |
| `ai/AiTextSelectActivity.kt` | 136 | Layar pemilih teks: jawaban AI tampil di activity yang punya fokus penuh, sehingga seleksi per kata, pegangan seleksi, dan menu Salin bawaan Android… | `AiTextSelectActivity` |
| `ai/ApiDomainValidator.kt` | 240 | Conservative, sector-aware sanity checks for common public API payloads. | `ApiDomainValidator` |
| `ai/ApiFailoverPolicy.kt` | 25 | Pure classification for deciding when to leave one explicitly configured API route. | `ApiFailoverPolicy` |
| `ai/ApiFreshness.kt` | 112 | Reports source-provided time hints and HTTP cache metadata without confusing retrieval time with provider data time. | `ApiFreshness` |
| `ai/ApiPayloadGate.kt` | 152 | Fail-closed gate for responses that are demonstrably unusable. | `ApiPayloadGate` |
| `ai/AppMatcher.kt` | 46 | Finds the installed app a user means by name. | `AppMatcher` |
| `ai/AppSkillContext.kt` | 23 | Builds the per-step app block: bundled app-skill plus the notes learned for that app. | `AppSkillContext` |
| `ai/AppSkillNotes.kt` | 101 | Pure rules for skill memory. | `AppSkillNotePolicy`, `AppSkillNotes` |
| `ai/AppSkills.kt` | 52 | App-skills: short, bundled guidance per Android package (assets/app_skills/<package>.md). | `AppSkills` |
| `ai/AssistantTextFormatter.kt` | 70 | Lightweight, dependency-free spacing cleanup for assistant replies rendered in Compose. | `AssistantTextFormatter` |
| `ai/ChatStore.kt` | 177 | Chat history and the topic digest in SQLite (see AiDatabase). | `ChatStore` |
| `ai/ClickGuard.kt` | 21 | Blocks destructive, financial, or externally sending taps unless the user explicitly asked. | `ClickGuard` |
| `ai/ConfirmPolicy.kt` | 28 | Which actions need the user's explicit "ya" before they run. | `ConfirmPolicy` |
| `ai/DeviceActions.kt` | 1029 | Instant, on-device actions the chat can trigger without ever calling the AI API — the same "Galaxy AI"-style instant command as "buka YouTube" or… | `DeviceActions`, `volume` |
| `ai/DeviceDiagnostics.kt` | 67 | Runs the diagnostics through Shizuku and resolves app names to package names. | `DeviceDiagnostics` |
| `ai/DiagnosticPolicy.kt` | 41 | Which device diagnostics and force-stops the AI may run. | `DiagnosticPolicy` |
| `ai/GeminiTaskRouter.kt` | 90 | Tasks that the current Aether Island client can route to a Gemini API model. | `GeminiTask`, `GeminiTaskRouter` |
| `ai/HumanInput.kt` | 52 | Builds touch input that looks like a finger instead of a script: the point is jittered inside the target, the press has a real hold time, and a… | `HumanInput` |
| `ai/ImageClient.kt` | 104 | Raised with a message already written for the user (see [ImageClient.errorMessage]). | `ImageException`, `ImageClient` |
| `ai/ImageGallery.kt` | 25 | Copies a generated image from the app cache into the user's gallery. | `ImageGallery` |
| `ai/ImageResponseParser.kt` | 25 | Reads the image bytes from a provider's JSON response. | `ImageResponseParser` |
| `ai/InputPicker.kt` | 21 | Picks the text field a "type" action should fill: the message box, not a search bar. | `InputPicker` |
| `ai/IntentResolver.kt` | 277 | Fallback for commands the keyword router did not recognize. | `IntentResolver` |
| `ai/IslandAssistRecognitionService.kt` | 24 | Wajib agar sistem menampilkan aplikasi di daftar asisten digital. | `IslandAssistRecognitionService` |
| `ai/IslandAssistService.kt` | 9 | Registrasi asisten perangkat (Pengaturan > Asisten digital). | `IslandAssistService` |
| `ai/IslandAssistSession.kt` | 24 | Sesi asisten tanpa UI suara dan tanpa Activity penuh. | `IslandAssistSession` |
| `ai/IslandAssistSessionService.kt` | 9 | (tanpa komentar header) | `IslandAssistSessionService` |
| `ai/KeyRing.kt` | 20 | Builds the list of API keys to try: the primary key first, then backups. | `KeyRing` |
| `ai/ModelFallback.kt` | 29 | Reads a "model retired" error from the provider and finds the replacement it names. | `ModelFallback` |
| `ai/ModelPicker.kt` | 100 | Chooses a model from the list a provider returns, without hardcoding names that go stale. | `ModelPicker` |
| `ai/NewsFormatter.kt` | 132 | Deterministic cleanup for RSS news results shown directly to the user (no model rewrite, so nothing can be invented): - GMT/UTC publisher times… | `NewsFormatter` |
| `ai/NoozraNews.kt` | 357 | Current-news source backed by Noozra's documented public per-category RSS feeds. | `NoozraNews` |
| `ai/NotificationDigest.kt` | 35 | Recent WhatsApp messages kept only in memory (not persisted) so the AI can summarise or rank them on request. | `NotificationDigest` |
| `ai/NumberGuard.kt` | 71 | Checks figures in an AI reply against real command output. | `NumberGuard` |
| `ai/PageReader.kt` | 92 | Reads article text and explicit publication metadata from a web page. | `PageReader` |
| `ai/PublicApis.kt` | 403 | Public API candidates from the public-apis directory (MIT, see assets/public_apis_LICENSE.txt). | `PublicApis` |
| `ai/RateLimitPolicy.kt` | 7 | Only classifies a known model tool-call incompatibility; it does not calculate quotas or waits. | `RateLimitPolicy` |
| `ai/ResearchPlanner.kt` | 67 | Plans "cari lebih dalam" (deep research) requests: - [isDeepResearchQuery] detects when the user asks for depth, so the request skips the fast… | `ResearchPlanner` |
| `ai/ScreenElements.kt` | 56 | Numbered, tappable elements of the latest observed screen. | `ScreenElements` |
| `ai/ScreenOcr.kt` | 108 | On-device text recognition (ML Kit, Latin script, bundled model) for screenshots. | `ScreenOcr` |
| `ai/ScreenReader.kt` | 343 | On-demand screen reading for the AI assistant. | `ScreenReader` |
| `ai/ScreenStateAnalyzer.kt` | 41 | Turns the numbered element list into a short navigation hint for the model, so it can tell "I am on the app's main page and can search" from "I am… | `ScreenStateAnalyzer` |
| `ai/ScrollGeometry.kt` | 34 | Pure geometry for scroll gestures, kept free of Android types so it can be unit tested. | `ScrollGeometry` |
| `ai/SearchControlMatcher.kt` | 116 | Decides, from labels only, whether an on-screen control is the app's search entry point. | `SearchControlMatcher` |
| `ai/SearchNavigationPolicy.kt` | 60 | Decides the next navigation move when the agent must reach an app's search UI. | `SearchNavigationPolicy` |
| `ai/SearchQueryPolicy.kt` | 32 | Normalizes web-search queries so the same request is not repeated within one AI turn. | `SearchQueryPolicy` |
| `ai/SecretVault.kt` | 64 | Encrypts small secrets such as API keys with an AES-256-GCM key kept in the Android Keystore. | `SecretVault` |
| `ai/ShellPolicy.kt` | 154 | Guard for AI-originated Shizuku shell commands. | `ShellPolicy` |
| `ai/ShizukuGuard.kt` | 26 | Decides whether a Shizuku-backed setting change may run. | `ShizukuGuard` |
| `ai/SubmitVerifier.kt` | 30 | Proves (or fails to prove) that pressing Enter did something. | `SubmitVerifier` |
| `ai/TapCoordinates.kt` | 17 | Maps a tap requested in model coordinates to real screen pixels. | `TapCoordinates` |
| `ai/UiIconKnowledge.kt` | 74 | Pengetahuan tentang ikon dan tombol di layar Android. | `UiIcon` |
| `ai/UserIntentActionGuard.kt` | 131 | A deterministic second gate between model-proposed actions and device execution. | `UserIntentActionGuard` |
| `ai/WebSearch.kt` | 477 | Free-first web lookup for AI actions: optional Brave context, then DuckDuckGo Lite. | `WebSearch` |
| `core/BuildPolicy.kt` | 13 | Saklar kebijakan build. | `BuildPolicy` |
| `core/Controls.kt` | 660 | Commands the island sends to the system. | `Controls` |
| `core/CutoutProfile.kt` | 93 | Bentuk layar yang dipilih pengguna. | `CutoutProfile` |
| `core/DeviceProfile.kt` | 118 | Renderer budget controlled only by the user's two-position mode switch. | `DeviceProfile` |
| `core/FloatingWindow.kt` | 47 | Persegi panjang jendela dalam piksel layar. | `FloatRect`, `FloatingWindow` |
| `core/GameMode.kt` | 63 | Mode game = HP landscape DAN ada sesi musik (diputar ATAU dijeda). | `GameMode` |
| `core/IslandBus.kt` | 1122 | Central reactive bus for island activities. | `IslandBus`, `IslandUiState` |
| `core/IslandMotionController.kt` | 127 | Unified Animation Controller — the ONE coordination point for every transition between the three island surfaces (Compact Capsule, AI Panel, Music… | `IslandMotionController` |
| `core/IslandType.kt` | 11 | Satu-satunya keluarga huruf di seluruh UI: font sistem (bawaan, sudah ada di perangkat, tanpa memuat berkas font tambahan ke RAM). | `IslandType` |
| `core/Lang.kt` | 15 | App language, shared by composables and services. | `Lang` |
| `core/LyricTiming.kt` | 33 | Pencarian baris lirik berdasarkan posisi pemutaran. | `LyricTiming` |
| `core/Models.kt` | 190 | One earlier message of a chat, shown in the expanded WhatsApp banner. | `WaLine`, `IslandActivity`, `LyricLine`, `IslandState`, `CutoutInfo`, `CutoutType`, `IslandLayout`, `GlassConfig`, `TapAction`, `ExpandStyle` |
| `core/MotionSpeed.kt` | 10 | Pengali kecepatan animasi island. | `ANIMATION_SPEED_BOOST`, `motionSpeed` |
| `core/MusicCardBackdropMath.kt` | 33 | Geometri kartu musik gaya baru, dalam koordinat window overlay (piksel). | `MusicCardBackdropGeometry`, `musicBlurRadiusDp`, `backdropHorizontalInset` |
| `core/OpticalGlassMath.kt` | 102 | Arah cahaya pada kaca, ternormalisasi -1..1 di koordinat layar. | `OpticalTilt`, `safeUnit`, `opticalTiltFromGravity`, `OpticalTiltFilter`, `OpticalGeometry` |
| `core/ScreenState.kt` | 96 | Whether the screen is on. | `ScreenState` |
| `core/UiTexts.kt` | 417 | English text for the visible UI strings, keyed by the Indonesian source text. | `UiTexts` |
| `core/WaHistory.kt` | 36 | Pure helpers for the WhatsApp banner thread view. | `WaHistory` |
| `core/WindowTuning.kt` | 92 | One place for the drawing-window size, so the window (IslandAccessibilityService) and the content that must fit inside it (IslandRoot's WhatsApp… | `WindowTuning` |
| `data/SettingsRepository.kt` | 731 | (tanpa komentar header) | `dataStore`, `SettingsRepository`, `IslandThemeMode`, `IslandSettings`, `secretFrom`, `writeSecret`, `GAME_CAPSULE_MIN_DP`, `GAME_CAPSULE_WIDTH_DEFAULT_DP`, `GAME_CAPSULE_MAX_DP`, `GAME_CAPSULE_HEIGHT_MIN_DP` |
| `engine/art/ArtworkPolicy.java` | 71 | Otak untuk artwork lagu: kapan salinan artwork boleh dilepas dari RAM. | `ArtworkPolicy`, `idleDelayMs`, `decide` |
| `engine/lyrics/LrcParser.java` | 87 | Mengurai teks LRC berstempel waktu menjadi baris terurut. | `LrcParser`, `parse` |
| `engine/lyrics/LyricsCache.java` | 92 | Cache lirik di disk, dibatasi MAX_ENTRIES file. | `LyricsCache`, `hash`, `read` |
| `engine/lyrics/LyricsFetcher.java` | 317 | Mengambil kandidat lirik dari LRCLIB. | `LyricsFetcher`, `lrclib`, `betterLyrics`, `unwrapTtml`, `kugou`, `kugouLrc`, `cleanKugouLrc`, `isCredit`, `stripParenthetical`, `parseObject` |
| `engine/lyrics/LyricsPicker.java` | 73 | Memilih satu kandidat lirik. | `LyricsPicker`, `pick` |
| `engine/lyrics/LyricsService.java` | 110 | Pencarian lirik satu lagu. | `LyricsService`, `init`, `find` |
| `engine/lyrics/TrackIdentity.java` | 129 | Kunci identitas nama lagu dan artis. | `TrackIdentity`, `key`, `cleanTitle`, `cleanArtist`, `same`, `artistNames`, `artistKeys`, `primaryArtist`, `artistMatch` |
| `engine/lyrics/TtmlToLrc.java` | 115 | TTML (format lirik Apple Music) menjadi LRC per baris. | `TtmlToLrc`, `convert`, `parse`, `setFeature`, `textOf`, `collapse`, `parseTimeMs`, `format` |
| `island/AiPanel.kt` | 1454 | (tanpa komentar header) | `AiInk`, `AiSub`, `NeonCyan`, `NeonViolet`, `NeonMagenta`, `NeonGreen`, `NeonBgTop`, `NeonBgDeep`, `NeonSurface`, `NeonSurface2` |
| `island/BannerSwipe.kt` | 35 | The island draws in a narrow, screen-centred overlay window (the "lane"). | `BannerSwipe` |
| `island/CallBanner.kt` | 250 | (tanpa komentar header) | `CallBannerGreen`, `CallBannerRed`, `CallBanner`, `CallBannerButton` |
| `island/CallIsland.kt` | 117 | Expanded card for a phone call: caller, status, and answer/decline buttons. | `CallExpanded`, `CallButton` |
| `island/CallTimer.kt` | 61 | Durasi panggilan yang berjalan. | `CallElapsed`, `formatCallDuration`, `pad2` |
| `island/CodeLyric.kt` | 147 | Pengaturan "Gaya lirik kode". | `CodeLyricStyle`, `CodeLyric`, `withCaretCell`, `rememberCodeTypedLine` |
| `island/CompactIsland.kt` | 554 | (tanpa komentar header) | `CompactIsland`, `EQUALIZER_FALLBACK_COLOR`, `EQ_MIN_VALUE`, `EQ_MAX_VALUE`, `EQ_RAD_PER_MS`, `equalizerTone`, `StatusDot`, `MiniWaveform`, `CAPSULE_DOUBLE_TAP_WINDOW_MS`, `CAPSULE_LONG_PRESS_MS` |
| `island/Companions.kt` | 664 | (tanpa komentar header) | `CompanionTuning`, `SongMood`, `SongMoodClassifier`, `CatMood`, `CAT_PLAYING_MOODS`, `baseCatMood`, `CatCompanion`, `drawCat`, `drawSorban`, `drawCatTears` |
| `island/EqualizerClock.kt` | 89 | SATU sumber tick untuk semua equalizer (MiniWaveform) yang tampil. | `EqualizerClock` |
| `island/ExpandedIsland.kt` | 1535 | (tanpa komentar header) | `OledBlack`, `ExpandedTouchGate`, `islandStaggerIn`, `ExpandedIsland`, `mediaCardMinHeightDp`, `HeartRed`, `MediaExpanded`, `RepeatOneButton`, `ProgressSection`, `PositionAnchor` |
| `island/FluidGlass.kt` | 84 | Bounded artwork/avatar source shared by the expanded card and notification banner. | `ArtBackdrop`, `rememberArtBackdrop`, `FluidGlassBackdrop`, `StaticGlassBackdrop` |
| `island/GameIsland.kt` | 1439 | (tanpa komentar header) | `GAME_EXPANDED_MIN_DP`, `GAME_EAR_DP`, `GameHeartRed`, `GameCapsuleSizing`, `rememberLivePosition`, `GameOutlinedText`, `GameLyricText`, `GameCapsule`, `HangingNotchShape`, `swipeUpToCollapse` |
| `island/IslandJelly.kt` | 35 | Jelly deformation is sampled from the one shared morph spring. | `jellyStretchGain`, `jellyBottomPulse`, `jellySidePulse`, `SHELL_LAG_EXPONENT`, `shellLagProgress`, `shellLagInverse` |
| `island/IslandMotion.kt` | 564 | Motion helpers for the island morph. | `ExpoOut`, `IosEase`, `smooth`, `MORPH_STIFFNESS`, `GEOMETRY_STIFFNESS`, `MORPH_CLOSE_INSET_DP`, `MORPH_CLOSE_SHRINK`, `DEFAULT_ANIMATION_SPEED`, `speedScale`, `jellyDamping` |
| `island/IslandRoot.kt` | 1654 | (tanpa komentar header) | `IslandRoot`, `handleTap`, `WhatsUnreadMarker`, `NotificationBellGlyph`, `BannerHold`, `LandscapeGameCapsuleSlot` |
| `island/LiquidGlass.kt` | 207 | Aksen terang diredupkan agar teks putih di atas gradasi bawah tetap terbaca (kontras ≥ 4.5:1). | `textSafeTint`, `liquidGlass`, `glassFrost`, `waterDropShape`, `WaterDropCapsuleShape`, `iPhoneNotchShape`, `iPhoneNotchEar`, `IPhoneNotchCapsuleShape` |
| `island/LiquidLens.kt` | 16 | Live glass tuning from Settings. | `GlassTuning` |
| `island/LiquidReveal.kt` | 134 | Liquid content switch, modelled on the behaviour of the liquid expansion in Akira's Dynamic Island (MIT-style reference only; this is our own… | `LiquidReveal`, `liquidFlow` |
| `island/LyricSlot.kt` | 23 | The lyric line that is playing right now plus the time window it occupies. | `LyricSlot`, `LYRIC_MAX_EXTRA_LINES`, `lyricExtraLinesFor`, `lyricLineHeightDp` |
| `island/MicroMotion.kt` | 220 | Small, allocation-free motion helpers shared by the expanded island and banners. | `pressScaleWith`, `pressHalo`, `PressIconButton`, `StaggerEase`, `staggerIn`, `enterOnce`, `staticAura` |
| `island/NewPlayerLook.kt` | 164 | Gaya Baru: gradien pemutar, gelombang, dan piringan. | `newStyleGradient`, `newStyleWavesArtwork`, `NewStyleVinylArt`, `drawCoverCrop`, `newStyleOutline` |
| `island/OpticalGlass.kt` | 282 | (tanpa komentar header) | `opticalGlass`, `StaticRimPaint`, `drawStaticRim`, `OpticalLensShader`, `rememberOpticalTilt`, `displayRotation` |
| `island/PlaybackClock.kt` | 338 | SATU sumber posisi pemutaran untuk seluruh komponen (panel expanded, kapsul compact, panel game). | `PlaybackClock`, `rememberPlaybackPosition` |
| `island/SafeImage.kt` | 71 | Painter untuk bitmap yang bisa di-recycle oleh BitmapRelease kapan saja. | `SafeBitmapPainter`, `rememberSafeBitmapPainter` |
| `island/SongGenre.kt` | 76 | Suasana lagu: genre pemutar lebih dulu, lalu genre dari iTunes Search API bila pemutar tidak mengisinya, lalu kata kunci. | `rememberSongMood`, `ItunesGenre` |
| `island/StepTrailModel.kt` | 26 | Turns the chat log lines of one request into steps for the step trail (jejak langkah). | `StepTrailModel` |
| `island/TapRouting.kt` | 31 | Routing of an EXPAND tap on the capsule (pure, unit tested). | `TapRouting` |
| `island/TextOutline.kt` | 131 | Island text, OUTLINE profile: black fill with a white outline, readable on any photo or app behind it. | `OutlineTextFill`, `OutlineTextStroke`, `inkNeedsDarkEdge`, `inkEdgeDp`, `inkTrackingSp`, `OutlinedText` |
| `island/TouchBounds.kt` | 20 | Pengecekan titik di dalam persegi, dipisah dari Android dan Compose supaya bisa diuji di JVM. | `TouchBounds` |
| `island/TouchLight.kt` | 105 | Cahaya lokal di bawah jari. | `TouchLight`, `FADE_MS`, `rememberTouchLight`, `touchLightLayers`, `trackTouchLight`, `touchLightHighlight` |
| `island/UnifiedGlassEngine.kt` | 84 | One material profile per kind of glass surface. | `GlassProfile`, `glassBody`, `glassControl` |
| `island/WaveClock.kt` | 330 | Pengaturan "Ombak musik" dari Settings. | `WaveTuning`, `WAVE_RAD_PER_MS`, `SPIN_WRITE_INTERVAL_MS`, `WaveClock`, `rememberWavePhase`, `buildWavePalette`, `TWO_PI`, `waveAreaPaths`, `drawWaveArea`, `COMET_TEMPO` |
| `island/WhatsAppBanner.kt` | 805 | (tanpa komentar header) | `WhatsAppBanner`, `ThreadLine`, `Avatar`, `BannerActionChip`, `appLabelFor` |
| `island/WhatsAppIcon.kt` | 98 | Launcher icon of the app that posted a notification, used as the card background when a card has no avatar. | `MAX_ICONS`, `iconLock`, `iconCache`, `retireIcon`, `cachedAppIcon`, `appIconBitmap`, `renderAppIcon`, `keepAppIconsFor`, `clearAppIconCache`, `accentForPackage` |
| `media/ArtStore.kt` | 74 | Satu-satunya pemilik referensi artwork sumber per lagu (hasil decode dari media provider). | `ArtStore` |
| `media/ArtworkBrain.kt` | 77 | Kotlin hanya menjalankan keputusan ArtworkPolicy (Java). | `ArtworkBrain` |
| `media/DominantColor.kt` | 170 | Warna dominan artwork untuk accent (gradasi kapsul dan equalizer). | `DominantColor` |
| `media/LyricsProvider.kt` | 32 | Lirik per baris untuk listener. | `LyricsProvider` |
| `motion/simple/SimpleMorphDriver.kt` | 44 | Gerakkan [this] ke [target] memakai [morph]. | `Animatable` |
| `motion/simple/SimpleMotion.kt` | 149 | Mesin animasi "sederhana". | `SimpleMotionDefaults`, `SimpleSpring`, `SimpleMorph`, `SimpleGeometry` |
| `security/AccessGate.kt` | 147 | Access gate DISABLED — always unlocked so the app can be used directly without requiring an access code / kartu akses. | `AccessGate` |
| `security/ActivationClient.kt` | 45 | Mengklaim kode v2 di server aktivasi (satu kali, saat kode dimasukkan). | `ActivationClient` |
| `security/LicenseCodec.kt` | 114 | Pure (Android-free) verifier for admin-issued access codes. | `LicenseCodec` |
| `security/LicensePublicKey.kt` | 16 | Admin PUBLIC key (X.509 SubjectPublicKeyInfo, Base64). | `LICENSE_PUBLIC_KEY_B64`, `ACTIVATION_URL` |
| `service/CallMonitor.kt` | 197 | Izin yang dibutuhkan agar status, nomor, nama, dan jawab/tolak panggilan berfungsi. | `CALL_PERMISSIONS`, `WhatsAppCalls`, `CallMonitor` |
| `service/IslandAccessibilityService.kt` | 2627 | (tanpa komentar header) | `NOTIFICATION_HIDE_MS`, `IslandAccessibilityService` |
| `service/MediaSelectionPolicy.kt` | 52 | Aturan pemilihan sesi media untuk kapsul. | `MediaSelectionPolicy` |
| `service/MusicCardBackdrop.kt` | 218 | Blur latar belakang gaya baru: sub-window kosong di belakang kartu musik yang memakai blur sistem (`setBackgroundBlurRadius`). | `MusicCardBackdrop` |
| `service/OutsideTapPolicy.kt` | 29 | (tanpa komentar header) | `OutsideTapPolicy` |
| `service/PopupGate.kt` | 27 | Aturan kapan notifikasi boleh menyembunyikan kapsul sebentar (mode hanya musik). | `PopupGate` |
| `service/RebindPolicy.kt` | 10 | Retry schedule for binding the notification listener. | `RebindPolicy` |
| `service/WhatsAppNotificationListener.kt` | 1652 | (tanpa komentar header) | `WhatsAppNotificationListener`, `CALL_ANSWER_WORDS`, `CALL_DECLINE_WORDS` |
| `system/IIslandShellService.java` | 133 | Manual Binder interface equivalent to IIslandShellService.aidl so builds work even on toolchains that do not run the AIDL code generator. | `IIslandShellService` |
| `system/IslandShellUserService.kt` | 112 | Runs inside Shizuku's UserService process, which Shizuku starts with shell (or root) identity. | `IslandShellUserService` |
| `system/IslandTerminal.kt` | 80 | Terminal Android yang tidak terlihat pengguna. | `IslandTerminal` |
| `system/ShizukuRestart.kt` | 99 | Hard restart through Shizuku: force-stop this app, then re-grant the accessibility permission that the force-stop revokes, then reopen the app. | `ShizukuRestart` |
| `system/ShizukuShell.kt` | 386 | Executes one policy-validated Android shell command through Shizuku. | `ShizukuShell` |
| `system/ShizukuState.kt` | 100 | (tanpa komentar header) | `ShizukuStatus`, `ShizukuState` |
| `system/StatusBarIconController.kt` | 88 | Shizuku status-bar control aligned with Expressive Cutout 0.3.1-beta. | `StatusBarIconController` |
| `system/TouchStream.kt` | 198 | Posisi jari di seluruh layar, dibaca dari `getevent` lewat Shizuku. | `TouchStream` |
| `ui/AppLinks.kt` | 50 | Tautan resmi pengembang. | `AppLinks` |
| `ui/MainActivity.kt` | 269 | (tanpa komentar header) | `MainActivity` |
| `ui/UiPrefs.kt` | 54 | Tiny UI-only state that must survive a Shizuku hard restart (force-stop): the settings scroll position and the last verified AI connection. | `UiPrefs` |
| `ui/components/PermissionCard.kt` | 170 | Satu izin runtime yang bisa diminta dari kartu ini. | `RuntimePerm`, `runtimePerms`, `RuntimePermissionsCard` |
| `ui/components/UiKit.kt` | 359 | (tanpa komentar header) | `RowPos`, `GroupCard`, `SettingsIconTile`, `SettingsFocusRequest`, `SettingsFocus`, `settingFocus`, `SettingsSectionMembers`, `SectionAutoOpen`, `SettingsRow`, `IslandSwitch` |
| `ui/screens/AccessScreen.kt` | 80 | Shown instead of the app until the admin's code has been accepted (once per phone). | `AccessScreen` |
| `ui/screens/HomeScreen.kt` | 2591 | (tanpa komentar header) | `HomeScreen`, `isLocalAiEndpoint`, `AiDialogKind`, `AiProviderPreset`, `AI_PROVIDER_PRESETS`, `ProviderChip`, `AiTextDialog`, `SettingsTabIntro`, `SliderGroup`, `CollapsibleHeader` |
| `ui/screens/WelcomeScreen.kt` | 380 | (tanpa komentar header) | `WelcomeScreen`, `WelcomeLanguageSwitch`, `WelcomeHero`, `WhatsAppGlyph`, `InstagramGlyph`, `WelcomeLinkCard` |
| `ui/theme/Theme.kt` | 53 | Dark premium palette (original, not a raw copy of reference layout). | `Ui`, `Tile`, `DarkColors`, `DynamicIslandTheme` |
| `util/BitmapRelease.kt` | 281 | Deterministic retirement for app-owned software bitmaps. | `BitmapRelease` |
| `util/BitmapScale.kt` | 49 | One worker-thread scratch set; safe for concurrent artwork/avatar decodes. | `BitmapScaleScratch`, `scaleScratch`, `drawScaled` |
| `util/CutoutDetector.kt` | 113 | Reads the real display-cutout geometry (Android 15+, public API only). | `CutoutDetector` |
| `util/FilePrune.kt` | 16 | Menjaga folder cache tetap kecil. | `FilePrune` |
| `util/HttpGate.kt` | 60 | Masalah yang diselesaikan: pembatalan coroutine TIDAK memutus operasi I/O HttpURLConnection yang sedang blokir (socket java.net bukan interruptible… | `HttpGate` |
| `util/IdleQuietGate.kt` | 31 | Gerbang waktu untuk pemicu idle: pembersihan boleh jalan setelah animasi berhenti dan panel tenang selama [QUIET_MS]. | `IdleQuietGate` |
| `util/IslandDiagnostics.kt` | 262 | In-app diagnostic recorder. | `IslandDiagnostics` |
| `util/NativeTrim.kt` | 235 | Pembersihan memori Island. | `NativeTrim` |
| `util/ResourceGovernor.kt` | 43 | Status sumber daya yang dibaca overlay (mis. | `ResourceGovernor` |

### Tes unit (JVM) (121 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `ai/AgentCommandPrefixTest.kt` | 48 | (tanpa komentar header) | `AgentCommandPrefixTest` |
| `ai/AgentGestureActionTest.kt` | 29 | (tanpa komentar header) | `AgentGestureActionTest` |
| `ai/AgentGoalFinalStageTest.kt` | 24 | (tanpa komentar header) | `AgentGoalFinalStageTest` |
| `ai/AgentGoalKindTest.kt` | 41 | (tanpa komentar header) | `AgentGoalKindTest` |
| `ai/AgentGoalTest.kt` | 84 | (tanpa komentar header) | `AgentGoalTest` |
| `ai/AgentGuardRegressionTest.kt` | 44 | Regressions from the exported chat: the guard stopped "buka kontak ummi faris" at the search box. | `AgentGuardRegressionTest` |
| `ai/AgentIntentClassifierTest.kt` | 30 | (tanpa komentar header) | `AgentIntentClassifierTest` |
| `ai/AgentLoopPolicyStage51Test.kt` | 18 | (tanpa komentar header) | `AgentLoopPolicyStage51Test` |
| `ai/AgentLoopPolicyTest.kt` | 78 | (tanpa komentar header) | `AgentLoopPolicyTest` |
| `ai/AgentPersistenceTest.kt` | 75 | (tanpa komentar header) | `AgentPersistenceTest`, `ScreenElementsTest` |
| `ai/AgentPlannerTest.kt` | 92 | (tanpa komentar header) | `AgentPlannerTest` |
| `ai/AgentRecoveryPolicyTest.kt` | 46 | (tanpa komentar header) | `AgentRecoveryPolicyTest` |
| `ai/AgentReplyPolicyTest.kt` | 23 | (tanpa komentar header) | `AgentReplyPolicyTest` |
| `ai/AgentStepGuardTest.kt` | 60 | (tanpa komentar header) | `AgentStepGuardTest` |
| `ai/AgentStepPromptAppContextTest.kt` | 16 | (tanpa komentar header) | `AgentStepPromptAppContextTest` |
| `ai/AgentStepPromptTest.kt` | 26 | (tanpa komentar header) | `AgentStepPromptTest` |
| `ai/AgentTaskParserStage51Test.kt` | 14 | (tanpa komentar header) | `AgentTaskParserStage51Test` |
| `ai/AgentTaskParserTest.kt` | 34 | (tanpa komentar header) | `AgentTaskParserTest` |
| `ai/AgentUiToolkitParseTest.kt` | 35 | (tanpa komentar header) | `AgentUiToolkitParseTest` |
| `ai/AiActionProtocolTest.kt` | 207 | (tanpa komentar header) | `AiActionProtocolTest` |
| `ai/AiClientEnvelopeTest.kt` | 24 | (tanpa komentar header) | `AiClientEnvelopeTest` |
| `ai/AiClientUrlTest.kt` | 90 | (tanpa komentar header) | `AiClientUrlTest` |
| `ai/AiCommandRouterTest.kt` | 78 | (tanpa komentar header) | `AiCommandRouterTest` |
| `ai/AiFallbackProfileTest.kt` | 40 | (tanpa komentar header) | `AiFallbackProfileTest` |
| `ai/AiGeminiToolPayloadTest.kt` | 38 | (tanpa komentar header) | `AiGeminiToolPayloadTest` |
| `ai/AiNativeToolPayloadTest.kt` | 31 | (tanpa komentar header) | `AiNativeToolPayloadTest` |
| `ai/ApiDomainValidatorTest.kt` | 130 | (tanpa komentar header) | `ApiDomainValidatorTest` |
| `ai/ApiFailoverPolicyTest.kt` | 28 | (tanpa komentar header) | `ApiFailoverPolicyTest` |
| `ai/ApiFreshnessTest.kt` | 57 | (tanpa komentar header) | `ApiFreshnessTest` |
| `ai/ApiPayloadGateTest.kt` | 71 | (tanpa komentar header) | `ApiPayloadGateTest` |
| `ai/AppMatcherTest.kt` | 31 | (tanpa komentar header) | `AppMatcherTest` |
| `ai/AppSkillNotePolicyTest.kt` | 39 | (tanpa komentar header) | `AppSkillNotePolicyTest` |
| `ai/AssistantTextFormatterTest.kt` | 22 | (tanpa komentar header) | `AssistantTextFormatterTest` |
| `ai/ClickGuardTest.kt` | 21 | (tanpa komentar header) | `ClickGuardTest` |
| `ai/ConfirmPolicyTest.kt` | 26 | (tanpa komentar header) | `ConfirmPolicyTest` |
| `ai/DeepSeekProviderTest.kt` | 39 | (tanpa komentar header) | `DeepSeekProviderTest` |
| `ai/DiagnosticPolicyTest.kt` | 45 | (tanpa komentar header) | `DiagnosticPolicyTest` |
| `ai/GeminiModelFilterTest.kt` | 32 | (tanpa komentar header) | `GeminiModelFilterTest` |
| `ai/GeminiOpenAiCompatibleEndpointTest.kt` | 77 | (tanpa komentar header) | `GeminiOpenAiCompatibleEndpointTest` |
| `ai/GeminiTaskRouterTest.kt` | 78 | (tanpa komentar header) | `GeminiTaskRouterTest` |
| `ai/GestureGeometryTest.kt` | 27 | (tanpa komentar header) | `GestureGeometryTest` |
| `ai/HelpQuestionTest.kt` | 18 | (tanpa komentar header) | `HelpQuestionTest` |
| `ai/HumanInputTest.kt` | 43 | (tanpa komentar header) | `HumanInputTest` |
| `ai/ImageClientErrorTest.kt` | 14 | (tanpa komentar header) | `ImageClientErrorTest` |
| `ai/ImageResponseParserTest.kt` | 19 | (tanpa komentar header) | `ImageResponseParserTest` |
| `ai/InAppSearchRoutingTest.kt` | 17 | (tanpa komentar header) | `InAppSearchRoutingTest` |
| `ai/InputPickerTest.kt` | 23 | (tanpa komentar header) | `InputPickerTest` |
| `ai/IntentResolverCommandDetectionTest.kt` | 24 | (tanpa komentar header) | `IntentResolverCommandDetectionTest` |
| `ai/IntentResolverCommandIntentTest.kt` | 36 | (tanpa komentar header) | `IntentResolverCommandIntentTest` |
| `ai/IntentResolverRecoveryTest.kt` | 25 | (tanpa komentar header) | `IntentResolverRecoveryTest` |
| `ai/IntentResolverTest.kt` | 80 | (tanpa komentar header) | `IntentResolverTest` |
| `ai/KeyRingTest.kt` | 22 | (tanpa komentar header) | `KeyRingTest` |
| `ai/KeyRotationTest.kt` | 31 | (tanpa komentar header) | `KeyRotationTest` |
| `ai/LocalHttpUrlTest.kt` | 32 | (tanpa komentar header) | `LocalHttpUrlTest` |
| `ai/ModelFallbackTest.kt` | 38 | (tanpa komentar header) | `ModelFallbackTest` |
| `ai/ModelPickerTest.kt` | 67 | (tanpa komentar header) | `ModelPickerTest` |
| `ai/NewsFormatterTest.kt` | 110 | (tanpa komentar header) | `NewsFormatterTest` |
| `ai/NoozraNewsTest.kt` | 59 | (tanpa komentar header) | `NoozraNewsTest` |
| `ai/NumberGuardTest.kt` | 38 | (tanpa komentar header) | `NumberGuardTest` |
| `ai/OpenAiPayloadTest.kt` | 18 | (tanpa komentar header) | `OpenAiPayloadTest` |
| `ai/PageReaderTest.kt` | 21 | (tanpa komentar header) | `PageReaderTest` |
| `ai/PublicApisTest.kt` | 175 | (tanpa komentar header) | `PublicApisTest` |
| `ai/RateLimitPolicyTest.kt` | 14 | (tanpa komentar header) | `RateLimitPolicyTest` |
| `ai/RebindPolicyTest.kt` | 15 | (tanpa komentar header) | `RebindPolicyTest` |
| `ai/RequestIntentTest.kt` | 24 | (tanpa komentar header) | `RequestIntentTest` |
| `ai/ResearchPlannerTest.kt` | 54 | (tanpa komentar header) | `ResearchPlannerTest` |
| `ai/ScreenElementsSelectTest.kt` | 27 | (tanpa komentar header) | `ScreenElementsSelectTest` |
| `ai/ScreenStateAnalyzerTest.kt` | 29 | (tanpa komentar header) | `ScreenStateAnalyzerTest` |
| `ai/ScrollGeometryTest.kt` | 16 | (tanpa komentar header) | `ScrollGeometryTest` |
| `ai/SearchControlMatcherTest.kt` | 33 | (tanpa komentar header) | `SearchControlMatcherTest` |
| `ai/SearchNavigationPolicyTest.kt` | 70 | (tanpa komentar header) | `SearchNavigationPolicyTest` |
| `ai/SearchQueryPolicyTest.kt` | 25 | (tanpa komentar header) | `SearchQueryPolicyTest` |
| `ai/ShellPolicyTest.kt` | 123 | (tanpa komentar header) | `ShellPolicyTest` |
| `ai/ShizukuGuardTest.kt` | 19 | (tanpa komentar header) | `ShizukuGuardTest` |
| `ai/SubmitVerifierTest.kt` | 26 | (tanpa komentar header) | `SubmitVerifierTest` |
| `ai/TapCoordinatesTest.kt` | 23 | (tanpa komentar header) | `TapCoordinatesTest` |
| `ai/TapFirstResultTest.kt` | 14 | (tanpa komentar header) | `TapFirstResultTest` |
| `ai/UserIntentActionGuardTest.kt` | 48 | (tanpa komentar header) | `UserIntentActionGuardTest` |
| `ai/WebSearchDedupTest.kt` | 78 | (tanpa komentar header) | `WebSearchDedupTest` |
| `ai/WikiRelevanceTest.kt` | 19 | (tanpa komentar header) | `WikiRelevanceTest` |
| `core/CutoutProfileShiftTest.kt` | 54 | cutout. | `CutoutProfileShiftTest` |
| `core/FloatingWindowBoundsTest.kt` | 26 | (tanpa komentar header) | `FloatingWindowBoundsTest` |
| `core/GameModeTest.kt` | 42 | (tanpa komentar header) | `GameModeTest` |
| `core/IslandMotionControllerTest.kt` | 77 | Unified Animation Controller coordination semantics: outgoing-panel snapshot lifecycle, stamp-checked release (stale close callbacks cannot wipe… | `IslandMotionControllerTest` |
| `core/IslandStackGroupingTest.kt` | 30 | (tanpa komentar header) | `IslandStackGroupingTest` |
| `core/LyricTimingTest.kt` | 44 | (tanpa komentar header) | `LyricTimingTest` |
| `core/MotionSpeedTest.kt` | 26 | (tanpa komentar header) | `MotionSpeedTest` |
| `core/MusicCardBackdropMathTest.kt` | 31 | (tanpa komentar header) | `MusicCardBackdropMathTest` |
| `core/NewArtworkStyleTest.kt` | 23 | (tanpa komentar header) | `NewArtworkStyleTest` |
| `core/OpticalEdgeDepthTest.kt` | 24 | (tanpa komentar header) | `OpticalEdgeDepthTest` |
| `core/OpticalGlassMathTest.kt` | 80 | (tanpa komentar header) | `OpticalGlassMathTest` |
| `core/WaHistoryTest.kt` | 47 | (tanpa komentar header) | `WaHistoryTest` |
| `data/SettingsRepositoryInitRaceTest.kt` | 176 | Deterministic regression tests for the SettingsRepository initialization race. | `SettingsRepositoryInitRaceTest` |
| `engine/lyrics/LrcParserTest.java` | 57 | (tanpa komentar header) | `LrcParserTest` |
| `engine/lyrics/LyricsCleanTest.java` | 45 | (tanpa komentar header) | `LyricsCleanTest` |
| `engine/lyrics/LyricsPickerTest.java` | 74 | (tanpa komentar header) | `LyricsPickerTest`, `c` |
| `engine/lyrics/TtmlToLrcTest.java` | 64 | (tanpa komentar header) | `TtmlToLrcTest` |
| `island/BannerSwipeTest.kt` | 38 | (tanpa komentar header) | `BannerSwipeTest` |
| `island/BounceStyleTest.kt` | 47 | (tanpa komentar header) | `BounceStyleTest` |
| `island/CapsuleTransitionTest.kt` | 36 | (tanpa komentar header) | `CapsuleTransitionTest` |
| `island/CloseCoverTest.kt` | 148 | (tanpa komentar header) | `CloseCoverTest` |
| `island/CodeLyricTest.kt` | 42 | (tanpa komentar header) | `CodeLyricTest` |
| `island/ExpandedLyricFitTest.kt` | 47 | (tanpa komentar header) | `ExpandedLyricFitTest` |
| `island/GameCapsuleLyricWidthTest.kt` | 103 | (tanpa komentar header) | `GameCapsuleLyricWidthTest` |
| `island/IslandJellyTest.kt` | 51 | (tanpa komentar header) | `IslandJellyTest` |
| `island/IslandMotionTest.kt` | 243 | Regression checks for the scalar easing used by the capsule open/close choreography. | `IslandMotionTest` |
| `island/LyricExtraLinesTest.kt` | 29 | (tanpa komentar header) | `LyricExtraLinesTest` |
| `island/SongMoodArabicTest.kt` | 21 | (tanpa komentar header) | `SongMoodArabicTest` |
| `island/StepTrailModelTest.kt` | 16 | (tanpa komentar header) | `StepTrailModelTest` |
| `island/TapRoutingTest.kt` | 43 | (tanpa komentar header) | `TapRoutingTest` |
| `island/TouchBoundsTest.kt` | 39 | (tanpa komentar header) | `TouchBoundsTest` |
| `media/DominantColorTest.kt` | 35 | (tanpa komentar header) | `DominantColorTest` |
| `motion/simple/SimpleMotionTest.kt` | 142 | (tanpa komentar header) | `SimpleMotionTest` |
| `security/LicenseCodecTest.kt` | 68 | Vectors made by tools/admin_license.py with a THROWAWAY test key (not the real admin key). | `LicenseCodecTest` |
| `service/MediaSelectionPolicyTest.kt` | 49 | (tanpa komentar header) | `MediaSelectionPolicyTest` |
| `service/OutsideTapPolicyTest.kt` | 35 | (tanpa komentar header) | `OutsideTapPolicyTest` |
| `service/PopupGateTest.kt` | 37 | (tanpa komentar header) | `PopupGateTest` |
| `system/IslandTerminalTest.kt` | 20 | (tanpa komentar header) | `IslandTerminalTest` |
| `ui/UiPrefsTest.kt` | 23 | (tanpa komentar header) | `UiPrefsTest` |
| `util/FilePruneTest.kt` | 29 | (tanpa komentar header) | `FilePruneTest` |
| `util/IdleQuietGateTest.kt` | 24 | (tanpa komentar header) | `IdleQuietGateTest` |

### Tes engine dengan shim JUnit (1 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `tools/engine-tests/com/faris/island/engine/art/ArtworkPolicyTest.java` | 57 | Tes logika murni untuk ArtworkPolicy. | `ArtworkPolicyTest`, `check` |

### Server aktivasi (Cloudflare Worker) (5 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `server/PANDUAN-SERVER.md` | 43 | Server aktivasi Android Island (gratis: Cloudflare Workers + D1) | — |
| `server/schema.sql` | 7 | (tanpa komentar header) | — |
| `server/test_worker.mjs` | 66 | Uji lokal tanpa Cloudflare: node server/test_worker.mjs <PUBLIC_KEY_B64> <KODE_V2> [KODE_FORGED] [KODE_EXPIRED] | — |
| `server/worker.js` | 173 | Server aktivasi Android Island (Cloudflare Workers + D1, paket gratis). | — |
| `server/wrangler.toml` | 12 | Hanya untuk yang memakai CLI (npx wrangler deploy). | — |

### Skrip dan dokumen tools (4 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `tools/architecture_map.py` | 193 | Peta arsitektur otomatis untuk ARCHITECTURE.md. | — |
| `tools/check_project.py` | 75 | Pemeriksaan statis yang bisa dijalankan tanpa Android SDK. | — |
| `tools/engine-tests/README.md` | 10 | Tes engine (Java murni) | — |
| `tools/verify_package.py` | 295 | Offline structural/regression checks for the current Android Island source package. | — |

### Aidl, aset, dan resource XML (21 berkas)

| Berkas | Baris | Peran (komentar header) | Deklarasi utama |
|---|---:|---|---|
| `app/src/main/AndroidManifest.xml` | 184 | (tanpa komentar header) | — |
| `app/src/main/assets/app_skills/com.whatsapp.md` | 6 | WhatsApp (panduan agent) | — |
| `app/src/main/assets/public_apis.txt` | 1064 | (tanpa komentar header) | — |
| `app/src/main/assets/public_apis_LICENSE.txt` | 23 | (tanpa komentar header) | — |
| `app/src/main/res/drawable/ic_app_logo.xml` | 22 | (tanpa komentar header) | — |
| `app/src/main/res/drawable/ic_island.xml` | 10 | (tanpa komentar header) | — |
| `app/src/main/res/drawable/ic_launcher_background.xml` | 10 | (tanpa komentar header) | — |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | 19 | (tanpa komentar header) | — |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | 12 | (tanpa komentar header) | — |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | 6 | (tanpa komentar header) | — |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | 6 | (tanpa komentar header) | — |
| `app/src/main/res/values/music_card_backdrop.xml` | 11 | (tanpa komentar header) | — |
| `app/src/main/res/values/strings.xml` | 8 | (tanpa komentar header) | — |
| `app/src/main/res/values/themes.xml` | 38 | (tanpa komentar header) | — |
| `app/src/main/res/values-en/strings.xml` | 8 | (tanpa komentar header) | — |
| `app/src/main/res/xml/accessibility_service_config.xml` | 13 | (tanpa komentar header) | — |
| `app/src/main/res/xml/backup_rules.xml` | 5 | (tanpa komentar header) | — |
| `app/src/main/res/xml/chat_export_paths.xml` | 4 | (tanpa komentar header) | — |
| `app/src/main/res/xml/data_extraction_rules.xml` | 9 | (tanpa komentar header) | — |
| `app/src/main/res/xml/island_voice_interaction.xml` | 7 | (tanpa komentar header) | — |
| `app/src/main/res/xml/network_security_config.xml` | 13 | (tanpa komentar header) | — |

Total: 334 berkas, 49548 baris (tidak termasuk `build/`, `.gradle/`).
<!-- AUTO:END -->
