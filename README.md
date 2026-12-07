# Tein AI

**Versi aplikasi: 3.3.3** · **versionCode: 16** · **Build kode aplikasi terbaru: branch `main`** · **7 Desember 2026**

Tein AI adalah aplikasi chatbot Android native yang dibuat dengan Kotlin dan Jetpack Compose. Aplikasi mendukung beberapa penyedia AI, streaming jawaban, pemilih model, Auto Fallback, riwayat lokal, lampiran, tampilan Markdown dan kode, serta mode respons bertingkat.

- **Package:** `com.tein.ai`
- **Minimum Android:** Android 10 (API 29)
- **Target SDK:** Android 15 (API 35)
- **Teknologi:** Kotlin, Jetpack Compose, Material 3, OkHttp, Kotlin Coroutines

## Tautan penting

- [Lihat workflow dan build APK terbaru — GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)
- [Riwayat perubahan](CHANGELOG.md)
- [Dokumentasi Auto Fallback](docs/AUTO_FALLBACK.md)
- [Catatan review repositori dan integrasi](docs/REPOSITORY_REVIEW.md)

## Fitur utama

### Provider AI dan katalog model

Tein AI mendukung empat provider:

| Provider | Integrasi | Status biaya dan Auto Fallback |
|---|---|---|
| **Google Gemini** | Gemini API dengan streaming; daftar model diperiksa terhadap model yang tersedia pada API key. | Model Free Tier yang didukung dapat menjadi rute Auto Fallback, sesuai kuota akun. |
| **Groq** | API kompatibel OpenAI; daftar model chat dimuat dari endpoint provider. | API model Groq bersifat berbayar dan tidak dipakai Auto Fallback gratis. |
| **OpenRouter** | Katalog model chat diperbarui dari metadata provider; rute gratis diperiksa berdasarkan harga dan modalitas teks. | Rute `:free` dapat digunakan Auto Fallback. DeepSeek V4.1 Flash 1017 tersedia sebagai model berbayar dan **bukan** rute fallback gratis. |
| **OpenAI** | Model GPT yang tersedia pada akun dimuat dari API dan dipanggil melalui Responses API. | Penggunaan API ditagih terpisah dari langganan ChatGPT dan tidak dipakai Auto Fallback gratis. |

Pemilih model menyediakan penyegaran katalog dan input ID model manual. Model yang terlihat di katalog belum tentu dapat dipakai oleh setiap akun, mendukung semua jenis lampiran, atau selalu tersedia; akses dan kuota tetap ditentukan provider.

### Chat, input, dan streaming

- Jawaban AI dialirkan bertahap melalui **Server-Sent Events (SSE)**, bukan ditampilkan hanya setelah seluruh jawaban selesai. Timeout baca stream adalah 120 detik untuk memberi ruang bagi model reasoning yang lambat memulai keluaran.
- Tersedia mode **Cepat**, **Berpikir**, dan **Berpikir lebih keras**. Permintaan reasoning native digunakan hanya pada model/provider yang mendukungnya.
- Composer menggunakan dua area terpisah: editor teks multiline di bagian atas dan baris kontrol tetap di bagian bawah. Tombol lampiran, Berpikir, info, dan panah kirim tidak ikut bergeser mengikuti tinggi teks.
- Tinggi editor bertambah mengikuti isi hingga maksimum enam baris (144 dp). Setelah batas tercapai, teks tetap dapat digulir di dalam editor; placeholder dan kursor dimulai sejajar dari bagian atas.
- Tombol **Enter** menambahkan baris baru; tombol panah adalah satu-satunya aksi kirim.
- Indentasi dan baris baru pada prompt/kode dipertahankan ketika pesan dikirim.
- Draft yang belum dikirim disimpan per percakapan di ViewModel, sehingga tetap tersedia saat berpindah chat dan Activity dibuat ulang selama ViewModel masih hidup. Draft belum diklaim bertahan setelah proses aplikasi dimatikan.
- State dialog penting dipulihkan melalui saved UI state.
- Riwayat percakapan disimpan lokal. Aplikasi membuka obrolan baru saat dijalankan ulang; percakapan lama tetap tersedia di drawer dan dibuka saat dipilih.
- Pilihan provider utama, termasuk Groq dan OpenAI, dipertahankan saat aplikasi dibuka ulang. Pembatasan provider Free Tier hanya berlaku untuk rute Auto Fallback, bukan pemilihan provider utama.
- Pesan pengguna dapat diedit; pesan/jawaban dapat disalin. Tersedia penghapusan percakapan dan penghapusan seluruh riwayat.

### Auto Fallback

Auto Fallback menyediakan **12 slot rute default yang dapat dipilih ulang dan diurutkan pengguna**. Saat provider/model utama mengalami kuota habis, rate limit, model tidak tersedia, gangguan jaringan, atau kegagalan sementara yang dikenali, aplikasi dapat mencoba rute cadangan berikutnya yang sudah dikonfigurasi.

- Hanya rute yang ditandai sebagai Free Tier yang masuk daftar fallback.
- Setiap provider cadangan harus memiliki API key milik pengguna.
- Rute Groq/OpenAI berbayar dan model OpenRouter berbayar tidak otomatis dipilih.
- Jika respons sebelumnya sudah menghasilkan sebagian teks, hasil yang diterima tetap disimpan dan model berikutnya diminta melanjutkan dari bagian terakhir.
- Fallback tidak dapat menjamin kuota, kecepatan, kualitas, atau ketersediaan provider.

Daftar 12 slot dan aturan failover tercantum di [docs/AUTO_FALLBACK.md](docs/AUTO_FALLBACK.md).

