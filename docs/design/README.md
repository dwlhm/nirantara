# Nirantara Arus — sistem desain

Preview komponen yang bisa dicoba (wave rail, drag widget): https://claude.ai/artifact/NSe8iHYnzQWsjf8TUEeysH (privat; minta akses ke pemilik).
File di folder ini adalah sumber kebenaran untuk kode. Kalau artifact dan file ini berbeda, file ini yang benar.

- `tokens.json`: semua token (warna dua tema, tipografi, spasi, radius, bayangan, opacity).
- `components/*.md`: panduan per komponen.

Nirantara adalah launcher Android satu layar untuk dipakai dengan satu jempol. Sistem ini bernama **Arus**: semua gerak, bentuk dan warna mengalir tanpa putus dari satu sumber. Kalau sebuah layar terasa "ditempel", berarti ada nilai yang tidak diambil dari token di sini.

## Prinsip

1. **Satu arus gerak.** Setiap perpindahan meneruskan kecepatan jari, tidak dimulai dari nol. Semua animasi memakai salah satu dari tiga spring di bagian Gerak. Tidak ada `tween` dengan durasi buatan sendiri, kecuali fade opacity 120ms.
2. **Diam itu kosong.** Mengikuti *Zero-Pixel Idle Rule*: saat diam, home hanya menampilkan jam, widget dan app yang dipasang pengguna. Grid, handle, bubble dan label ukuran muncul hanya selama disentuh. Satu-satunya kontrol tetap adalah pil space dan cari di kanan bawah (`components/SpacePill.md`): itu navigasi inti, menggantikan tombol cari yang dulu berada di bawah rail, bukan elemen idle.
3. **Jempol dulu.** Semua aksi inti berada di zona jempol bawah. Target sentuh minimal `space-12` (48dp).
4. **Satu aksen.** `kunyit` hanya muncul di titik perhatian: huruf di puncak gelombang, handle resize, badge, tombol utama. Kalau ada dua hal berwarna kunyit di satu layar, salah satunya keliru.
5. **Grid yang jujur.** Widget menempati sel nyata di grid 2D. Ukuran yang dilaporkan ke widget adalah ukuran yang benar-benar digambar.

## Konten

- Bahasa Indonesia, kalimat pendek, kalimat biasa (bukan Title Case). Contoh: "Atur widget", "Tahan lalu geser untuk memindahkan".
- Sebut tindakan dengan kata kerja yang terjadi: "Hapus widget", lalu toast "Widget dihapus". Bukan "OK" atau "Lanjutkan".
- Pesan galat menjelaskan apa yang gagal dan apa yang bisa dilakukan: "Widget ini tidak bisa dimuat. Tahan untuk mengatur ulang atau menghapusnya."
- Tidak ada emoji di UI. Aksi rail (favorit, cari, pengaturan) memakai ikon, bukan karakter `★ 🔍 ⚙`.
- Nama app ditampilkan apa adanya, kecuali pengguna menggantinya.

## Warna

- Tema utama adalah **Gelap**, karena home hampir selalu berada di atas wallpaper. Tema Terang memakai nama token yang sama.
- Teks utama `ink`, teks sekunder `ink-muted`. Keduanya terbaca di `ground`, `surface`, `surface-raised` dan `arus-tint` dengan kontras minimal 5.5:1 di kedua tema.
- Teks di atas wallpaper memakai `ink` ditambah bayangan teks lembut. Jangan memberi latar kotak di belakang label app.
- Teks di atas wallpaper harus 4.5:1, termasuk huruf `arus` dan `kunyit`. Kalau wallpaper tidak cukup gelap atau terang, kabut `ground` tanpa tepi dipasang di belakang kolom teks kiri dan kolom rail saja, sekuat yang dibutuhkan wallpaper itu (nol di atas wallpaper gelap). Bagian tengah wallpaper tetap bersih, kecuali kalau kabut yang dibutuhkan ≥ 50%: kabut lalu dipasang rata selebar layar supaya tidak ada pita wallpaper di antara dua kolom. Tone Adaptif mengikuti terang atau gelap sistem seperti tone Sistem; bedanya hanya aksen yang diambil dari wallpaper.
- Sheet dan dialog memakai `surface` di atas `scrim`. Popup di atas sheet memakai `surface-raised`.
- `kunyit` adalah aksen tunggal. Isian kunyit selalu berisi `on-kunyit`.
- `arus` dipakai untuk fokus dan seleksi: focus ring 2dp, huruf seksi di daftar app, garis ghost saat drop widget. Isian seleksi memakai `arus-tint`.
- `danger` hanya untuk aksi destruktif, selalu disertai kata atau ikon.
- `hairline` hanya untuk dekorasi. Border kontrol dan titik grid memakai `outline` (minimal 3:1).
- Warna dari wallpaper boleh menggantikan `arus` dan `arus-tint`, tapi **tidak pernah** menggantikan `kunyit`. Kunyit adalah tanda tangan brand.

