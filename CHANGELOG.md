# Changelog

## [3.3.6] — 2026-12-13

**Status:** integrasi provider Nano-GPT Subscription API  
**versionCode:** 19  
**Build:** otomatis melalui [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)

### Ditambahkan
- Provider Nano-GPT pada menu Kelola API & Model dengan penyimpanan API key terenkripsi yang sudah digunakan provider lain.
- Katalog dinamis dari `GET /api/subscription/v1/models?detailed=true`; hanya model subscription yang tersedia ditampilkan.
- Streaming chat OpenAI-compatible melalui `POST /api/subscription/v1/chat/completions`.
- Auto-refresh katalog ketika Nano-GPT dipilih, saat aplikasi dibuka dengan key tersimpan, dan setelah key baru disimpan.
- Model aktif otomatis disesuaikan ke ID pertama yang masih tercakup bila model tersimpan tidak lagi ada di daftar subscription.
- Guard pengiriman agar model Nano-GPT di luar katalog subscription yang dimuat tidak dapat dipanggil.

### Batas akses dan biaya
- Label provider menggunakan **PRO INCLUDED**, bukan GRATIS untuk akun Nano-GPT Free.
- Pemakaian memerlukan Nano-GPT Pro aktif dan kuota subscription yang masih tersedia.
- Pengguna perlu mengatur API key ke **Billing mode: Subscription only** pada Nano-GPT. Aplikasi tidak dapat mengubah pengaturan billing akun dari jarak jauh.
- Nano-GPT tidak dimasukkan ke Auto Fallback gratis dan Web Search belum diintegrasikan pada provider ini.
- Katalog menyaring model yang secara eksplisit menandai bypass/uncensored/NSFW; ID model lainnya mengikuti daftar resmi subscription Nano-GPT.

### Validasi
- Ditambahkan unit test untuk penyaringan katalog Nano-GPT dan pembatasan Auto Fallback/Web Search.
- API key tidak ditulis ke source code, changelog, atau repository.
- Build dan tes harus lulus pada GitHub Actions sebelum APK dinyatakan siap.

## [3.3.5] — 2026-12-13

**Status:** katalog model live dan persistensi model fallback  
**versionCode:** 18  
**Build:** otomatis melalui [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)

### Diperbaiki
- Katalog OpenRouter kini menampilkan semua model live yang mendukung chat completions dengan input dan output teks, tidak lagi membatasi model berbayar ke empat ID.
- Katalog Gemini menampilkan model yang tersedia pada API key dan mendukung `generateContent`, termasuk ID baru di luar daftar bawaan.
- Katalog OpenAI mengenali keluarga GPT, O1/O3/O4, Codex, dan ChatGPT yang tersedia pada akun.
- Dropdown model memiliki kolom pencarian agar katalog yang lebih besar tetap mudah digunakan.
- Kegagalan refresh atau respons katalog kosong tidak lagi menghapus daftar model terakhir/bawaan.
- Setelah Auto Fallback berhasil melalui model cadangan, model tersebut disimpan sebagai model aktif. Pesan berikutnya langsung memakai model yang berhasil dan tidak mengulang rute utama yang baru gagal.
- Status streaming biasa berubah menjadi **Menjawab…**; mode berpikir aktif menampilkan **Berpikir…**.

### Validasi
- Ditambahkan unit test untuk penyaringan modalitas model OpenRouter dan keluarga model OpenAI.
- ID model bawaan yang sudah ada dan 12 slot Auto Fallback tetap dipertahankan.
- Workflow Android berjalan otomatis setelah push ke `main`; APK terverifikasi setelah Actions lulus.

## [3.3.4] — 2026-12-12