### Format jawaban dan coding

- Render Markdown, termasuk tabel.
- Blok kode dengan syntax highlighting melalui Prism.
- Kartu kode dengan aksi salin.
- Preview artefak HTML di dalam aplikasi.
- Teks jawaban dapat dipilih dan disalin.

### Lampiran dan skill

- Lampiran melalui kamera, pemilih foto, atau pemilih file.
- Format yang diproses aplikasi: gambar, PDF, serta file teks seperti TXT, Markdown, JSON, CSV, XML, HTML, log, Kotlin, Java, JavaScript, Python, YAML dan YML. Pembacaan lampiran menerapkan batas ukuran saat streaming dari file: 12 MB untuk file umum/gambar dan 8 MB untuk PDF.
- Dukungan gambar/PDF bergantung pada provider dan model yang dipilih. PDF dikirim langsung sebagai lampiran hanya melalui Gemini pada versi ini.
- Skill adalah instruksi prompt yang disimpan lokal, bukan plugin executable. Tersedia skill bawaan dan pengguna dapat membuat, memilih, atau menghapus skill sendiri.

### Riwayat dan backup

- Riwayat chat tersimpan di perangkat.
- Backup mengekspor seluruh percakapan lokal ke JSON dan dapat diimpor untuk digabung dengan riwayat lokal. Impor dibatasi ukuran berkas 24 MB; penyimpanan riwayat masih berbasis SharedPreferences JSON dan perlu migrasi Room untuk skala sangat besar.
- API key tidak disertakan dalam backup.
- Data biner gambar/PDF tidak dimasukkan ke backup; nama lampiran dan teks yang tersimpan dapat ikut diekspor.
- Konteks yang dikirim ke provider dibatasi hingga 16 pesan terbaru dan sekitar 48.000 karakter. Pesan terbaru tetap dipertahankan; batas konteks ini tidak menghapus transkrip penuh yang disimpan secara lokal.

## Menyiapkan aplikasi

1. Instal APK hasil build.
2. Buka **Kelola API & Model** dari drawer.
3. Pilih provider dan masukkan API key milik sendiri.
4. Simpan key, pilih model dari katalog atau masukkan ID model manual.
5. Untuk memakai Auto Fallback, aktifkan fiturnya, susun 12 slot yang diinginkan, dan pastikan API key provider cadangan sudah tersimpan.

Kunci API tidak dibuat oleh aplikasi. Jangan membagikan API key atau memasukkannya ke commit repository.

## Reliability dan pengujian

- Mode request mengikuti mode yang dipilih (Cepat/Berpikir/Berpikir lebih keras); tombol Berpikir menjadi override ke mode mendalam.
- Draft composer hanya dibersihkan setelah ViewModel menerima pengiriman. Validasi API key yang gagal tidak menghapus teks.
- Riwayat tidak lagi dipotong otomatis menjadi 40 percakapan; backup juga mengekspor semua percakapan. Penyimpanan masih memakai satu dokumen JSON di SharedPreferences, sehingga migrasi Room tetap direkomendasikan sebelum riwayat menjadi sangat besar.
- Stream Gemini, Groq, dan OpenRouter memvalidasi penanda penyelesaian serta alasan berhenti. `MAX_TOKENS`/`length` dan koneksi yang berakhir tanpa penanda final ditandai sebagai respons belum lengkap; stream JSON yang rusak tidak dilewati diam-diam.
- Unit test memeriksa pemetaan mode respons dan klasifikasi alasan akhir stream. GitHub Actions menjalankan unit test sebelum merakit APK.

## Build APK

Workflow GitHub Actions `.github/workflows/android.yml` berjalan otomatis saat ada push ke branch `main`, atau dapat dijalankan manual melalui `workflow_dispatch`.

Build lokal membutuhkan:

- JDK 17
- Gradle 8.9
- Android SDK Platform 35
- Android Build Tools 35.0.0

Perintah build:

```bash
gradle --no-daemon clean assembleDebug
```

APK debug dihasilkan di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Buka [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions), pilih run **Android APK** terbaru yang berstatus berhasil, lalu unduh artifact `Tein-AI-v3.3.3-debug-run<NOMOR_BUILD>`. Workflow memverifikasi tanda tangan APK sebelum mengunggah artifact.

## Keamanan, privasi, dan batasan

- API key dienkripsi menggunakan **AES-GCM** dengan key yang dikelola Android Keystore.
- API key tidak ditanamkan ke source code atau APK.
- Riwayat percakapan disimpan secara lokal; belum ada sinkronisasi percakapan lintas perangkat atau backend chat.
- Isi pesan dan lampiran yang dikirim akan diproses oleh provider AI yang dipilih. Periksa kebijakan privasi provider tersebut.
- Google Credential Manager digunakan untuk pemilih akun. Pada versi ini, nama/email akun hanya ditampilkan secara lokal; belum ada backend autentikasi atau sesi pengguna server.
- Lampiran gambar/PDF biner tidak dijamin tersedia kembali setelah aplikasi dimulai ulang dan perlu dipilih ulang bila diperlukan.
- Fitur model, kuota, harga, dan dukungan modalitas mengikuti perubahan masing-masing provider.

## Struktur dokumentasi

- `CHANGELOG.md` — ringkasan perubahan per versi.
- `docs/AUTO_FALLBACK.md` — daftar slot, aturan failover, dan batasan biaya.
- `docs/REPOSITORY_REVIEW.md` — sumber referensi yang ditinjau serta keputusan integrasinya.