## Tipografi

- Tiga keluarga huruf:
  - `display` (Bricolage Grotesque) untuk jam, judul dan huruf rail.
  - `sans` (Figtree) untuk semua teks lain.
  - `mono` (IBM Plex Mono) untuk angka yang harus sejajar.
- Hanya delapan gaya yang boleh dipakai: `clock`, `title`, `rail-crest`, `rail`, `label`, `body`, `caption`, `numeric`. Ukuran pecahan seperti 12.5sp atau 14.5sp tidak dipakai.
- `clock` hanya satu kali per layar. Huruf seksi di daftar app memakai `rail` berwarna `arus`, supaya terlihat sebagai kelanjutan rail.
- Ketiga font berlisensi OFL dan dibundel ke APK di `res/font`.

## Spasi dan grid

- Skala 4dp: `space-1` 4, `space-2` 8, `space-3` 12, `space-4` 16, `space-6` 24, `space-8` 32, `space-12` 48.
- Gutter tepi layar `space-4`. Jarak antara header jam dan konten di bawahnya `space-8`.
- **Grid widget 2D:** 4 kolom di area konten (lebar layar dikurangi 2 × `space-4`, dikurangi lebar rail). Gutter antar sel `space-2`. Tinggi baris sama dengan lebar kolom. Widget menempati persegi panjang sel `(x, y, spanX, spanY)`. Dua widget tidak pernah berbagi sel.
- Ukuran yang dilaporkan ke widget adalah ukuran persegi panjang selnya dalam dp, termasuk gutter internal, dikirim sebagai daftar `SizeF` untuk potret dan lanskap.

## Radius

- `radius-xs` 6: chip dan badge berangka.
- `radius-sm` 12: tombol, highlight baris, field.
- `radius-md` 20: popup dan kartu di dalam sheet.
- `radius-lg` 28: bingkai widget dan sudut atas sheet. Nilai ini sama dengan batas radius widget sistem Android.
- `radius-full`: bubble, handle, ikon bulat.
- Tidak boleh ada nilai radius lain.

## Bayangan dan kedalaman

- Bayangan berarti "sedang diangkat jari". `shadow-lift` hanya untuk widget yang di-drag dan bubble huruf. `shadow-sheet` hanya untuk tepi atas sheet.
- Elemen yang diam tidak berbayangan. Hierarki dibangun dengan `surface`, `surface-raised` dan `scrim`.
- **Mist untuk grup.** Sekumpulan aksi sejenis (chip status, baris ikon) dikelompokkan dengan satu kabut `surface-raised` tanpa tepi yang memudar ke transparan, bukan kartu solid per item. Status aktif ditandai warna `arus` dan titik 4dp, bukan isian.

## Gerak

Semua animasi memakai spring. Tiga tingkat:

| Nama | Parameter | Dipakai untuk |
|---|---|---|
| `spring-snap` | ω 75 rad/s, ζ 1 (critically damped) | Apa pun yang mengikuti jari langsung: puncak gelombang, widget yang di-drag |
| `spring-settle` | ω 38 rad/s, ζ 0.9 | Reflow layout: widget lain yang bergeser, baris yang masuk ke posisi |
| `spring-glide` | ω 22 rad/s, ζ 1 | Sheet, popup, transisi layar |

- Respon pertama terhadap sentuhan harus terlihat di frame berikutnya, sesuai *Sub-100ms Perceived Latency*.
- `prefers-reduced-motion` atau setelan animasi sistem 0×: spring diganti dengan perpindahan langsung, tanpa gelombang horizontal.

## Wave rail

