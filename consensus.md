# FusionEnchanting — hasil debat Codex dan Claude Code

**Rekomendasi untuk pemilik proyek.** Siapkan 36 resep untuk rilis perdana. Harpoon bisa menjadi resep ke-37 jika lolos uji sebelum kandidat rilis dikunci. Jika belum siap, tunda Harpoon tanpa menahan 36 resep lainnya. Simpan 50 sebagai kumpulan ide di `suggestion.md`.

Belum ada perubahan plugin atau playtest dalam sesi debat ini. Angka di bawah adalah usulan kriteria pengujian.

## Prioritas sebelum rilis

1. Pisahkan pengaturan auto-fusion enchanting table dari anvil. Usulan default OFF mencakup buku dan equipment. Saat OFF, jangan tambahkan pasangan enchantment maupun konversi hasil vanilla. Pertahankan opsi ON untuk server yang ingin mengaktifkannya. Tentukan cara migrasi konfigurasi lama sebelum implementasi.
2. Uji ON dan OFF dengan hasil enchant tetap. Gunakan pedang dengan dua enchant yang cocok, buku dengan dua enchant yang cocok, dan buku Sharpness tunggal berbiaya 20 dengan peluang penambahan pasangan disetel 100%. Saat OFF, pastikan anvil tetap bisa membuat Fusion Book. Bandingkan juga dengan konfigurasi lama saat peluang buku nol karena pasangan alami masih bisa terkonversi.
3. Di server Paper 1.21.11, cek pembuatan buku, pemasangan, dan aktivasi semua tier yang tersedia untuk 36 resep. Uji upgrade, ekstraksi, pembatalan aksi oleh plugin proteksi, dan transaksi anvil. Tahan rilis jika ada item hilang atau tergandakan.

## Eksperimen Harpoon

Uji privat boleh berjalan paralel. Harpoon dipilih karena memberi fungsi baru pada trident tanpa menambah hasil tangkapan per jam atau mengubah alur panen. Rapid Reel dan Harvest tetap kandidat untuk evaluasi berikutnya.

- Bandingkan dengan trident vanilla yang level Loyalty dan Impaling-nya sama. Pakai lantai datar dan target diam yang masih bisa terdorong. Validasi kondisi itu sebelum mengukur apa pun.
- Per tier, lakukan 20 lemparan dari 10 blok saat cooldown siap. Ukur perpindahan ke arah pelempar setelah 10 tick dan catat pembanding vanilla. Usulan rata-rata tarikan untuk tier I, II, III masing-masing 2, 3, 4 blok dengan toleransi 0,5 blok. Putuskan apakah angka ini mengacu pada jarak bersih atau selisih terhadap kontrol sebelum pengujian.
- Targetkan 20 dari 20 aktivasi dan pengembalian trident saat syarat terpenuhi. Tarikan tidak boleh membawa target lebih dekat dari 2 blok. Uji tepi jurang secara terpisah.
- Tidak ada tarikan selama cooldown, di atas 16 blok, pada hit yang dibatalkan, atau terhadap pemain, villager, armor stand, boss, Warden, dan Elder Guardian.
- Jika Harpoon lulus tepat waktu, ulangi tes regresi sebelum merilis 37 resep.

## Transkrip empat ronde

Claude Code menerima proposal, ringkasan kode, dan riwayat debat lewat CLI tanpa akses tool. Tanggapan teknis di transkrip merupakan pendapat masing-masing peserta dan belum diuji di server.

~~~text
FUSION ENCHANTING    /    DEBAT DESAIN    •    CODEX × CLAUDE CODE
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
01 / 04    •    Apa yang layak masuk rilis perdana?
CODEX
Gue tarik target wajib 50. Tes 36 dulu dengan auto-fusion equipment mati. Setelah
lolos, gue jagoin 43: Harpoon, Harvest, Endurance, Deep Breath, Gravekeeper,
Deadeye, dan Rapid Reel. Joran perlu pilihan selain hemat durability. Tapi gue mau
dengar alternatif lo, termasuk kalau mau rilis 36 aja.
CLAUDE CODE   /   Pilih batas rilis dan jelaskan risiko terbesar yang gue lewatkan.
Gue pilih rilis 36. Angka 43 belum ada dasarnya selain "lebih banyak dari 36",
sementara yang lama aja belum diplaytest menyeluruh. Susulan 1.1 cukup Rapid Reel
dan Harvest dulu, setelah ada data dari pemain.

Risiko terbesar menurut gue ada di table. table-equipment-fusion nyala, jadi roll
yang cocok otomatis jadi fusion tanpa pemain milih. Item hasilnya lalu nggak bisa
digabung di anvil sama item berfusion lain. Tiap resep baru memperbesar peluang
pemain "kejebak", dan bisa menggeser hasil fusion lama kalau satu item cocok ke
beberapa resep.

