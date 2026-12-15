# PinItemSheet

Sheet yang muncul saat app lain meminta "Tambahkan ke layar utama" (`PinItemActivity`). Sheet tampil di atas app itu, jadi pengguna tidak dibawa ke layar utama.

**Yang disediakan pemakai:** jenis permintaan (shortcut atau widget), nama item, app asalnya, pratinjau, dan aksi tambah atau batal.

- **Wadah:** sheet `surface` dengan sudut atas `radius-lg`, sama seperti ActionSheet. Latar di belakangnya hanya `scrim` sheet; app peminta tetap terlihat.
- **Isi, dari atas:**
  - Label seksi "Shortcut baru" atau "Widget baru".
  - Widget: pratinjau dari pembuatnya di bingkai `surface-raised` dengan `radius-lg`, tinggi 96–200dp.
  - Nama item dalam `title`, lalu "Dari <app>" dalam `caption` `ink-muted` kalau nama app bisa dibaca. Shortcut menampilkan ikonnya 40dp di kiri nama.
  - Petunjuk tempatnya: "Tampil di Favorit di layar utama" atau "Tampil di bawah jam di layar utama". Kalau ada yang gagal, baris ini berganti menjadi pesannya dalam `ink`.
  - Dua tombol setinggi `space-12`, `radius-sm`, di zona jempol: "Batal" tanpa isian di kiri, tombol utama berisi `kunyit` dengan teks `on-kunyit` di kanan ("Tambah ke favorit" atau "Tambah widget"). Selama proses berjalan, tombol utama `opacity-disabled`.
- **Tujuan:** shortcut masuk ke Favorit, widget ke grid atas di sel kosong terdekat dengan ukuran awal dari pembuatnya. Tidak ada pilihan tempat lain.
- **Izin widget:** kalau Android meminta izin membuat widget, dialog sistem muncul di atas sheet. Kalau ditolak, sheet tetap terbuka dengan pesan "Izin widget tidak diberikan, jadi widget belum ditambahkan."
- **Widget lain sedang ditambahkan dari layar utama:** tombol utama menampilkan pesan "Widget lain masih sedang ditambahkan. Selesaikan dulu, lalu coba lagi." Permintaan pin yang lebih lama tidak pernah memblokir yang baru.
- **Selesai:** sheet tertutup dengan toast "Ditambahkan ke favorit" atau "Widget ditambahkan". Shortcut yang sudah ada di Favorit tidak digandakan dan tidak dilepas.
- **Konfigurasi widget tidak dibuka** saat menambah dari app lain; app peminta yang mengaturnya.
