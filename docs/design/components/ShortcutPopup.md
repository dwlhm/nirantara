# ShortcutPopup

Popup yang muncul saat baris app digeser ke kanan. Isinya hanya shortcut app.

**Yang disediakan pemakai:** daftar `ShortcutInfo` (maksimal 4) beserta status sematnya, aksi buka shortcut, dan aksi semat/lepas semat ke favorit.

- **Wadah:** `surface-raised` dengan `radius-md` dan `shadow-lift`, menempel di samping baris sumber. Baris sumber tetap dalam status ditekan.
- **Isi:**
  - Baris shortcut setinggi `space-12`, ikon 20dp, label `body`, ikon semat di kanan.
  - Shortcut yang disematkan berwarna `kunyit` dan selalu di posisi paling atas.
  - Urutan dan tampilannya sama dengan bagian Shortcut di ActionSheet.
- **Tidak boleh ada widget di dalam popup** (juga tidak di ActionSheet). Widget tinggal di grid atas atau di dalam daftar app.
- **Kalau app tidak punya shortcut,** geser kanan tidak membuka apa pun dan baris hanya memantul kembali.
- **Gerak:** muncul mengikuti arah geser dengan `spring-snap`, lalu menetap dengan `spring-settle`.
