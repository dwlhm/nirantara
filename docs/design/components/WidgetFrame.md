# WidgetFrame

Bingkai widget pihak ketiga di grid 2D home, beserta mode edit dan status gagal.

**Yang disediakan pemakai:** `AppWidgetHostView` yang sudah di-bind, posisi sel `(x, y, spanX, spanY)`, batasan provider (`minResize*`, `maxResize*`, `resizeMode`, `targetCell*`), aksi atur ulang dan hapus.

- **Dua tempat widget**, keduanya memakai grid dan aturan yang sama:
  1. *Grid atas*: di bawah header jam, untuk widget umum.
  2. *Di dalam daftar*: widget yang ditempel ke sebuah app (tahan app, lalu ikon widget di baris Atur pada ActionSheet). Widget tampil setelah baris terakhir seksi app itu, atau setelah blok favorit kalau app-nya favorit, sebelum seksi huruf berikutnya. Wave rail melompat ke seksi itu seperti biasa, dan widget ikut terlihat.
  - Tidak ada widget di popup, sheet, atau lapisan lain.
- **Grid:**
  - 4 kolom dengan gutter `space-2`. Tinggi baris sama dengan lebar kolom.
  - Widget menempati persegi panjang sel, dan dua widget tidak pernah berbagi sel.
  - Tidak ada baris kosong yang tergambar. Baris yang kosong karena widget dihapus atau dipindah dipadatkan saat mode edit selesai: widget di bawahnya naik, kolom, ukuran dan urutannya tetap.
- **Diam:** hanya konten di dalam `radius-lg`, tanpa border dan tanpa bayangan.
- **Mode edit** dimulai dengan menahan widget:
  - Titik `outline` 4dp di setiap persilangan sel.
  - **Saat di-drag tidak ada handle resize.** Widget yang dipegang mengikuti jari dengan `shadow-lift`, dan widget lain turun ke `opacity-dimmed`.
  - **Slot terdekat yang valid di-highlight** sebagai ghost `arus-tint` dengan garis `arus` 2dp. Ghost selalu menempel ke sel. Kalau sel tepat di bawah jari tidak bisa dipakai (tidak muat), ghost pindah ke slot valid terdekat.
  - **Reflow langsung:** selama ghost berada di sebuah slot, widget lain langsung berpindah ke posisi akhirnya dengan `spring-settle`, jadi layout hasil akhirnya sudah terlihat sebelum dilepas. Widget yang tidak bertabrakan tetap di tempatnya. Widget yang bertabrakan pindah ke slot kosong terdekat dari posisi asalnya, dan urutannya stabil.
  - Lepas jari: widget mendarat di ghost, dan layout reflow menjadi layout tersimpan.
- **Resize** (hanya setelah widget dilepas dan masih terpilih, tidak pernah saat di-drag):
  - Widget terpilih diberi ring `arus` 2dp. Ketuk di luar untuk selesai.
  - Handle pil `kunyit` 6 × 28dp, hanya di sisi yang diizinkan `resizeMode`.
  - Label `numeric` "W × H sel" di atas isian `kunyit`.
  - Ukuran tidak bisa melewati `minResize*`/`maxResize*` kecuali setelan "izinkan di bawah minimum" aktif.
- **Ukuran yang dilaporkan:** lebar dan tinggi persegi panjang sel dalam dp, lewat `updateAppWidgetSize(Bundle, List<SizeF>)` untuk potret dan lanskap.
- **Gagal dimuat:** ikon `widgets`, kalimat `body` berisi nama widget, petunjuk `caption`, dan aksi "Atur ulang" berwarna `arus`.
- **Jangan:**
  - Memberi border `primary` di mode edit.
  - Menengahkan widget secara vertikal dalam baris.
  - Menampilkan kotak kosong saat widget gagal.
