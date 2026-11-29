# DESIGN_RULES — Mihon Glass (fork app.mihonglass)

Dokumen ini adalah sumber kebenaran untuk semua pekerjaan UI di fork ini.
Sebelum mengubah UI apa pun, baca file ini dan ikuti token + aturan kerasnya.

## Anchor

- **Basis: Material You (Material 3 Expressive)** — anchor bawaan Android, sesuai
  `anchors.md` skill `ui-android` (rshzrh). Mihon upstream sudah memakai
  `MaterialExpressiveTheme` + 15 color scheme di
  `app/src/main/java/eu/kanade/presentation/theme/TachiyomiTheme.kt`; semua itu
  dipertahankan apa adanya. Warna selalu dari `MaterialTheme.colorScheme`
  (termasuk Monet/dynamic color), tidak ada palet baru.
- **Aksen: Liquid Glass (Kyant0 Backdrop)** — HANYA untuk *chrome* aplikasi:
  - bottom navigation bar melayang (HP),
  - top bar / search bar melayang (pekerjaan lanjutan, belum di fork ini),
  - sheet / dialog melayang (pekerjaan lanjutan, belum di fork ini).
- Library: `io.github.kyant0:backdrop:2.0.1` + `io.github.kyant0:shapes:1.2.1`
  (entry catalog: `kyant-backdrop`, `kyant-shapes` di `gradle/libs.versions.toml`).

## Token

### Shape (dipasang eksplisit di `BaseTachiyomiTheme` via `MaterialExpressiveTheme`)

| Token | Nilai |
|---|---|
| `MaterialTheme.shapes.extraSmall` | 4.dp |
| `MaterialTheme.shapes.small` | 8.dp |
| `MaterialTheme.shapes.medium` | 12.dp |
| `MaterialTheme.shapes.large` | 16.dp |
| `MaterialTheme.shapes.extraLarge` | 28.dp |
| Capsule chrome (bottom bar, indikator aktif) | `com.kyant.shapes.Capsule()` |

### Spacing (Material You anchor)

xs 4 · sm 8 · md 12 · lg 16 · xl 20 · 2xl 24 · 3xl 32 · 4xl 40 · 5xl 48 (dp).
Nilai spesifik komponen glass tinggal di `GlassTokens`
(`eu.kanade.presentation.components.glass.GlassTokens`), bukan menyebar di composable.

### Motion

- Skema tema: `MotionScheme.expressive()` (spring Material 3 Expressive).
- Token durasi Material 3: short2 100ms (state kecil), medium2 300ms (layout,
  termasuk show/hide bottom bar), long1 450ms (sheet).
- Easing layout: `MotionTokens.EasingEmphasizedCubicBezier` (0.2, 0, 0, 1).
- Press feedback chrome glass: spring `dampingRatio = 0.5`, `stiffness = 300`
  (pola Kyant catalog — press squish), bukan tween linear.

### Glass (komponen di `eu.kanade.presentation.components.glass`)

| Token | Nilai |
|---|---|
| Tinggi bottom bar | 64.dp |
| Margin horizontal bottom bar | 16.dp |
| Jarak bawah bottom bar (di luar inset navigation bar) | 12.dp |
| Padding dalam bar | 4.dp |
| Tinggi indikator item aktif | 56.dp |
| Ukuran ikon item | 24.dp |
| Blur backdrop | 8.dp (mengikuti catalog LiquidBottomTabs) |
| Lens refraction height / amount | 24.dp / 24.dp (bar, selalu penuh), lensa geser 10.dp / 14.dp × press progress (chromatic aberration ON) |
| Tint permukaan glass | `surface` @ alpha 0.4 |
| Tint indikator aktif | `primaryContainer` @ alpha 0.55 (hanya fallback API < 31) |
| Shadow / inner shadow | `Shadow(radius = 24.dp)`, `InnerShadow(radius = 8.dp)` (GlassSurface); lensa geser: `Shadow(alpha = pressProgress)`, `InnerShadow(radius = 8.dp × pressProgress)` |

Urutan effects wajib: `vibrancy()` → `blur()` → `lens()` (colorFilter → blur → lens).

### Bottom nav = pola LiquidBottomTabs catalog (pengecualian terdokumentasi)

Sejak ronde 2 (versi `0.21.3-glass.2`), bottom navigation HP adalah port
setia komponen `LiquidBottomTabs` + `LiquidBottomTab` dari catalog Kyant0
Backdrop 2.0.1 — ini **pengecualian resmi** dari aturan token ronde 1
("satu backdrop per layar" dan "angka glass hanya di `GlassTokens`"):

