# AppRow

Satu baris app di favorit dan di daftar semua app, beserta huruf seksinya.

**Yang disediakan pemakai:** ikon adaptif app (40dp), label (asli atau hasil rename), status notifikasi, aksi tap / tahan / geser kanan.

- **Tata letak:**
  - Tinggi minimal `space-12`. Padding `space-1` × `space-3`, ikon ke label `space-3`.
  - Label memakai gaya `label` berwarna `ink`, dengan bayangan teks lembut bila berada di atas wallpaper.
- **Status:**
  - Ditekan: isian `surface-raised` dengan `radius-sm`.
  - Fokus D-pad/keyboard: ring `arus` 2dp.
  - Ada notifikasi: titik `kunyit` 8dp di kanan atas ikon, dengan cincin warna `ground` 2dp. Badge tidak berisi angka.
- **Huruf seksi:** gaya `rail` berwarna `arus`, sejajar dengan kolom ikon. Ini kelanjutan visual dari rail.
- **Gestur:** tap membuka app. Tahan membuka ActionSheet. Geser ke kanan membuka ShortcutPopup.
- **Jangan:** memberi kotak latar pada label di atas wallpaper, atau memakai warna aksen untuk ripple.
