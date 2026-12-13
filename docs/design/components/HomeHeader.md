# HomeHeader

Header home: jam, tanggal dan baterai. Ini satu-satunya tempat gaya `clock` dipakai.

**Yang disediakan pemakai:** waktu sekarang (diperbarui di batas menit), tanggal terlokalisasi, persentase baterai, aksi tap jam (buka Jam) dan tap tanggal (buka Kalender).

- Jam memakai gaya `clock` berwarna `ink`. Baris kedua memakai `caption` berwarna `ink-muted`, dipisah titik tengah `·`, dan ikon baterai 20dp.
- Jarak dari header ke konten di bawahnya `space-8`.
- Baterai hanya tampil saat mengisi daya atau ≤ 15%. Di luar itu header lebih sunyi (*Zero-Pixel Idle*).
- **Jangan:** menambah widget bawaan (cuaca, agenda) ke header. Widget pengguna diletakkan di grid widget.
