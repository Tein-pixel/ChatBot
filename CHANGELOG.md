# Changelog

Semua perubahan penting Tein AI dicatat di dokumen ini. Versi aplikasi mengacu pada `versionName` dan `versionCode` di `app/build.gradle.kts`; nomor Build mengacu pada GitHub Actions.

## [3.3.1] — 2026-12-07

**Status:** versi aplikasi saat ini  
**versionCode:** 14  
**Build terakhir yang memuat perubahan kode aplikasi dan berhasil:** GitHub Actions [#116](https://github.com/Tein-pixel/ChatBot/actions/runs/47830551221)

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
Build #116 adalah workflow untuk refactor composer pada source saat ini. Hasil akhir kompilasi APK, verifikasi tanda tangan, dan unggah artifact dapat diperiksa langsung pada [GitHub Actions #116](https://github.com/Tein-pixel/ChatBot/actions/runs/47830551221). Keberhasilan pipeline tidak menggantikan pengujian langsung pada perangkat.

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

- Versi aplikasi pada source saat ini adalah **3.3.1** dengan **versionCode 14**. Build #116 tetap memakai versi aplikasi 3.3.1; nomor build tidak otomatis menaikkan `versionName`.
- Daftar model dan status Free Tier dapat berubah mengikuti API, harga, kuota, dan kebijakan provider.
- Changelog merangkum perubahan yang terlihat pada source, dokumentasi, dan riwayat commit repository. Fitur yang pernah dibahas tetapi belum ada dalam source tidak dicatat sebagai fitur yang sudah dirilis.