Ini tanda tangan Nirantara. Tujuh aturan:

1. **Kontinu.** Pergeseran horizontal dan vertikal setiap huruf adalah fungsi kontinu dari posisi jari. Tidak boleh ada lompatan ketika jari melewati tengah sebuah huruf.
2. **Satu busur.** Seluruh rail melengkung di sekitar jari dengan `w(d) = exp(−(d/σ)²/2)`, σ sekitar 7,6 huruf. Tidak ada huruf yang tertinggal menempel di tepi, dan huruf yang lebih jauh tidak pernah lebih menonjol daripada yang lebih dekat.
3. **Urutan terjaga.** Huruf hanya bergeser ke samping, tidak pernah vertikal, jadi tidak pernah saling menyalip atau menumpuk.
4. **Yang terlihat = yang terpilih.** Huruf aktif adalah huruf yang selnya di bawah jari; karena huruf tidak bergeser vertikal, itu juga huruf yang tergambar paling dekat.
5. **Hysteresis.** Huruf aktif baru berganti setelah jari melewati batas tengah dua huruf sejauh 15% tinggi huruf. Jari yang bergetar di batas tidak memicu haptic berulang.
6. **Satu haptic per pergantian huruf**, tidak lebih.
7. **Aksi bukan huruf.** Hanya cari yang ada di rail: ikon kecil `ink-muted` tepat di bawah huruf terakhir, di sumbu yang sama, dengan target sentuh 48dp yang tidak terlihat. Pengaturan dibuka dari seksi terakhir daftar, **Nirantara**, yang berisi baris Cari dan Pengaturan seperti baris app, dengan label bergaya huruf seksi. Seksi ini diwakili titik kecil di ujung bawah rail (bubble-nya menampilkan roda gigi), pasangan ★ di ujung atas: menyentuhnya menggulir ke seksi itu, seperti huruf. Huruf memilih saat disentuh; cari hanya berjalan untuk ketukan. Geseran dari huruf yang kebablasan ke cari tetap milik rail. Favorit tetap item rail dengan ikon ★.
8. **Garis fokus di zona jempol.** Saat huruf berganti, header bagiannya di daftar mendarat setinggi jari, dibatasi antara 35% dan 75% tinggi layar. Tidak pernah di atas layar, supaya app di bagian itu bisa langsung diketuk dengan jempol yang sama tanpa menggeser genggaman.

## Widget

- Widget tinggal di dua tempat: grid atas di bawah jam, dan di dalam daftar app (ditempel ke sebuah app, tampil di akhir seksinya). Tidak ada widget di popup, sheet, atau lapisan lain.
- Saat diam, widget hanya berupa konten di dalam bingkai `radius-lg`, tanpa border.
- Mode edit dimulai dengan menahan widget. Isinya:
  - Titik okupansi `outline` di setiap persilangan sel.
  - Widget yang dipegang naik dengan `shadow-lift`. Widget lain turun ke `opacity-dimmed`.
  - Tempat jatuh ditandai ghost `arus-tint` dengan garis `arus`.
- Handle resize berupa pil `kunyit` di tengah setiap sisi yang bisa di-resize, hanya di sisi yang diizinkan `resizeMode`. Selama resize, label `numeric` menampilkan ukuran "4 × 2 sel".
- Widget yang gagal dimuat menampilkan pesan dalam `caption` dan aksi "Atur ulang" atau "Hapus", bukan kotak kosong.

## Ikonografi

- Material Symbols Rounded, weight 400, grade 0, ukuran 20 atau 24dp, warna `ink` atau `ink-muted`.
- Ikon app selalu dalam bentuk adaptif sistem. Dalam daftar, ikon app berukuran 40dp.
- Badge notifikasi berupa titik 8dp `kunyit` di kanan atas ikon app. Badge tidak berisi angka.

## Status dan aksesibilitas

- **Ditekan:** baris mendapat isian `surface-raised` dengan `radius-sm`. Tidak ada ripple warna aksen.
- **Fokus keyboard/D-pad:** ring `arus` 2dp di luar elemen, kontras minimal 3:1 di semua latar.
- **Nonaktif:** `opacity-disabled`.
- Semua pasangan teks di atas lolos 4.5:1 di kedua tema. Status tidak pernah dibedakan hanya dengan warna.
