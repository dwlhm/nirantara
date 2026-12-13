# WaveRail

Rail huruf di tepi layar untuk melompat ke bagian daftar app dengan satu jempol. Ini komponen tanda tangan Nirantara.

**Yang disediakan pemakai:** daftar item rail (favorit, huruf yang punya app, `#`, cari, pengaturan), sisi rail (kiri atau kanan), callback pilih huruf, callback aksi, dan status haptic.

**Anatomi**
- Item huruf memakai gaya `rail` dengan warna `ink-muted`. Item aksi memakai ikon Material Symbols 20dp.
- Huruf aktif tampil di puncak gelombang dengan warna `kunyit`.
- Bubble berukuran 56dp: `surface-raised` dengan `shadow-lift`, berisi huruf bergaya `rail-crest` berwarna `ink`, posisinya `space-3` di luar puncak.

**Perilaku** (wajib, dan diverifikasi oleh property test):
- **Bentuk gelombang:** pergeseran horizontal `−maxDx · w(u)`, dengan `w(u) = (1 − u²)²` untuk |u| < 1 dan `u = (posisi huruf − jari) / R`, R = 3,5 tinggi huruf.
- **Efek lensa vertikal:** `spread · h · g(u)`, dengan `g(u) = 1,5 · u · (1 − u²)²`. Fungsi ini ganjil dan bernilai 0 tepat di jari, jadi tidak ada lompatan. Turunan posisi tergambar terhadap indeks ≥ 1 − 1,2/3,5 > 0, jadi urutan huruf tidak pernah tertukar.
- **Pemilihan:** huruf aktif = huruf dengan posisi *tergambar* terdekat ke jari. Huruf baru menggantikan yang lama hanya jika lebih dekat 0,15 h.
- **Haptic:** satu tick setiap huruf aktif berganti.
- **Garis fokus:** daftar di-scroll sampai header bagian aktif berada setinggi jari, dibatasi 35%–75% tinggi layar (zona jempol satu tangan). Jangan menaruhnya di atas layar.
- **Aksi:** huruf memilih saat disentuh. Aksi (cari, pengaturan) dijalankan saat jari dilepas di atasnya.
- **Gerak:** posisi puncak mengikuti jari dengan `spring-snap`. Muncul dan hilangnya gelombang memakai `spring-glide`. Dengan reduced motion, gelombang horizontal dimatikan.

**Jangan**
- Memakai fungsi tanda `sign(Δy)` untuk pergeseran vertikal, karena menghasilkan lompatan 2 × spread di tengah huruf.
- Melakukan hit-test di sel yang belum digeser.
- Menaruh emoji sebagai item rail.
