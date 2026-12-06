# ExamBrow — CBT SMAN 2 Tuban (dengan Verifikasi Awal Perangkat & Monitor Token Supabase)

## Arsitektur Keamanan & Verifikasi

1. **Verifikasi Awal Perangkat (1x Seumur Hidup via Supabase)**
   - Saat aplikasi dibuka di **perangkat baru**, siswa wajib memasukkan **Kode Verifikasi Awal** (mis. `VHW4F`) sebelum tombol **START** muncul.
   - Aplikasi mengirim ID perangkat (`ANDROID_ID`), model perangkat, dan kode verifikasi ke fungsi RPC Supabase `verify_device_activation`.
   - Jika valid, perangkat dicatat di tabel `public.app_device_activations` dan aktivasi disimpan lokal terikat ke `device_id` (`DeviceActivationStore`) — **tidak akan meminta kode lagi selamanya** di perangkat tersebut (kecuali data aplikasi dihapus atau perangkat diblokir admin).
   - APK **hanya** menyimpan `SUPABASE_URL` dan `SUPABASE_PUBLISHABLE_KEY`. `SUPABASE_SECRET_KEY` **tidak pernah** dimasukkan ke APK atau kode frontend `web/`.

2. **Token Pengawas Ujian (`BUKA_BLOKIR` / `KELUAR_APLIKASI`)**
   - Tetap terhubung ke server piket: `http://piket.sman2tuban.sch.id/cbt/cek_token.php` (termasuk pintasan 2x Volume Bawah saat layar blokir terbuka).

3. **Website Monitor Token (`web/`) & GitHub Pages**
   - `web/index.html`: Halaman **TOKEN CBT AKTIF** dengan auto-refresh otomatis setiap **10 detik**.
   - `web/admin.html`: Panel Admin terproteksi **Supabase Auth** (JWT diverifikasi via `SUPABASE_JWKS_URL`) untuk mengganti/merotasi token, menjeda verifikasi perangkat baru, serta memantau/memblokir perangkat teraktivasi.

## Langkah Setup

1. **Siapkan Database Supabase**
   - Buka **Supabase Dashboard → SQL Editor → New query**.
   - Salin dan jalankan seluruh isi [`supabase/schema.sql`](supabase/schema.sql).
   - Buka **Authentication → Users → Add user** untuk membuat akun email & password admin yang digunakan login di `web/admin.html`.

2. **Hubungkan ke GitHub & GitHub Pages**
   - Push repositori ini ke GitHub (file `.env` dan `local.properties` sudah diabaikan di `.gitignore`).
   - Buka **Settings → Pages → Source: GitHub Actions**.
   - Workflow [`.github/workflows/deploy-web.yml`](.github/workflows/deploy-web.yml) akan otomatis men-deploy folder `web/` setiap ada perubahan ke branch `main`/`master`.
