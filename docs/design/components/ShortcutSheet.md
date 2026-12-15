# ShortcutSheet

Sheet satu shortcut yang disematkan. Terbuka saat baris shortcut ditahan; shortcut adalah item daftar seperti app.

**Yang disediakan pemakai:** shortcut (ikon, label), app pemiliknya, status favorit di space aktif, aksi favorit, sembunyikan, lepas sematan, dan buka sheet app.

- **Kepala:** ikon shortcut 40dp dan label dalam `title`, satu baris dipotong "…".
- **Atur** (gaya sama dengan ActionSheet): label `caption` "Atur", lalu 3 aksi ikon berbagi lebar: Favorit (bintang, aktif `arus`), Sembunyi, Lepas (semat). Tanpa label teks; menahan ikon menampilkan nama aksinya, yang juga dibaca TalkBack.
- **Baris app:** "Atur <app>" dengan ikon tune `ink-muted`, membuka ActionSheet app pemiliknya.
- **Perilaku:**
  - Favorit dan sembunyi berlaku di space aktif saja; sembunyi menawarkan undo.
  - Lepas sematan menghapus shortcut dari semua space.
  - Shortcut tersembunyi muncul di Pengaturan › Aplikasi tersembunyi dan bisa ditampilkan lagi dari sana.
- **Jangan:** memakai sheet app untuk shortcut (sebelumnya tahan shortcut membuka sheet app-nya, sehingga favorit dan sembunyi tidak bisa diatur per shortcut).
