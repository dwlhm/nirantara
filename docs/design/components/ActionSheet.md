# ActionSheet

Bottom sheet ringkas untuk satu app. Muncul saat baris app ditahan, dan sekaligus menjadi jalan tercepat ke shortcut app itu.

**Yang disediakan pemakai:**
- Ikon dan nama app.
- Hingga 3 `ShortcutInfo` (dinamis dulu, lalu statis), beserta status sematnya.
- Status favorit, widget di daftar, badge, dan sembunyi, semuanya di space aktif.
- Aksi info dan uninstall.

**Susunan**, dari atas ke bawah. Tingginya sekitar 60% dari versi daftar 6 baris.
1. **Kepala:**
   - Ikon 40dp.
   - Nama app dalam `title`. Ketuk nama untuk mengganti nama langsung di tempat (ikon pensil `ink-muted`), tanpa dialog terpisah.
2. **Shortcut:**
   - Label `caption`, lalu maksimal 3 baris shortcut setinggi `space-12`.
   - Urutan: shortcut yang sudah disematkan selalu paling atas, baru sisanya (dinamis, lalu statis). Menyematkan atau melepas semat langsung memindahkan barisnya dengan `spring-settle`.
   - Ketuk baris untuk membuka shortcut.
   - Ikon semat di kanan menyematkan shortcut ke daftar: ia masuk A–Z menurut namanya seperti app, dan bisa difavoritkan atau disembunyikan dari sheet-nya sendiri (`ShortcutSheet.md`). Shortcut yang sudah disematkan berwarna `kunyit`.
   - Bagian ini tidak tampil kalau app tidak punya shortcut.
3. **Atur** (gaya *mist*):
   - Label section `caption` "Atur", lalu satu baris berisi 7 aksi yang berbagi lebar baris sama rata: Favorit, Widget di daftar, Badge, Ikon, Sembunyikan, Info (`ink-muted`) dan Copot (`danger`). Catatan terbuka: dengan 7 aksi tiap target selebar (lebar layar − 36dp) / 7, jadi baru mencapai 48dp mulai layar ±372dp; di layar 360dp hanya ±46dp.
   - Ikon paling kanan sejajar dengan kolom ikon semat di atasnya. Kepala sheet hanya berisi ikon dan nama.
   - Skalanya sama dengan baris shortcut: ikon 20dp di target 48dp. Ikon pertama sejajar dengan kolom ikon shortcut.
   - Setiap ikon punya label `caption` pendek di bawahnya (Favorit, Widget, Badge, Ikon, Sembunyi, Info, Copot), karena ikon saja harus ditebak artinya. Nama aksi lengkap ("Tambah ke favorit", "Ganti ikon") ada di `contentDescription` untuk TalkBack.
   - Favorit ditolak selama app disembunyikan, dan menyembunyikan app favorit melepas favoritnya; undo mengembalikannya.
   - "Ganti ikon" membuka pemilih ikon (`IconSettings.md`).
   - Item tidak punya isian maupun radius sendiri. Satu kabut `surface-raised` tanpa tepi berada di belakang grup.
   - Ikon berwarna `ink-muted`. Yang aktif berwarna `arus` dengan titik 4dp di bawahnya.
   - Ketuk ikon untuk mengubah statusnya.
   - "Tambah widget di daftar" membuka pemilih widget. Widget yang dipilih tampil di dalam daftar, di akhir seksi app ini, bukan di sheet atau popup.

**Kenapa lebih berguna**
- **Shortcut langsung di sheet.** Tahan app lalu ketuk shortcut sama dengan dua gerakan, tanpa perlu menghafal gestur geser.
- **Semat shortcut ke daftar dalam satu ketukan.** Inilah fitur produktivitas yang dipilih untuk Fase 3: aksi seperti "Email baru" atau "Scan QR" langsung dari home, dan di Favorit kalau dijadikan favorit.
- **Badge per app bisa dimatikan** tanpa mencabut akses notifikasi launcher.

**Gerak:** `spring-glide` dari bawah. Bisa ditutup dengan geser ke bawah atau tap scrim.

**Jangan**
- Kembali ke daftar 6 baris setinggi 48dp.
- Memberi tiap item isian solid dan rounded sendiri (terlihat seperti tab bar).
- Menaruh aksi destruktif sebagai baris penuh, atau menaruh Info/Uninstall di samping nama app.
- Memakai kunyit untuk apa pun selain shortcut yang disematkan.
