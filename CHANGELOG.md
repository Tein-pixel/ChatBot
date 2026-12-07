# Changelog

## [3.3.3] — 2026-12-08

**Status:** reliability update  
**versionCode:** 16  
**Build:** otomatis melalui [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)

### Diperbaiki
- Request kini memakai mode respons yang dipilih pengguna. Tombol Berpikir menjadi override ke mode DEEP; pilihan Cepat/Berpikir/Berpikir lebih keras tidak lagi tertimpa menjadi FAST secara default.
- Draft composer hanya dikosongkan setelah `ChatViewModel.sendMessage` menerima pesan. Validasi API key, input kosong, atau status streaming yang menolak pengiriman tidak menghapus draft.
- Riwayat dan ekspor tidak lagi memotong otomatis percakapan menjadi 40 item. Validasi impor juga tidak lagi membatasi jumlah item secara terpisah; batas ukuran berkas backup 24 MB tetap berlaku.
- Stream Gemini memeriksa `finishReason`; Groq/OpenRouter memeriksa `finish_reason` dan marker `[DONE]`; OpenAI tetap wajib menerima `response.completed`. Respons yang berhenti karena batas token atau stream terputus ditandai belum lengkap.
- Payload SSE JSON yang tidak valid sekarang menghasilkan error eksplisit, bukan dilewati diam-diam.
- Workflow mengunduh source berdasarkan `GITHUB_SHA` agar APK dibangun dari commit pemicu yang tepat, lalu menjalankan unit test sebelum assemble APK.

### Pengujian
- Ditambahkan unit test untuk pemetaan mode request dan klasifikasi alasan akhir stream.
- Build pipeline menjalankan `testDebugUnitTest` sebelum `assembleDebug`.

### Batasan yang tetap ada
- Riwayat masih menggunakan satu JSON di SharedPreferences. Penghapusan batas 40 mencegah hilangnya chat secara diam-diam, tetapi koleksi yang sangat besar dapat memperlambat parsing/penyimpanan; migrasi Room tetap menjadi pekerjaan terpisah.
- Batas import backup masih 24 MB.
- Jika provider menghentikan respons karena batas token, Tein AI menandai jawaban parsial. Auto Fallback dapat mencoba rute lain bila aktif; tanpa fallback, pengguna tetap perlu melanjutkan secara manual.

## [3.3.2] — 2026-12-07

**Status:** versi aplikasi saat ini  
**versionCode:** 15  
**Build:** otomatis melalui [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)

### Diperbaiki
- Draft yang belum terkirim disimpan per ID percakapan di ViewModel, sehingga tidak hilang saat berpindah chat dan tetap hidup selama ViewModel dipertahankan oleh Android. Teks draft panjang tidak dimasukkan ke SavedState Bundle; draft belum dijanjikan bertahan setelah proses aplikasi dimatikan.
- Dialog Pengaturan, Kelola API, Skill, Backup, dan URI kamera memakai `rememberSaveable` agar state penting dapat dipulihkan saat Activity dibuat ulang.
- Provider utama yang dipilih pengguna (termasuk Groq dan OpenAI) kini dipertahankan saat aplikasi dibuka kembali. Status Free Tier hanya membatasi Auto Fallback, bukan pemilihan provider utama.
- Penghapusan daftar model obsolete yang salah menganggap beberapa model yang masih terdaftar sebagai usang. ID model manual/custom dipertahankan; hanya migrasi alias lama yang diketahui tetap diterapkan.
- Pengelolaan ID stream menjadi thread-safe karena callback streaming berjalan di IO sementara aksi UI berjalan di Main.
- Pembacaan lampiran kini memeriksa batas ukuran sambil membaca stream, bukan sesudah seluruh file dimuat ke RAM. Batas tetap 12 MB untuk file umum/gambar dan 8 MB untuk PDF.
- Timeout baca SSE dinaikkan dari 45 menjadi 120 detik untuk mengurangi kegagalan prematur saat model reasoning membutuhkan jeda lebih lama.

