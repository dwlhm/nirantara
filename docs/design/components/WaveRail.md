# WaveRail

Rail huruf di tepi layar untuk melompat ke bagian daftar app dengan satu jempol. Ini komponen tanda tangan Nirantara.

**Yang disediakan pemakai:** daftar item rail (favorit, huruf yang punya app, `#`, Nirantara), sisi rail (kiri atau kanan), callback pilih huruf, callback cari, dan status haptic.

**Anatomi**
- Item huruf memakai gaya `rail` dengan warna `ink-muted`. Favorit memakai ikon ★ di ujung atas; seksi Nirantara (cari, pengaturan) memakai titik 6dp di ujung bawah, dan bubble-nya menampilkan roda gigi. Keduanya memilih seksinya seperti huruf.
- Di bawah rail: tombol cari, ikon 16dp `ink-muted` di sumbu huruf, target sentuh 48dp tidak terlihat. Pengaturan dibuka dari seksi Nirantara.
- Huruf aktif tampil di puncak gelombang dengan warna `kunyit`.
- Bubble berukuran 56dp: `surface-raised` dengan `shadow-lift`, berisi huruf bergaya `rail-crest` berwarna `ink`, posisinya `space-3` di luar puncak.

**Perilaku** (wajib, dan diverifikasi oleh property test):
- **Bentuk gelombang:** seluruh rail melengkung jadi satu busur di sekitar jari. Pergeseran horizontal `−maxDx · w(u)`, dengan `w(u) = exp(−u²/2)` dan `u = (posisi huruf − jari) / σ`, σ = 7,6 tinggi huruf. Tidak ada huruf yang tertinggal menempel di tepi; huruf yang jauh hanya melengkung kembali mendekati tepi.
- **Kedalaman:** ukuran huruf `1 + 0,25 · w(u)`, jadi huruf di puncak 1,25× dan mengecil mengikuti busur. Saat diam semua huruf 1×.
- **Tanpa geser vertikal:** huruf tetap di selnya, jadi urutan tidak mungkin tertukar dan jaraknya tetap rata.
- **Pemilihan:** huruf aktif = huruf yang selnya berada di bawah jari. Huruf baru menggantikan yang lama hanya setelah jari melewati batas sel sejauh 0,15 h.
- **Haptic:** satu tick setiap huruf aktif berganti.
- **Garis fokus:** daftar di-scroll sampai header bagian aktif berada setinggi jari, dibatasi 35%–75% tinggi layar (zona jempol satu tangan). Jangan menaruhnya di atas layar.
- **Aksi:** huruf memilih saat disentuh. Cari hanya berjalan untuk ketukan. Geseran dari huruf yang kebablasan ke cari tetap milik rail dan tidak menjalankan apa pun.
- **Gerak:** posisi puncak mengikuti jari dengan `spring-snap`. Muncul dan hilangnya gelombang memakai `spring-glide`. Dengan reduced motion, gelombang horizontal dimatikan.

**Jangan**
- Membatasi gelombang ke radius kecil (punuk lokal): sisa rail jadi diam menempel di tepi dan bentuknya terbaca sebagai "U terbalik", bukan satu busur.
- Menggeser huruf secara vertikal (efek lensa): jarak antarhuruf jadi tidak rata.
- Menaruh emoji sebagai item rail.
