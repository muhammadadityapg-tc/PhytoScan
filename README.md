# PhytoScan — Deteksi Penyakit Daun Kentang Berbasis AI On-Device

**PhytoScan** adalah aplikasi Android berbasis kecerdasan buatan (*on-device AI*) untuk mendeteksi kondisi kesehatan daun tanaman kentang (*Solanum tuberosum*) secara lokal tanpa memerlukan koneksi internet.

---

## Cara Penggunaan Aplikasi

1. **Buka Aplikasi PhytoScan** di perangkat Android.
2. **Pilih Sumber Gambar Daun:**
   - Tekan tombol **Kamera** untuk memotret langsung helai daun kentang (izinkan akses kamera saat pertama kali digunakan).
   - Atau tekan tombol **Galeri / File** untuk memilih foto daun kentang yang tersimpan di perangkat.
3. **Jalankan Pemindaian:**
   - Pastikan foto pratinjau sudah tampil di layar, lalu tekan tombol **Analisis Daun**.
4. **Baca Hasil Diagnosis:**
   - Aplikasi akan menampilkan status utama kondisi daun (*Early Blight*, *Late Blight*, atau *Healthy*) beserta persentase keyakinan model.
   - Periksa grafik batang horizontal pada bagian **Distribusi Probabilitas Model** untuk melihat perbandingan persentase setiap kelas (Hijau = Sehat, Oranye = Bercak Kering, Merah = Busuk Daun).
   - Baca bagian **Saran Penanganan** untuk langkah pengendalian awal yang direkomendasikan.
5. **Cek Riwayat Pemindaian:**
   - Setiap hasil pemindaian daun yang valid otomatis tersimpan secara lokal di database perangkat dan dapat dilihat kembali pada tab **Riwayat**.

---

## Masalah

1. Penyakit bercak kering (*Early Blight*) dan busuk daun (*Late Blight*) pada tanaman kentang sering kali terlambat dikenali atau keliru diidentifikasi secara visual, sehingga berisiko menurunkan hasil panen secara signifikan.
2. Sistem deteksi penyakit tanaman berbasis komputasi awan (*cloud*) membutuhkan koneksi internet yang stabil, padahal area lahan pertanian sering memiliki keterbatasan jaringan.
3. Model klasifikasi citra standar kerap memaksakan prediksi pada gambar non-daun maupun citra yang kurang jelas jika tidak disertai mekanisme validasi masukan.

---

## Tujuan

1. Membangun aplikasi Android yang mampu mengklasifikasikan citra daun kentang ke dalam tiga kategori kondisi (*Early Blight*, *Late Blight*, dan *Healthy*) secara cepat dan akurat di perangkat pengguna.
2. Menyediakan antarmuka hasil diagnosis yang mudah dipahami melalui visualisasi grafik persentase probabilitas serta panduan penanganan awal penyakit.
3. Menghadirkan sistem pemindaian yang dapat beroperasi sepenuhnya secara luring (*offline*) sekaligus menyimpan riwayat pemeriksaan secara lokal.

---

## Solusi

1. **Klasifikasi AI On-Device (LiteRT / TensorFlow Lite):** Melatih model jaringan saraf tiruan (*Convolutional Neural Network*) menggunakan dataset daun kentang PlantVillage, lalu mengonversinya ke format `.tflite` agar inferensi berjalan langsung di ponsel Android tanpa server eksternal.
2. **Validasi Pra-pemrosesan & Ambang Batas:** Menerapkan penyaringan rasio pigmen daun berbasis ruang warna HSV sebelum inferensi serta batas minimum skor keyakinan untuk menolak citra non-vegetasi atau gambar yang terlalu buram.
3. **Visualisasi & Penyimpanan Lokal:** Menampilkan perbandingan skor prediksi dalam bentuk grafik bar horizontal berbasis Material 3 dan menyimpan riwayat pemindaian valid ke dalam basis data lokal SQLite.

---

## Batasan Masalah

1. **Ruang Lingkup Objek dan Kelas Klasifikasi:** Sistem dirancang khusus untuk mendeteksi kondisi kesehatan citra daun kentang dengan tiga kelas keluaran, yaitu *Early Blight* (bercak kering), *Late Blight* (busuk daun), dan *Healthy* (daun sehat) berdasarkan dataset publik PlantVillage.
2. **Asumsi Citra Masukan dan Klasifikasi Tertutup:** Citra masukan diasumsikan berupa foto tunggal helai daun kentang dengan pencahayaan memadai. Model menerapkan pendekatan *closed-set classification* berbasis fungsi aktivasi *Softmax*, sehingga tidak dirancang untuk mengenali spesies tanaman lain maupun objek non-tanaman secara spesifik.
3. **Pra-pemrosesan dan Validasi Ambang Batas:** Penyaringan ruang warna HSV dan ambang batas keyakinan minimum berfungsi sebagai validasi awal untuk menolak citra yang tidak memenuhi karakteristik pigmen daun atau memiliki keyakinan rendah, bukan sebagai model pengenal spesies tumbuhan.
4. **Arsitektur Komputasi Lokal:** Seluruh proses klasifikasi dijalankan secara lokal di perangkat pengguna menggunakan TensorFlow Lite (*LiteRT*) tanpa bergantung pada koneksi internet maupun komputasi awan.
5. **Platform Implementasi dan Fitur Aplikasi:** Aplikasi dikembangkan secara *native* untuk Android menggunakan bahasa Kotlin dengan input dari kamera maupun penyimpanan lokal, serta penyimpanan riwayat menggunakan SQLite.
6. **Sifat Rekomendasi Penanganan:** Informasi saran penanganan yang ditampilkan bersifat edukatif sebagai langkah pencegahan dan penanganan awal, sehingga tidak menggantikan pemeriksaan agronomis secara langsung di lapangan.