### Batasan yang tetap dipertahankan
- Riwayat chat masih disimpan lokal di SharedPreferences JSON; migrasi Room/SQLite ditunda karena perlu migrasi dan pengujian data yang terpisah.
- Binary lampiran gambar/PDF tetap tidak disalin ke riwayat lokal atau backup; penyimpanan permanen lampiran membutuhkan file-store dan siklus penghapusan yang dirancang khusus.
- Context window tetap memakai batas maksimal 16 pesan dan sekitar 48.000 karakter; batas ini belum disesuaikan dengan tokenizer maupun ukuran konteks tiap model. Estimasi token/biaya belum ditambahkan karena tokenisasi dan harga berbeda antar model/provider.
- Auto Fallback tetap dibatasi pada 12 slot yang dapat diatur ulang; penambahan slot bebas tidak diperlukan untuk memperbaiki reliability.
- Certificate pinning, cloud sync, retry request coding otomatis, dan refactor state streaming besar tidak diterapkan pada patch ini karena berpotensi mengurangi kompatibilitas atau menduplikasi request berbayar.

Semua perubahan penting Tein AI dicatat di dokumen ini. Versi aplikasi mengacu pada `versionName` dan `versionCode` di `app/build.gradle.kts`; nomor Build mengacu pada GitHub Actions.

## [3.3.1] — 2026-12-07

