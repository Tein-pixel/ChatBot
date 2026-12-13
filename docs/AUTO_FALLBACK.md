# Auto Fallback — Tein AI 3.3.5

Auto Fallback mencoba rute model cadangan yang sudah dikonfigurasi ketika request utama mengalami kegagalan yang memenuhi syarat. Fitur ini dibatasi pada rute yang ditandai sebagai Free Tier di aplikasi. Auto Fallback **tidak** otomatis beralih ke model Groq/OpenAI berbayar atau model OpenRouter berbayar.

Model yang muncul di katalog atau slot fallback tidak menjamin model selalu tersedia, bebas kuota, atau dapat digunakan oleh setiap akun. Ketersediaan, limit, dan ketentuan dapat berubah di sisi provider.

## 12 slot default

Urutan default yang digunakan source Tein AI saat ini:

1. Gemini `gemini-3.8-flash`
2. Gemini `gemini-4-hydrogen`
3. Gemini `gemini-3.6-flash`
4. Gemini `gemini-3.5-flash-lite`
5. OpenRouter `deepseek/deepseek-v4-flash:free`
6. OpenRouter `deepseek/deepseek-r1:free`
7. OpenRouter `qwen/qwen3.6-plus:free`
8. OpenRouter `minimax/minimax-m2.5:free`
9. OpenRouter `nvidia/nemotron-3-ultra-550b-a55b:free`
10. OpenRouter `nvidia/nemotron-3.5-lightning:free`
11. OpenRouter `openai/gpt-oss-120b:free`
12. OpenRouter `openrouter/free`

Pengguna dapat mengganti model pada slot dan mengatur urutan prioritasnya. Pilihan slot disimpan secara lokal. Setiap provider cadangan memerlukan API key yang valid dan sudah disimpan di aplikasi.

## Cara validasi rute

- **Gemini:** pilihan dibatasi pada model yang didukung aplikasi dan tersedia pada endpoint daftar model untuk API key pengguna.
- **OpenRouter:** rute gratis harus ber-ID `:free`, memiliki harga input dan output nol menurut metadata katalog, serta mendukung input dan output teks. Endpoint non-chat seperti embedding, reranking, transkripsi, audio, moderasi, dan image-generation dikecualikan.
- **Groq dan OpenAI:** dapat digunakan sebagai provider utama sesuai konfigurasi dan billing provider, tetapi bukan rute Auto Fallback gratis.

DeepSeek V4.1 Flash 1017 dapat dipilih sebagai model OpenRouter melalui ID `deepseek/deepseek-v4.1-flash-1017`. ID ini merupakan rute berbayar pada katalog yang didukung aplikasi dan **tidak** termasuk 12 slot fallback gratis.

## Kondisi failover

Aplikasi dapat mencoba rute berikutnya pada kondisi seperti:
- Rate limit atau kuota provider (misalnya HTTP 429).
- Model/endpoint tidak tersedia.
- Gangguan sementara server provider.
- Kegagalan jaringan atau koneksi timeout.
- Error ukuran konteks atau request yang dikenali sebagai masalah batas input.

Error autentikasi/billing tertentu dapat menyebabkan provider yang sama dilewati untuk sisa percobaan dalam pesan tersebut. Tidak semua error otomatis memicu fallback.

## Melanjutkan jawaban parsial

Jika model utama sudah mengirim sebagian teks sebelum gagal:
1. Teks yang sudah diterima tetap disimpan pada percakapan.
2. Tein AI mengirim konteks percakapan beserta bagian jawaban yang sudah diterima ke model cadangan.
3. Model cadangan diminta melanjutkan dari bagian terakhir tanpa mengulang bagian yang sudah selesai.

Model cadangan dapat menghasilkan gaya, format, atau kualitas yang berbeda. Aplikasi tidak dapat menjamin kesinambungan sempurna, ketersediaan provider, kecepatan, atau hasil akhir.

## Model terakhir yang berhasil

Ketika Auto Fallback berhasil menyelesaikan jawaban melalui model cadangan, Tein AI menyimpan provider/model tersebut sebagai model aktif. Pesan berikutnya langsung dimulai dari model yang berhasil sehingga aplikasi tidak mengulang rute utama yang baru saja gagal. Jika pengguna mengganti provider atau model secara manual, pilihan baru itu menjadi prioritas.

## Biaya, kuota, dan kredensial

- Kuota Free Tier Gemini bergantung pada model, akun, wilayah, dan kebijakan Google.
- Rute OpenRouter `:free` dibatasi kebijakan dan kuota OpenRouter yang dapat berubah.
- API Groq dan OpenAI dapat menimbulkan biaya sesuai pemakaian dan pengaturan akun.
- DeepSeek V4.1 Flash 1017 yang dipilih melalui ID berbayar tetap menjadi tanggung jawab pengguna dan tidak digunakan Auto Fallback.
- Tein AI tidak membuat API key, menyediakan kredit, melewati rate limit, atau menjamin layanan gratis.
- Gunakan API key milik sendiri dan simpan melalui halaman Kelola API & Model. Jangan memasukkan key ke source code atau repository.

## Privasi

API key dienkripsi di perangkat menggunakan Android Keystore. Pesan dan lampiran yang diperlukan dikirim ke provider AI yang sedang digunakan untuk diproses. Riwayat percakapan Tein AI disimpan lokal di perangkat dan tidak disinkronkan ke server Tein AI.
