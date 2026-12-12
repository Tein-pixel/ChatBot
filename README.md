# Tein AI

**Versi aplikasi:** 3.3.4 · **versionCode:** 17 · **Build:** diproses melalui GitHub Actions · **Tanggal:** 12 Desember 2026

Tein AI adalah chatbot Android native berbasis Kotlin dan Jetpack Compose. Aplikasi mendukung beberapa penyedia AI, streaming jawaban, katalog model, Auto Fallback, riwayat lokal, lampiran, renderer Markdown/kode, dan mode respons bertingkat.

| Informasi | Nilai |
|---|---|
| Package | `com.tein.ai` |
| Minimum Android | Android 10 (API 29) |
| Target SDK | Android 15 (API 35) |
| Bahasa dan UI | Kotlin, Jetpack Compose, Material 3 |
| Networking | OkHttp, Kotlin Coroutines |
| Branch utama | `main` |
| Build terakhir terverifikasi | [GitHub Actions #135](https://github.com/Tein-pixel/ChatBot/actions/runs/47961919912) |

## Tautan proyek

- [GitHub Actions — build APK](https://github.com/Tein-pixel/ChatBot/actions)
- [Changelog](CHANGELOG.md)
- [Dokumentasi Auto Fallback](docs/AUTO_FALLBACK.md)
- [Review referensi dan keputusan integrasi](docs/REPOSITORY_REVIEW.md)

## Fitur utama

### Provider AI dan katalog model

Tein AI memiliki empat provider:

| Provider | Implementasi | Biaya dan Auto Fallback |
|---|---|---|
| **Google Gemini** | Gemini API dengan streaming. Katalog API diperiksa terhadap daftar model Gemini yang didukung aplikasi dan tersedia untuk API key pengguna. | Model yang memenuhi filter Free Tier dapat menjadi rute fallback, sesuai kuota akun. |
| **Groq** | API kompatibel OpenAI; model chat ditemukan melalui endpoint katalog Groq. | API mengikuti billing Groq dan tidak dipilih sebagai fallback gratis. |
| **OpenRouter** | API kompatibel OpenAI; katalog diperiksa menggunakan metadata harga serta modalitas input/output teks. | Varian `:free` yang lolos filter dapat menjadi rute fallback. DeepSeek V4.1 Flash 1017 adalah pilihan berbayar dan bukan rute fallback gratis. |
| **OpenAI** | Model GPT ditemukan melalui endpoint model dan dipanggil melalui Responses API. | API ditagih terpisah dari langganan ChatGPT dan tidak dipilih sebagai fallback gratis. |

Pemilih model mendukung penyegaran katalog dan input ID model manual. Model yang muncul belum tentu tersedia untuk semua akun, memiliki kuota, atau mendukung setiap modalitas. Akses, limit, harga, dan ketersediaan ditentukan oleh provider.

### Composer chat adaptif

Composer memiliki dua keadaan yang mengikuti isi draft:

- **Belum mengetik:** tampilan ringkas dua tingkat. Placeholder berada di area input atas; tombol lampiran, Berpikir, info, dan kirim berada pada baris kontrol di bawahnya.
- **Saat mulai mengetik:** composer berubah menjadi satu baris horizontal. Area input menggunakan ruang tengah, sedangkan tombol tambah dan kirim tetap berada di sisi composer.
- **Teks multiline:** tinggi editor bertambah mengikuti isi hingga maksimum lima baris. Setelah batas tersebut, teks dapat digulir di dalam editor.
- Saat draft sedang diisi, kontrol Berpikir dan informasinya tetap dapat diakses melalui menu tombol tambah. Menu tersebut juga memuat kamera, foto, file, skill/plugin, serta pilihan mode respons.
- Enter menambahkan baris baru; tombol panah digunakan untuk mengirim.
- Indentasi dan baris baru pada prompt/kode dipertahankan saat dikirim.
- Composer menggunakan `imePadding()` dan `navigationBarsPadding()` untuk menyesuaikan keyboard dan area navigasi.

Draft disimpan per percakapan di ViewModel. Draft bertahan saat berpindah chat dan selama ViewModel masih hidup; draft tidak dijanjikan tetap ada setelah proses aplikasi dihentikan oleh sistem atau aplikasi ditutup paksa.

### Pencarian Web

Tein AI kini memiliki integrasi pencarian web native melalui API provider yang sedang dipakai. Pengaturan **Pencarian Web** tersedia dari tombol tambah (+) pada composer dan aktif secara default; pilih lagi untuk menonaktifkannya. Preferensi tersimpan di perangkat.

| Provider | Integrasi | Catatan |
|---|---|---|
| **Gemini** | Google Search grounding pada Gemini API | Model dapat mencari ketika permintaan membutuhkan informasi web; metadata grounding dipakai untuk menampilkan sumber. |
| **OpenRouter** | Server-side `openrouter:web_search` | Tool otomatis tersedia untuk model yang kompatibel; pemakaian pencarian dibatasi maksimal dua kali per request. |
| **OpenAI** | Responses API `web_search` | Tool dipilih otomatis oleh model atau diwajibkan ketika pengguna meminta pencarian secara eksplisit. |
| **Groq** | Browser Search | Hanya untuk model GPT-OSS yang didukung. Permintaan pencarian memakai respons non-streaming karena batasan tool provider. |

- Tidak diperlukan API key pencarian tambahan. Tein AI memakai API key provider yang sudah disimpan.
- Untuk permintaan eksplisit seperti “cari di web” atau pertanyaan yang jelas membutuhkan fakta terkini, aplikasi mengaktifkan jalur pencarian yang sesuai provider/model.
- Tautan sumber ditampilkan ketika provider mengembalikan metadata sitasi. Tidak semua hasil provider selalu menyertakan URL sumber.
- Ketersediaan tool, kuota, batas penggunaan, dan biaya tetap mengikuti provider serta model. Pada Groq, pilih model GPT-OSS yang didukung untuk Browser Search.
- Bila model tidak mendukung tool, Tein AI tidak mengklaim sudah browsing atau mengarang sumber; menu menampilkan petunjuk model yang sesuai.

### Mode respons dan streaming

- Mode **Cepat**, **Berpikir**, dan **Berpikir lebih keras** mengatur strategi request. Tombol Berpikir dapat mengaktifkan override ke mode mendalam.
- Request AI dialirkan secara bertahap melalui Server-Sent Events (SSE).
- Timeout koneksi 30 detik, timeout baca 120 detik, dan timeout tulis 60 detik.
- Parser memeriksa format data serta alasan penyelesaian stream provider. Respons yang terpotong karena batas token atau stream yang berakhir tanpa penanda final tidak dianggap selesai secara diam-diam. Error HTTP provider ditampilkan sebagai ringkasan pesan yang dapat dibaca, bukan JSON mentah.
- Pembaruan state UI selama streaming dibatasi agar tidak memicu pembaruan terlalu sering (interval publish sekitar 75 ms). Penulisan riwayat selama streaming memiliki cadence tersendiri (sekitar 650 ms), kemudian hasil akhir tetap disimpan.
- Auto-scroll memakai scroll langsung selama streaming agar animasi smooth-scroll tidak berulang kali bertabrakan; scroll animasi digunakan setelah stream selesai.
- Jika provider utama gagal setelah mengirim sebagian teks, teks parsial tetap disimpan dan rute fallback dapat diminta melanjutkan dari bagian terakhir.

### Auto Fallback

Auto Fallback menyediakan **12 slot rute default** yang dapat diganti dan diurutkan pengguna. Fallback hanya mencoba rute yang memenuhi aturan Free Tier aplikasi dan memiliki API key provider terkait.

Kondisi yang dapat memicu fallback meliputi rate limit, kuota, model tidak tersedia, beberapa gangguan server/jaringan, timeout, serta error batas konteks yang dikenali. Tidak semua error memicu fallback.

Jeda bertahap diterapkan sebelum mencoba rute cadangan berikutnya untuk kegagalan sementara:
- HTTP 429: 1, 2, lalu 4 detik.
- HTTP 408/500/502/503/504 dan kegagalan I/O: 0,5, 1, lalu 2 detik.

Jeda ini adalah backoff antar-rute fallback, bukan pengulangan otomatis request POST yang sama. Fallback tidak menjamin kuota, kecepatan, kesinambungan, atau hasil yang identik antar-model.

- Rute Groq/OpenAI berbayar tidak otomatis dipilih.
- Model OpenRouter berbayar tidak dipakai sebagai fallback gratis.
- Pengguna harus menyimpan API key untuk setiap provider cadangan.
- Sebagian jawaban yang sudah diterima tetap disimpan ketika perpindahan model terjadi.

Lihat [docs/AUTO_FALLBACK.md](docs/AUTO_FALLBACK.md) untuk daftar slot dan aturan failover.

### Markdown, coding, dan preview

- Renderer Markdown dengan dukungan tabel.
- Blok kode dengan syntax highlighting melalui Prism.
- Kartu kode dan tombol salin.
- Teks jawaban dapat dipilih, disalin, dan dibagikan.
- Preview artefak HTML di dalam aplikasi menggunakan WebView yang dibatasi: JavaScript, DOM storage, akses file/konten, dan pemuatan jaringan dinonaktifkan.

### Lampiran dan skill

Lampiran dapat dipilih melalui kamera, galeri/foto, atau pemilih file.

- Jenis yang didukung untuk diproses: gambar, PDF, dan file teks seperti TXT, Markdown, JSON, CSV, XML, HTML, LOG, Kotlin, Java, JavaScript, Python, YAML, dan YML.
- Batas pembacaan file diterapkan ketika data dibaca: 12 MB untuk file umum/gambar dan 8 MB untuk PDF.
- Gambar dikecilkan sebelum dikirim untuk mengurangi ukuran payload.
- Payload gambar mengikuti format provider yang digunakan; kemampuan akhir tetap bergantung pada model dan akun.
- PDF dikirim langsung sebagai lampiran hanya melalui Gemini pada versi ini. Untuk provider lain, aplikasi tidak mengklaim dukungan analisis PDF langsung.
- Binary gambar/PDF tidak disimpan permanen di riwayat lokal. Lampiran binary mungkin perlu dipilih ulang setelah aplikasi dimulai ulang.

Skill adalah instruksi prompt lokal, bukan plugin executable. Aplikasi memiliki skill bawaan dan mendukung pembuatan, pemilihan, serta penghapusan skill pengguna.

### Riwayat, konteks, dan backup

- Riwayat percakapan disimpan secara lokal dan tersedia melalui drawer.
- Aplikasi memulai percakapan baru saat proses aplikasi dimulai ulang; percakapan lama tetap tersimpan dan dapat dibuka dari riwayat.
- Backup mengekspor riwayat ke JSON dan impor menggabungkan data ke riwayat lokal. Ukuran berkas impor dibatasi 24 MB.
- API key tidak disertakan dalam backup.
- Data biner gambar/PDF tidak disertakan; nama lampiran dan teks yang tersimpan dapat ikut diekspor.
- Riwayat masih disimpan sebagai satu dokumen JSON di SharedPreferences. Migrasi Room belum dilakukan karena membutuhkan migrasi data lama dan pengujian kompatibilitas terpisah.
- Konteks request dibatasi maksimal 16 pesan dan sekitar 48.000 karakter. Ini adalah batas karakter, bukan hitungan token akurat untuk semua model. Transkrip lokal tidak dipotong oleh batas request tersebut.

## Menyiapkan aplikasi

1. Instal APK.
2. Buka **Kelola API & Model** dari drawer.
3. Pilih provider dan masukkan API key yang diperoleh dari provider resmi.
4. Simpan API key, kemudian pilih model dari katalog atau masukkan ID model manual.
5. Untuk menggunakan Auto Fallback, aktifkan fiturnya, atur prioritas slot, dan simpan API key provider cadangan yang diperlukan.

Tein AI tidak menyediakan API key, kredit API, atau kuota provider. Jangan menaruh API key di source code atau commit repository.

## Keamanan dan privasi

- API key dienkripsi menggunakan AES-GCM dengan key yang dikelola Android Keystore.
- Tidak ada fallback plaintext untuk API key jika proses enkripsi/dekripsi gagal; key yang tidak dapat dibaca harus dimasukkan kembali.
- Riwayat chat disimpan lokal pada perangkat dan belum disinkronkan ke backend/cloud.
- Pesan dan lampiran yang dikirim diproses oleh provider AI pilihan pengguna. Perhatikan kebijakan privasi dan penggunaan data provider tersebut.
- Google Credential Manager digunakan untuk pemilih akun. Nama/email akun ditampilkan secara lokal; versi ini belum memiliki backend autentikasi atau sinkronisasi identitas.
- Preview HTML membatasi JavaScript, akses file/konten, dan jaringan.

## Build APK

GitHub Actions `.github/workflows/android.yml` berjalan otomatis saat push ke branch `main`, atau dapat dijalankan manual melalui `workflow_dispatch`.

Toolchain CI:
- JDK 17
- Gradle 8.9
- Android SDK Platform 35
- Android Build Tools 35.0.0

Perintah build lokal:

```bash
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

APK debug dihasilkan pada:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Workflow menjalankan unit test, merakit APK, memverifikasi tanda tangan APK dengan `apksigner`, lalu mengunggah artifact selama 14 hari. Untuk mengambil APK terbaru, buka [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions), pilih run berstatus berhasil, lalu unduh artifact bernama `Tein-AI-v3.3.3-debug-run<NOMOR_BUILD>`.

## Batasan yang diketahui

- Riwayat masih menggunakan SharedPreferences JSON; Room belum diterapkan.
- Batas konteks 48.000 karakter belum memakai tokenizer khusus per provider/model.
- Lampiran binary tidak dijamin tetap tersedia setelah aplikasi dimulai ulang.
- Belum ada backup cloud atau sinkronisasi chat lintas perangkat.
- Belum ada penghitung token/biaya yang akurat untuk seluruh provider.
- Belum ada retry otomatis untuk mengulang request streaming POST yang sama.
- Dukungan model, gambar, PDF, harga, dan kuota bergantung pada provider serta model yang dipilih.
- Build yang sukses membuktikan pipeline kompilasi, unit test, dan signature check lulus; pengujian interaksi nyata tetap perlu dilakukan pada perangkat Android.

## Struktur dokumentasi

- `README.md` — gambaran aplikasi, fitur, setup, keamanan, dan build.
- `CHANGELOG.md` — riwayat perubahan per versi/build.
- `docs/AUTO_FALLBACK.md` — slot fallback, kondisi failover, dan batas biaya.
- `docs/REPOSITORY_REVIEW.md` — referensi yang ditinjau dan keputusan integrasinya.