**Status:** versi aplikasi saat ini  
**versionCode:** 14  
**Build terakhir yang memuat perubahan kode aplikasi dan berhasil:** [GitHub Actions untuk branch `main`](https://github.com/Tein-pixel/ChatBot/actions)

### Ditambahkan
- DeepSeek V4.1 Flash 1017 ke katalog OpenRouter menggunakan ID model berbayar `deepseek/deepseek-v4.1-flash-1017`. Model ini tetap dapat dipilih manual, tetapi tidak dimasukkan ke Auto Fallback gratis.
- Gemini 3.1 Flash-Lite ke daftar model Gemini yang didukung.
- Pemilih slot Auto Fallback: pengguna dapat mengganti model pada slot, mengatur urutannya, dan menyimpan konfigurasi hingga 12 slot.
- Katalog model provider yang lebih mutakhir: Groq dan OpenRouter mengambil daftar dari endpoint model, sedangkan Gemini/OpenAI memeriksa ketersediaan model melalui API masing-masing.
- Aksi tekan lama pada pesan pengguna tanpa memaksa seleksi teks.
- Perilaku awal aplikasi yang membuka obrolan baru setelah proses aplikasi dimulai ulang.

### Diubah
- Auto Fallback menggunakan tepat 12 slot default yang dapat dikonfigurasi. Hanya rute Free Tier yang memenuhi aturan aplikasi yang digunakan sebagai rute cadangan.
- Katalog OpenRouter memvalidasi rute gratis berdasarkan harga input/output nol serta dukungan input dan output teks; model berbayar yang dipilih secara eksplisit diberi perlakuan terpisah.
- Katalog Groq memfilter endpoint non-chat seperti audio, transkripsi, embedding, ranking dan moderasi.
- Composer disusun ulang menjadi dua area: editor multiline di bagian atas dan baris kontrol tetap di bagian bawah.
- Tombol lampiran, Berpikir, informasi, dan panah kirim tetap sejajar di baris kontrol; posisinya tidak lagi dipengaruhi tinggi teks.
- Editor bertambah tinggi dari satu baris hingga maksimum enam baris (144 dp), lalu menggulir isi secara internal agar bagian teks yang sedang diedit tetap terlihat.
- Enter menambahkan baris baru dan tombol panah menjadi satu-satunya aksi kirim.
- Pengiriman prompt mempertahankan indentasi dan baris baru agar struktur kode tidak diratakan.
- Penyusunan frame awal chat diperbaiki agar tampilan di balik splash lebih siap saat splash menghilang.

### Diperbaiki
- Referensi ID model pada pemilih Auto Fallback dan dropdown slot.
- Urutan dan jumlah slot default Auto Fallback agar konsisten dengan 12 slot.
- Katalog model Groq/OpenRouter dan penanganan model chat yang tersedia.
- Input panjang yang sebelumnya tenggelam/tidak sejajar karena editor dan tombol kontrol ditempatkan di satu baris yang sama.

### Catatan build
Workflow Android APK berjalan otomatis pada setiap push ke `main`. Periksa run terbaru di [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions) untuk status kompilasi, verifikasi tanda tangan, dan artifact. Keberhasilan pipeline tidak menggantikan pengujian langsung pada perangkat.

## [3.3.0] — 2026-12-07

### Ditambahkan
- Katalog model Gemini, Groq, dan OpenRouter yang diperluas.
- Pemilihan dan penyimpanan konfigurasi 12 slot Auto Fallback.
- Pemilih slot fallback serta pengaturan urutan rute.
- Dukungan penemuan model chat Groq tambahan, termasuk rute Qwen dan Llama yang tersedia pada endpoint.
- Aksi tekan lama pada pesan pengguna.

### Diperbaiki
- Lapisan splash agar tidak menggandakan tampilan chat.
- Perilaku pemilihan model fallback dan interaksi riwayat/pesan.

## [3.2.2] — 2026-12-07

### Diubah
- Penyempurnaan footer/profil akun.
- Penjelasan mode Berpikir diperjelas agar pengguna mengetahui bahwa kemampuan reasoning bergantung pada dukungan model/provider.

## [3.2.1] — 2026-12-07

### Diperbaiki
- Pemilihan konteks percakapan untuk request provider agar urutan konteks dimulai dengan giliran pengguna yang valid.

## [3.2.0] — 2026-12-07

### Ditambahkan
- Backup dan ekspor riwayat percakapan ke JSON serta impor backup.
- Pengelolaan batas konteks agar request ke provider tidak mengirim seluruh riwayat tanpa batas.

### Diubah
- Penanganan keyboard dan input chat disempurnakan.

## [3.1.0] — 2026-12-07

### Ditambahkan
- Renderer jawaban Markdown yang lebih lengkap dan teks yang dapat dipilih.
- Dukungan tabel Markdown.
- Syntax highlighting untuk blok kode dengan Prism.
- Kartu kode dan aksi salin kode.
- Preview artefak HTML di dalam aplikasi.

## [3.0.0] — 2026-12-07

### Ditambahkan
- Integrasi OpenAI melalui Responses API dengan streaming.
- Penemuan model provider dan katalog model yang dapat diperbarui.
- Registry rute Free Tier untuk provider yang didukung.
- Auto Fallback yang dibatasi pada rute gratis; model Groq/OpenAI dan rute OpenRouter berbayar tidak dipilih otomatis.

## [2.4.0] — 2026-12-07

### Ditambahkan
- Auto Fallback untuk mencoba provider/model cadangan saat request utama terkena limit atau kegagalan yang memenuhi syarat.
- Pemisahan rute fallback gratis dari model API berbayar.
- Penyimpanan hasil parsial dan upaya melanjutkan jawaban saat perpindahan model.

---

## Catatan versi dan cakupan

- Versi aplikasi pada source saat ini adalah **3.3.3** dengan **versionCode 16**. Nomor build GitHub Actions tidak otomatis menaikkan `versionName`.
- Daftar model dan status Free Tier dapat berubah mengikuti API, harga, kuota, dan kebijakan provider.
- Changelog merangkum perubahan yang terlihat pada source, dokumentasi, dan riwayat commit repository. Fitur yang pernah dibahas tetapi belum ada dalam source tidak dicatat sebagai fitur yang sudah dirilis.
