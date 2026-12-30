# Kasir Toko Android (Kotlin + Jetpack Compose + SQLite)

Aplikasi kasir (POS) Android offline tanpa backend server, lengkap dengan manajemen stok, keranjang belanja, diskon, metode pembayaran, struk, dan laporan laba rugi.

## Build APK Otomatis lewat GitHub Actions
Proyek ini sudah menyertakan workflow `.github/workflows/build-apk.yml`.
1. Upload seluruh isi folder ini ke repository GitHub Anda.
2. Buka tab **Actions** di repository GitHub.
3. Tunggu workflow **Build Android APK** selesai (ikon centang hijau).
4. Buka workflow tersebut dan unduh **KasirToko-APK** di bagian **Artifacts**, lalu ekstrak untuk mendapatkan file `app-debug.apk`.
