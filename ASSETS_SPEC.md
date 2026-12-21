# POP (`com.pop.notes`) — Spesifikasi Aset (Strict Pipeline)

Proyek ini mengikuti aturan pembagian format aset ketat agar ringan, konsisten dengan estetika **Monochrome Editorial ASCII**, dan mudah diperbarui saat onboarding ke **ArtDock**.

---

## 1. Vector / SVG (Android Vector Drawables) — *Sudah Dibuat*
Lokasi: `app/src/main/res/drawable/ic_pop_*.xml` (`24dp × 24dp`, single-path monokrom `#FFFFFF`, di-tint dinamis via `PopTheme.colors`):
- `ic_pop_note.xml` — Dokumen catatan
- `ic_pop_bell.xml` — Pengingat / alarm
- `ic_pop_archive.xml` — Arsipkan catatan
- `ic_pop_unarchive.xml` — Pulihkan dari arsip
- `ic_pop_search.xml` — Pencarian
- `ic_pop_add.xml` — Tambah baru
- `ic_pop_check.xml` — Selesai
- `ic_pop_snooze.xml` — Tunda
- `ic_pop_repeat.xml` — Pengulangan
- `ic_pop_delete.xml` — Hapus
- `ic_pop_pin.xml` — Sematkan
- `ic_pop_back.xml` — Kembali
- `ic_pop_theme.xml` — Toggle Dark / Light
- `ic_pop_line_link.xml` — Tautan baris catatan ke pengingat
- `ic_pop_close.xml` — Tutup
- `ic_pop_warning.xml` — Status error / peringatan izin

Ikon aplikasi adaptif (**POP 4-point halftone spark**):
- `app/src/main/res/drawable/ic_launcher_background.xml` (`108dp × 108dp`, latar `#141514` + dot-matrix grid `#2A2C28`)
- `app/src/main/res/drawable/ic_launcher_foreground.xml` (`108dp × 108dp`, simbol 4-point halftone POP spark dalam safe zone `24..84`)
- `app/src/main/res/drawable/ic_launcher_monochrome.xml` (`108dp × 108dp`, versi satu warna `#FFFFFF` untuk Material You themed icons Android 13+)
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml`

Wordmark & Dense Halftone ASCII (`Compose`):
- `app/src/main/java/com/pop/notes/ui/components/AsciiArt.kt` — `DenseAsciiArt` (renderer karakter berbasis densitas + ambient breathing), `PopDenseAsciiArt` (lonceng, catatan, arsip, pencarian, backdrop splash), dan `PopAsciiLogo` (wordmark `POP` dot-matrix `25×7` dinamis mengikuti `rememberAnimatedPopColors`).

---

## 2. PNG / WebP (Tekstur & Artwork Raster Kompleks)
- **Dibuat otomatis (ikon resmi ArtDock):** `docs/assets/pop-icon-512.png` (`512 × 512 px`, PNG-32, latar `#141514` + dot-matrix grid + 4-point halftone POP spark `#E6E6E1` / `#F2F2ED`).
- **Dibuat otomatis (tekstur aplikasi):** `app/src/main/res/drawable-nodpi/bg_paper_grain.png` (`256 × 256 px`, PNG-32 RGBA, tileable, noise monokrom halus dengan alpha rendah 8–22). Dilapiskan secara berulang (`TileMode.Repeated`) di `PopDotMatrixBackdrop`.
- **Fallback prosedural:** Jika decoding PNG gagal pada perangkat tertentu, `PopDotMatrixBackdrop` tetap merender dot-matrix grid editorial via Compose `Canvas`.

### Spesifikasi Manual Opsional (untuk Upgrade Artwork & Onboarding ArtDock)
| Aset | Dimensi | Format | Lokasi / Kegunaan |
| :--- | :--- | :--- | :--- |
| Hi-Res App Icon (Play / ArtDock) | `512 × 512 px` | PNG (tanpa alpha / latar `#141514`) | Listing toko / ArtDock |
| Feature Graphic Banner | `1024 × 500 px` | PNG / WebP (lossless) | Header halaman ArtDock |
| Custom Hero Artwork (ASCII Folder) | `1080 × 1080 px` | WebP (alpha, ~60–120KB) | `res/drawable-nodpi/hero_ascii_folder.webp` (opsional mengganti artefak ASCII teks di Splash/Empty state) |
| Custom Paper Grain HD | `512 × 512 px` | PNG-32 (tileable) | `res/drawable-nodpi/bg_paper_grain.png` |
| Screenshot Showcase (4–6 file) | `1080 × 2400 px` | PNG / WebP | Galeri onboarding ArtDock |

---

## 3. Native Styling (Jetpack Compose)
- Kartu (`PopCard`), border 1px, corner brackets, tombol (`PopButton`), badge (`PopBadge`), input (`PopTextField`), segmented bar (`PopSegmentedControl`), divider (`PopDivider`).
- Semua warna, tipografi, spacing, dan radius bersumber dari **`PopTokens.kt`**.

---

## 4. Stateful Animations (Compose `Canvas` + `Animatable` + `withFrameNanos`)
Lokasi: `app/src/main/java/com/pop/notes/ui/components/AsciiMotion.kt`
- `PopDotMatrixBackdrop` — Dot-matrix grid + tekstur grain berulang dalam satu pass ringan.
- `AsciiDisintegrationOverlay` — Disintegrasi partikel karakter ASCII (`#`, `@`, `%`, `=`, `-`, `:`, `.`) saat catatan diarsipkan atau pengingat diselesaikan. Hanya aktif saat ada partikel hidup (nol biaya GPU saat idle / scrolling `LazyColumn`).
- `PopSplashOverlay` — Intro monokrom `900ms` dengan frame jendela bertitik & matriks folder ASCII (tap untuk skip).
- `PopAsciiSpinner` — Spinner karakter braille monospace (`⠋⠙⠹⠸⠼⠴⠦⠧⠇⠏`).
- `Modifier.popErrorShake` — Getaran horizontal teredam saat validasi form gagal.
