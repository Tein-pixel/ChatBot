# Tein AI

**Current release: 2.4.0.** Optional Auto Fallback can continue an interrupted response with another configured provider/model. See [Auto Fallback documentation](docs/AUTO_FALLBACK.md).


Android chatbot native (Kotlin + Jetpack Compose), package name: `com.tein.ai`.

## Fitur
- Multi-provider: Google Gemini, Groq, dan OpenRouter.
- Streaming response (SSE), pemilih model dan ID model kustom.
- API key disimpan terenkripsi memakai Android Keystore (AES-GCM).
- Riwayat chat lokal, edit pesan pengguna, salin jawaban, dan system prompt.
- Mode Cepat, Berpikir, dan Berpikir lebih keras.
- Skill prompt buatan pengguna (instruksi yang disisipkan ke system prompt).
- Lampiran foto, kamera, PDF, dan file teks.
- Tema dark charcoal, composer bergaya ChatGPT, drawer riwayat, serta splash animation.
- Google account picker menggunakan Credential Manager.

## Repository review

The source review and integration decisions for the 12 requested repositories are documented in [`docs/REPOSITORY_REVIEW.md`](docs/REPOSITORY_REVIEW.md). Only compatible API/model-discovery and safe skill concepts are adapted; external API keys and executable third-party skills are not bundled.

## Build
Workflow GitHub Actions `.github/workflows/android.yml` membuat APK debug pada setiap push ke `main` atau melalui `workflow_dispatch`.

APK tersedia di tab **Actions → Android APK → Artifacts**.

Build lokal membutuhkan JDK 17, Gradle 8.9, Android SDK Platform 35, dan Build Tools 35.0.0:

```bash
gradle --no-daemon assembleDebug
```

## Konfigurasi provider
Masukkan API Key melalui Pengaturan di aplikasi. Key tidak disimpan di repository. Model dapat dipilih dari daftar atau diisi manual.

- Gemini: Google AI Studio API key.
- Groq: Groq API key.
- OpenRouter: OpenRouter API key.

Catatan dukungan lampiran:
- Gemini menerima gambar dan PDF inline.
- Groq/OpenRouter menerima gambar melalui format vision-compatible bila model yang dipilih mendukungnya.
- PDF dikirim langsung sebagai file hanya melalui Gemini pada versi awal ini.
- File teks diparsing lokal dan ditambahkan sebagai konteks prompt.

## Google Sign-In
Masukkan **OAuth 2.0 Web application Client ID** dari Google Cloud Console pada Pengaturan. Tambahkan Android OAuth client untuk package `com.tein.ai` beserta SHA-1 sertifikat yang digunakan untuk build. Google account picker mengambil identitas akun; profil email/nama hanya ditampilkan lokal pada versi ini. Belum ada backend autentikasi, sinkronisasi cloud, atau penyimpanan sesi pengguna di server.

## Batasan keamanan dan privasi
API key dienkripsi di perangkat dengan Android Keystore. Riwayat chat disimpan lokal; data biner foto/PDF tidak dimasukkan ke SharedPreferences sehingga lampiran perlu dipilih ulang setelah aplikasi dimulai ulang. Jangan membagikan APK debug yang berisi akun pribadi; API key tidak dibundel ke APK.
