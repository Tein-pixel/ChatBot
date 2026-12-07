# Tein AI

**Current release: 3.3.1.** Adds DeepSeek V4.1 Flash 1017 Free and Gemini 3.1 Flash-Lite to the model catalog; keeps Auto Fallback to 12 configurable slots. Adds selectable Auto Fallback slots, expanded live-validated model catalogs, user-message long-press actions without text selection, and faster first-frame composition. Retains OpenAI Responses API support, streaming, attachments, local history, and compact functional Settings. Auto Fallback uses free-tier routes only. See [Auto Fallback documentation](docs/AUTO_FALLBACK.md).


Android chatbot native (Kotlin + Jetpack Compose), package name: `com.tein.ai`.

## Fitur
- Multi-provider: Google Gemini, Groq, OpenRouter, dan OpenAI. Gemini/OpenRouter have free-tier routes; Groq/OpenAI API models are paid.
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

- Gemini: Google AI Studio API key. The picker only lists known free-tier chat models still exposed by the key's model endpoint.
- Groq: Groq API key. GPT-OSS API usage is billed per token and is excluded from free Auto Fallback.
- OpenRouter: OpenRouter API key. The picker discovers live chat models, validates free routes using zero input/output prices, and also exposes DeepSeek V4.1 Flash 1017 using its current paid slug with a clear paid label. Auto Fallback never uses paid routes.
- OpenAI: OpenAI API key. Accessible GPT models are discovered from the account and called using the Responses API. API billing is separate from ChatGPT; a ChatGPT Free plan does not include automatic API credits. OpenAI is excluded from free Auto Fallback.

Catatan dukungan lampiran:
- Gemini accepts images and PDFs on models that support those inputs.
- OpenRouter image input is offered only when current model metadata indicates image support.
- OpenAI Responses API accepts text and images on compatible GPT models. PDF processing remains through Gemini in this version.
- PDF dikirim langsung sebagai file hanya melalui Gemini pada versi awal ini.
- File teks diparsing lokal dan ditambahkan sebagai konteks prompt.

## Google Sign-In
Masukkan **OAuth 2.0 Web application Client ID** dari Google Cloud Console pada Pengaturan. Tambahkan Android OAuth client untuk package `com.tein.ai` beserta SHA-1 sertifikat yang digunakan untuk build. Google account picker mengambil identitas akun; profil email/nama hanya ditampilkan lokal pada versi ini. Belum ada backend autentikasi, sinkronisasi cloud, atau penyimpanan sesi pengguna di server.

## Batasan keamanan dan privasi
API key dienkripsi di perangkat dengan Android Keystore. Riwayat chat disimpan lokal; data biner foto/PDF tidak dimasukkan ke SharedPreferences sehingga lampiran perlu dipilih ulang setelah aplikasi dimulai ulang. Jangan membagikan APK debug yang berisi akun pribadi; API key tidak dibundel ke APK.