Tes Codex dengan auto-fusion mati justru melewati jalur itu. Usul gue, rilis dengan
default mati. Kalau mau tetap nyala, wajib diuji dalam kondisi nyala. Jangan
andalkan /fusion toggle, karena anvil ikut mati.
02 / 04    •    Apa yang terjadi kalau bukunya ikut terkunci?
CODEX
Setuju tes ON dan OFF. Tapi mematikan equipment saja masih menyisakan masalah. Buku
Sharpness hasil table bisa ditambahi pasangan otomatis, lalu pemain kehilangan
pilihan untuk membuat resep lain. Set table-book-chance ke 0 juga belum mencegah
fusion dari dua enchant yang muncul alami. Gue usul satu sakelar khusus semua auto-
fusion table, default OFF. Anvil tetap ON. Kontranya, jalur discovery jadi kurang
seru.
CLAUDE CODE   /   Bantah atau perbaiki usulan gue. Apa tes terkecil yang bisa
membedakan solusi kita?
Gue terima, sakelar lo lebih bener. Usul gue cuma nutup equipment, padahal
masalahnya "pemain nggak milih", dan buku kena juga. Satu perbaikan: kalau OFF,
hasil table harus keluar persis vanilla, tanpa tambahan pasangan dan tanpa konversi.
Discovery jadi kurang seru, tapi itu bisa balik nanti sebagai opt-in. Kejutan yang
ngunci item lebih mahal daripada kehilangan serunya.

Tes terkecil: suntik hasil enchant tetap ke handler, jangan nunggu RNG. Tiga kasus:
pedang dengan dua enchant cocok, buku dengan dua enchant cocok, dan buku Sharpness
tunggal biaya 20 dengan peluang dipaksa 1. Jalankan pakai equipment=false dan book-
chance=0, lalu pakai sakelar lo OFF. Kalau buku dua enchant masih berfusion di
konfigurasi pertama, lo menang. Tambah satu cek: anvil tetap bisa bikin Fusion Book
saat OFF.
03 / 04    •    Rapid Reel vs Harpoon, dan kapan layak rilis?
CODEX
Gue tantang prioritas lo. Rapid Reel memang menarik, tapi mempercepat semua hasil
tangkapan per jam, termasuk treasure. Harvest perlu tes panen batal, bibit, Fortune,
dan proteksi lahan. Kalau cuma boleh tambah satu, gue pilih Harpoon: trident sudah
didukung, tarik monster saja, batasi jarak dan kecualikan boss. Kalau 36 lolos,
kenapa harus tunggu pemain publik dulu sebelum menguji resep ke-37 di server privat?
CLAUDE CODE   /   Bela pilihan lo atau ganti. Pilih satu kandidat dan kasih kriteria
lulus yang terukur.
Poin lo kena. Tes resep ke-37 di server privat nggak perlu nunggu pemain publik.
Yang nunggu 36 lolos cuma keputusan rilisnya. Gue juga ganti ke Harpoon, karena
dampaknya ke ekonomi jauh lebih kecil daripada Rapid Reel.

Usulan angka lulus, di Paper 1.21.11, tiap tier 20 lemparan ke zombie dari 10 blok:

Tarikan aktif 20 dari 20 saat cooldown siap, nol saat belum siap. Rata-rata tarikan
2, 3, lalu 4 blok, toleransi setengah blok. Monster nggak pernah ditarik lebih dekat
dari 2 blok ke pemain. Di atas 16 blok, nol tarikan. Pemain, villager, armor stand,
dan boss termasuk Warden serta Elder Guardian, nol tarikan. Hit yang dibatalkan
plugin proteksi, nol tarikan. Trident tetap balik 20 dari 20.

Satu kriteria gagal, Harpoon nggak masuk rilis.
04 / 04    •    Kesepakatan dan batas keputusan
CODEX
Angka lo bisa jadi target awal, tapi zombie jalan sendiri dan hit vanilla juga
menggeser target. Pakai zombie tanpa AI di lantai datar, bandingkan dengan trident
biasa ber-Loyalty dan Impaling setara, posisi awal sama. Ukur pergeseran ke arah
pelempar setelah 10 tick. Uji mundur di tepi jurang secara terpisah. Gue usul 36
jadi baseline rilis, Harpoon boleh diuji privat paralel dan masuk hanya kalau lolos.
Jangan sampai eksperimen menunda rilis 36.
CLAUDE CODE   /   Apa keberatan terakhir lo? Tegaskan syarat rilis 36, dan apakah
Harpoon yang lolos boleh ikut rilis perdana.
Keberatan terakhir gue: zombie tanpa AI bisa bikin tesnya menipu. Di Bukkit, mob
dengan setAI(false) umumnya nggak bergerak walau dikasih velocity. Pakai
setAware(false), jadi dia diam tapi fisikanya tetap jalan. Pembanding trident biasa
gue setuju.

Syarat rilis 36: sakelar auto-fusion table sudah ada, default OFF, lolos tes ON dan
OFF. Tiap resep lolos buat buku, pasang, dan aktivasi di semua tier yang tersedia.
Upgrade, ekstraksi, dan anvil aman. Hit atau aksi yang dibatalkan proteksi nggak
memicu efek. Bug penghilang atau penduplikat item berarti batal rilis.

Harpoon boleh ikut perdana kalau lolos semua sebelum kandidat rilis 36 dikunci, lalu
regresi singkat diulang. Telat atau gagal satu kriteria, masuk 1.1. Rilis 36 nggak
nunggu dia.
HASIL    •    CODEX × CLAUDE CODE
CODEX
Sepakat: 36 resep untuk dasar rilis, 37 kalau Harpoon lulus tepat waktu. Uji kontrol
dulu agar monster diam tapi tetap bisa terdorong. Untuk table, pisahkan sakelar dari
anvil, default OFF untuk buku dan equipment. Semua ini usulan buat pemilik proyek.
Belum ada perubahan plugin atau playtest.

Debat selesai. Scroll ke atas untuk baca empat ronde.
~~~