- **Dua backdrop**: konten tab (backdrop layar) + `tabsBackdrop` (salinan
  baris tab bertint aksen yang direkam sendiri). Lensa geser membaca
  `rememberCombinedBackdrop(keduanya)`, sehingga ikon+label di bawah
  lensa ikut terdistorsi — bukan cuma konten di belakang bar.
- **Angka refraksi & fisika diambil utuh dari catalog**, bukan dari
  `GlassTokens`: lens bar 24/24 dp penuh; lens lensa 10/14 dp × press
  progress + `chromaticAberration = true`; `pressedScale = 78/56`;
  spring `DampedDragAnimation` catalog (value 1/1000, scaleX 0.6/250,
  scaleY 0.7/250, press 1/1000) termasuk stretch berbasis velocity
  (`velocity/10`, faktor 0.75/0.25, clamp ±0.2); skala tab saat ditekan
  `lerp(1, 1.2, pressProgress)`; panel bergeser maks 4.dp mengikuti drag
  (`EaseOut`). File port: `DampedDragAnimation.kt`,
  `InteractiveHighlight.kt`, `DragGestureInspector.kt` di package
  `eu.kanade.presentation.components.glass` — jangan "dirapikan" ke
  token tanpa membaca catalog aslinya dulu.
- **Yang diganti dari catalog hanya warna**: aksen biru hardcoded
  catalog → `MaterialTheme.colorScheme.primary`; warna container
  catalog → `surface` @ 0.4; warna isi lensa (hitam/putih 0.1) mengikuti
  `isSystemInDarkTheme()`. Alasan: 15 color scheme Mihon harus tetap
  benar (aturan keras 8 tetap berlaku penuh).
- Kontrak ke `HomeScreen` tidak berubah: `LiquidGlassNavItem`
  (icon/label/selected/badgeCount/onClick). Tap ditangani clickable
  item; drag lensa memanggil `onClick` item tujuan hanya bila seleksi
  eksternal belum berubah (guard anti-reselect di
  `LiquidGlassNavigationBar.kt`).
- Fallback API < 31 tetap desain ronde 1 (kapsul M3 + pill
  `primaryContainer`).

## Aturan keras

1. **Glass HANYA untuk chrome.** Dilarang memakai `drawBackdrop`/blur/lens pada
   kartu konten, cover manga, list item, atau permukaan baca. Konten selalu
   Material 3 biasa.
2. **Tidak ada gradient ungu→pink** (dan keluarga indigo→ungu, ungu→fuchsia,
   `Brush.linearGradient`/`sweepGradient` dekoratif apa pun) di kode baru.
3. **Tidak ada nilai dp/warna hardcoded di composable baru.** Spacing/radius dari
   token di atas (`MaterialTheme.shapes`, `GlassTokens`), warna dari
   `MaterialTheme.colorScheme`. Literal hanya boleh di file token/tema.
4. **Satu backdrop per layar.** Konten tab adalah sumber backdrop
   (`Modifier.layerBackdrop` pada container konten); semua permukaan glass di
   layar itu membaca backdrop yang sama. Satu-satunya pengecualian: bottom
   nav pola LiquidBottomTabs menambah `tabsBackdrop` internalnya sendiri
   (lihat bagian "pengecualian terdokumentasi" di atas).
5. **Fallback wajib aman di minSdk 26.** `blur()` butuh API 31+, `lens()` butuh
   API 33+ (keduanya no-op otomatis di library). Bila `isRenderEffectSupported()`
   false atau backdrop null, komponen glass WAJIB render surface Material 3
   semi-transparan biasa — tidak boleh crash, tidak boleh layar kosong.
6. **Perilaku navigasi tidak berubah.** Logika tab, badge, `BackHandler`,
   shortcut/deeplink, search, dan show/hide bottom bar mengikuti `HomeScreen`
   upstream persis. Layout lebar (NavigationRail) tetap `NavigationSuiteScaffold`
   upstream; glass hanya menggantikan `NavigationBar` di HP.
7. Touch target item navigasi ≥ 48.dp; ikon dekoratif `contentDescription = null`
   hanya bila item induknya punya label teks/semantics.
8. Tema bawaan (15 color scheme + Monet) dan dark/AMOLED tidak boleh dihapus
   atau diganti nilainya oleh pekerjaan glass.
