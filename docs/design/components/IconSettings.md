# IconSettings

Pengaturan › Tampilan › Ikon dan pemilih ikon per app. Mengatur cara ikon app, folder dan shortcut digambar; ukurannya selalu 40dp.

**Yang disediakan pemakai:** bentuk ikon, ikon bertema, icon pack terpasang dan yang dipilih, ikon pilihan per app, sembunyikan ikon.

- **Bentuk:** grid 3 × 2 pratinjau 40dp, masing-masing tombol radio dengan label `caption`: Bawaan (mask sistem, diberi garis tepi), Lingkaran, Kotak, Cookie 4, Cookie 7, Lengkung. Pratinjau terpilih berisi `arus`, lainnya `ink-muted` 35%.
  - Ikon adaptif dipotong ulang dari lapisan latar dan depannya. Ikon lama tanpa lapisan diletakkan di atas putih di dalam bentuk.
- **Icon pack:** baris yang membuka dialog radio "Tidak ada" plus pack terpasang (standar ADW, `appfilter.xml`). Tanpa pack terpasang barisnya nonaktif dengan keterangan "Belum ada icon pack terpasang".
  - Ikon dari pack digambar seperti desainnya; bentuk dan tema hanya berlaku untuk ikon pack yang adaptif.
  - App yang tidak ada di pack memakai `iconback`, `iconmask`, `iconupon` dan `scale` dari pack, atau ikonnya sendiri kalau pack tidak mendefinisikannya.
- **Ikon bertema:** saklar. Memakai lapisan monochrome app (Android 13+) berwarna `arus` di atas `arus-tint`; app tanpa lapisan itu tetap berwarna aslinya. Di bawah Android 13 saklarnya nonaktif dengan keterangan.
- **Sembunyikan ikon:** saklar. Lihat AppRow, bagian Ikon.
- **Pemilih ikon (sheet, dibuka dengan mengetuk ikon di kepala ActionSheet):**
  - Judul "Ikon <app>", baris "Ikon asli" (ikon restore) untuk kembali ke ikon app atau pack.
  - Pilihan pack sebagai chip kalau ada lebih dari satu, lalu field "Cari ikon" yang mencocokkan setiap kata dengan nama drawable.
  - Grid 5 kolom lingkaran `surface-raised`, ikon 36dp, dimuat hanya yang terlihat (pack bisa berisi ribuan ikon). Ikon terpilih `arus-tint`. Nama ikon dibacakan TalkBack.
- **Jangan:** mengubah ukuran ikon (baris, rail dan widget dihitung dari 40dp), atau menaruh ikon pack di atas latar putih.
