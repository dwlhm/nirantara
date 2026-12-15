# SpacePill

Pil di kanan bawah home: ikon space aktif dan tombol cari. Satu-satunya kontrol tetap di layar diam; ia menggantikan tombol cari yang dulu berada di bawah rail, jadi *Zero-Pixel Idle Rule* tetap terjaga (navigasi inti, bukan elemen idle). Spec perilaku: doc Spec Spaces Nirantara.

**Yang disediakan pemakai:** space aktif (ikon, nama), daftar space, status titik notifikasi space lain, aksi buka pengalih, cari, Space baru dan Atur space.

- **Pil:**
  - Tinggi 44dp, `surface-raised`, `radius-full`, `shadow-lift` ringan. Margin kanan `space-3`, bawah 20dp di atas inset navigasi. Padding kiri 6dp.
  - Tombol space 40 × 44dp: lingkaran 32dp `arus-tint` berisi ikon space 18dp `arus`. `contentDescription` "Ganti space, sekarang <nama>".
  - Tombol cari 48 × 44dp: ikon 20dp `ink`. `contentDescription` "Cari".
  - Titik space lain: 8dp `kunyit` dengan cincin 2dp warna pil, di kanan atas lingkaran. Hanya kalau space aktif menyalakan "Titik space lain" dan ada app di luar space itu yang punya notifikasi.
  - Disembunyikan selama pencarian, sheet, pengaturan, layar space atau edit widget menutupi home. Tetap tampil selama pengalih terbuka.
  - Daftar diberi padding bawah 80dp dan rail berhenti 68dp dari bawah, supaya baris terakhir dan huruf terakhir tidak pernah tertutup pil.
- **Pengalih (popup, tanpa scrim):**
  - Lebar 224dp, `surface-raised`, `radius-md`, padding `space-2`, 8dp di atas pil, rata kanan dengan pil.
  - Label `caption` "Pindah space", lalu satu baris 48dp per space: lingkaran 32dp (space aktif `arus-tint` + ikon `arus`, lainnya `surface` + `ink-muted`), nama satu baris dipotong "…", centang `arus` di space aktif. Biasa tanpa nama memakai "Biasa".
  - Garis `hairline`, lalu dua tombol ikon berdampingan tanpa label, masing-masing 40dp `surface` `radius-sm`: Space baru (+) dan Atur space (tune).
  - Tutup dengan mengetuk di luar popup.
- **Lihat semua app:** di space yang mematikan daftar A–Z, satu baris setelah Favorit: lingkaran `surface-raised` dengan ikon grid `arus`, judul "Lihat semua app", caption `ink-muted` "<N> app disembunyikan di <space>". Ketuk menampilkan A–Z sementara; berakhir saat pindah space.
- **Jangan:** menaruh jumlah app atau isi daftar di baris pengalih (sudah dicoba, tidak berguna), memindah space otomatis, atau memakai scrim di belakang popup.