**Status:** native Web Search integration  
**versionCode:** 17  
**Build:** otomatis melalui [GitHub Actions](https://github.com/Tein-pixel/ChatBot/actions)

### Ditambahkan
- Menambahkan integrasi pencarian web native ke jalur request provider; bukan sekadar prompt yang meminta model berpura-pura browsing.
- Gemini memakai Google Search grounding.
- OpenAI memakai tool `web_search` pada Responses API.
- OpenRouter memakai server-side `openrouter:web_search`, dengan batas maksimal dua penggunaan pencarian per request.
- Groq memakai Browser Search hanya untuk model GPT-OSS yang didukung; jalur ini memakai respons non-streaming sesuai persyaratan tool provider.
- Menambahkan toggle **Pencarian Web** di menu tombol tambah (+). Pengaturan aktif secara default dan disimpan secara lokal.
- Menambahkan deteksi permintaan penelusuran eksplisit dan pertanyaan yang memerlukan informasi terkini.
- Mengumpulkan metadata sitasi dari respons provider dan menambahkan tautan sumber ke jawaban ketika tersedia.
- Menambahkan petunjuk di menu ketika model Groq yang dipilih belum mendukung Browser Search.

### Pengujian dan kompatibilitas
- Menambahkan unit test untuk dukungan pencarian per provider/model dan deteksi maksud pencarian.
- API key pencarian terpisah tidak diperlukan; integrasi menggunakan API key provider yang telah disimpan.
- Ketersediaan tool, kuota, limit, dan biaya mengikuti provider serta model. Provider tidak selalu mengembalikan metadata URL sitasi.
- Model Groq selain GPT-OSS yang didukung tidak menerima Browser Search; aplikasi memberi petunjuk agar pengguna mengganti model, bukan mengklaim telah melakukan pencarian.

## [3.3.3] — 2026-12-08

**Status:** reliability, composer, dan streaming update  
**versionCode:** 16  
**Build terverifikasi:** [GitHub Actions #135](https://github.com/Tein-pixel/ChatBot/actions/runs/47961919912)  
**Commit:** `7d2f7a8`

### Perubahan composer dan UI
- Composer kini memiliki dua keadaan adaptif: keadaan kosong memakai layout ringkas dua tingkat; ketika draft mulai berisi, composer berubah menjadi satu baris horizontal.
- Dalam keadaan kosong, placeholder berada di area input atas dan kontrol berada pada baris bawah.
- Saat mengetik, area teks menggunakan ruang tengah. Tombol tambah dan kirim tetap berada dalam composer.
- Tinggi input multiline bertambah sampai maksimum lima baris; setelah itu input menggulir kontennya sendiri.
- Kontrol Berpikir dan informasi tetap tersedia melalui menu tombol tambah ketika pengguna sedang mengetik. Menu tersebut juga mempertahankan akses ke kamera, foto, file, skill/plugin, dan pilihan mode respons.
- Perataan input dan tombol dibuat konsisten untuk keadaan kosong maupun mengetik.
- Composer tetap menggunakan penyesuaian IME dan navigation bar.

### Performa streaming dan Auto Fallback
- Menambahkan pembatasan frekuensi publish state UI selama streaming dengan interval sekitar 75 ms agar pembaruan teks tidak memicu recomposition berlebihan.
- Memisahkan cadence pembaruan UI dari cadence penyimpanan riwayat selama streaming; penyimpanan berkala dibatasi sekitar 650 ms dan hasil akhir tetap disimpan.
- Auto-scroll memakai `scrollToItem` selama stream berlangsung dan smooth-scroll setelah selesai agar animasi tidak dimulai ulang pada setiap potongan teks.
- Menambahkan exponential backoff antar-rute Auto Fallback untuk kegagalan sementara: HTTP 429 memakai jeda 1/2/4 detik; HTTP 408/500/502/503/504 serta I/O memakai 0,5/1/2 detik.
- Backoff hanya memberi jeda sebelum mencoba rute fallback berikutnya. Tidak menambahkan retry otomatis terhadap request streaming POST yang sama.

### Pengujian dan build
- Menambahkan unit test untuk interval publish streaming dan perhitungan exponential backoff.
- Build #135 berhasil menjalankan `testDebugUnitTest` dan `assembleDebug`.
- Verifikasi tanda tangan APK melalui `apksigner` berhasil.
- Artifact debug APK berhasil diunggah ke GitHub Actions.

### Fondasi yang dipertahankan
- Thread-safety daftar stream aktif menggunakan `ConcurrentHashMap.newKeySet()`.
- Batas ukuran lampiran tetap 12 MB untuk file umum/gambar dan 8 MB untuk PDF.
- Timeout jaringan tetap 30 detik untuk koneksi, 120 detik untuk baca, dan 60 detik untuk tulis.
- Kunci API tetap dienkripsi menggunakan Android Keystore AES-GCM.
- HTML preview tetap membatasi JavaScript, akses file/konten, dan pemuatan jaringan.
- Katalog, request provider, format riwayat, serta API key tidak dirombak pada patch ini.

### Tidak diterapkan dengan sengaja
- Migrasi SharedPreferences ke Room ditunda karena harus disertai migrasi riwayat lama dan pengujian kompatibilitas.
- Tokenizer universal tidak dipasang. Batas konteks 48.000 karakter tetap merupakan heuristik karakter, bukan ukuran token akurat.
- Retry HTTP generik untuk request POST streaming tidak dipasang untuk menghindari request duplikat atau biaya ganda.
- Certificate pinning tidak ditambahkan karena rotasi sertifikat provider dapat memutus koneksi aplikasi.
- Cloud sync, token counter universal, dan export per-chat belum ditambahkan.
- Animasi dekoratif tambahan tidak diprioritaskan karena tidak memperbaiki fungsi inti.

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

### Perbaikan input dan pesan error (patch lanjutan 8 Desember 2026)
- Menyatukan composer menjadi satu `BasicTextField` yang tetap hidup selama transisi layout kosong → mengetik. Ini mencegah field kehilangan fokus dan keyboard tertutup setelah karakter pertama.
- Placeholder "Tanyakan apa saja" diposisikan pada tengah vertikal area input bagian atas.
- Ketika draft menjadi multiline, composer kembali menyediakan baris kontrol bawah agar teks tidak bertabrakan dengan tombol.
- Respons error HTTP yang berbentuk JSON diringkas menjadi pesan provider yang terbaca; status HTTP dan body asli tetap tersedia untuk klasifikasi fallback.
- Menambahkan unit test untuk ekstraksi pesan error provider dari JSON dan fallback ketika body bukan JSON.

## [3.3.2] — 2026-12-07

**Status:** rilis sebelumnya  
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

**Status:** rilis sebelumnya  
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

- Versi aplikasi pada source saat ini adalah **3.3.5** dengan **versionCode 18**. Nomor build GitHub Actions tidak otomatis menaikkan `versionName`.
- Daftar model dan status Free Tier dapat berubah mengikuti API, harga, kuota, dan kebijakan provider.
- Changelog merangkum perubahan yang terlihat pada source, dokumentasi, dan riwayat commit repository. Fitur yang pernah dibahas tetapi belum ada dalam source tidak dicatat sebagai fitur yang sudah dirilis.
