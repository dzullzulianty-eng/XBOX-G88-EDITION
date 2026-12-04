# XBx16 — audit dan build Android ARM64

Dokumen ini menjelaskan jalur build yang tervalidasi secara sumber. APK final
hanya dapat disebut berhasil setelah perintah build selesai dan pengujian pada
perangkat fisik dilakukan.

## Toolchain yang dikunci proyek

Paket GitHub-ready ini memakai NDK r30 LTS `30.0.16248370`; versi tersebut
dipilih menggantikan pin r29 yang sudah masuk daftar versi lama/tidak
didukung. Perubahan hanya pada toolchain dan perlu divalidasi oleh CI.

- JDK 21+
- Android SDK Platform 36
- Android Build Tools 36.1.0
- Android NDK 30.0.16248370 (r30 LTS)
- CMake 3.20+
- Ninja
- Gradle Wrapper 8.13
- Android Gradle Plugin 8.13.2
- Kotlin Gradle Plugin dan Compose compiler plugin 2.3.10
- ABI: `arm64-v8a`

Kotlin Gradle Plugin 2.3.10 dipilih agar sesuai dengan AGP 8.13.2 / R8 8.13.19
dan tetap berada dalam rentang kompatibilitas Gradle 8.13. Jangan mengubah
versi Gradle, AGP, dan Kotlin secara terpisah.

## Source checkout

Clone repositori secara normal:

```bash
git clone https://github.com/dzullzulianty-eng/XBx16-Stage5. XBx16
cd XBx16
```

Pada paket Stage 7.4 yang dipublikasikan ke repositori ini, `external/fex`
dilacak sebagai source vendored biasa (bukan Git submodule). ZIP sumber yang
diterima tidak membawa metadata Gitlink FEX, tetapi memuat source dan nested
source path yang diperiksa oleh preflight. `prepare-deps.sh` akan mengenali
apakah `external/fex` merupakan Gitlink sungguhan; jika bukan, script memakai
source vendored dan memvalidasi file yang dibutuhkan. Commit repositori dengan
demikian mengunci isi file FEX yang dipakai build, meskipun riwayat/commit
upstream FEX yang semula tidak tersedia di ZIP tidak dapat dipulihkan.

## Persiapkan dependensi native

```bash
bash tools/native/prepare-deps.sh "$PWD/native-deps"
```

Script ini mengambil revisi yang sama dengan workflow CI:

- volk `1.4.304`
- glslang `16.1.0`
- SPIRV-Reflect `vulkan-sdk-1.4.328.0`
- Vulkan Memory Allocator `v3.3.0`
- SDL3 `release-3.4.18`
- adrenotools `8fae8ce254dfc1344527e05301e43f37dea2df80` + patch proyek
- nv2a_vsh_cpu `561fe80da57a881f89000256b459440c0178a7ce`
- libslirp `26be815b`

Jalankan di terminal yang memiliki Git dan koneksi internet. `adrenotools`
dipakai untuk dukungan custom driver; CMake tetap memberi peringatan bila
opsi tersebut tidak tersedia, tetapi SDL3 dan dependensi lainnya wajib ada.

## Build dan tes

Setel Android SDK/NDK bila lokasi tidak standar:

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export ANDROID_NDK="$ANDROID_SDK_ROOT/ndk/30.0.16248370"
export NC_DEPS="$PWD/native-deps"
export BUILD_JOBS=2
bash tools/native/build-android.sh debug
```

Script menjalankan urutan berikut:

1. Memvalidasi JDK, CMake, SDK Platform 36, Build Tools 36.1.0 dan NDK r30 yang dikunci, serta memastikan tuple AGP/Kotlin/Compose tidak bergeser.
2. Memastikan Gradle Wrapper JAR adalah Wrapper resmi Gradle 8.13; jika file yang ada masih Wrapper 8.6, script mengambil Wrapper 8.13 dari tag source resmi melalui HTTPS dan memverifikasi SHA-256 sebelum mengganti file.
3. Menjalankan `./gradlew --no-daemon --version` agar distribusi Gradle 8.13 diunduh dan checksum ZIP diverifikasi sebelum kompilasi native.
4. Memeriksa source FEX, dependensi native, dan lock/schema savestate.
5. Build dan menjalankan seluruh host HLE tests.
6. Configure dan build `hakuxcore` untuk ARM64. Mode `debug` menggunakan `RelWithDebInfo`, tanpa LTO, dan menjaga simbol native untuk diagnosis; mode `release` memakai optimasi Release dan LTO bila toolchain mendukung.
7. Memvalidasi setiap `.so` sebagai ELF64/AArch64 dan memeriksa alignment PT_LOAD 16 KiB serta layout GNU_RELRO sebelum staging.
8. Menyalin ulang `libhakuxcore.so`, `libSDL3.so`, dan hook yang tersedia ke `android/app/src/main/jniLibs/arm64-v8a`.
9. Menjalankan tes unit Gradle, merakit APK, lalu memeriksa manifest, DEX, library wajib, ukuran entri dan CRC ZIP.

Untuk build release, jalankan `bash tools/native/build-android.sh release`.
APK release perlu konfigurasi signing sendiri untuk dapat dipasang secara
normal; debug APK digunakan untuk pengujian. Output build debug terpisah dari
release (`build/native/core-debug` dan `build/native/core-release`) agar cache
CMake, flag LTO, dan simbol debug tidak tercampur.

## Wrapper dan checksum

`gradle-wrapper.properties` mengunci Gradle 8.13 `-bin` dengan SHA-256
resminya. `tools/native/verify-gradle-wrapper.sh --check` memeriksa JAR dan
properti secara lokal. JAR Wrapper yang saat ini ada di arsip memiliki SHA-256
resmi Gradle 8.6; build script akan menggantinya dengan JAR Gradle 8.13 dari
tag source resmi Gradle `v8.13.0` setelah SHA-256 cocok dengan katalog checksum
rilis Gradle. Gradle mendokumentasikan bahwa Wrapper JAR dihasilkan oleh task
`wrapper`, bukan dipublikasikan sebagai unduhan JAR mandiri pada folder
`distributions`. Jangan menjalankan `./gradlew` langsung sebelum memakai jalur
build resmi jika JAR belum diperbarui.

## Build CI

`.github/workflows/android-build.yml` menggunakan script persiapan dan build
yang sama sehingga langkah lokal dan CI tidak berkembang menjadi dua jalur
berbeda. Artefak CI adalah APK debug ARM64.

## Batas verifikasi

Arsip source saat ini menyertakan header dan direktori FEX nested-submodule
required yang diperlukan oleh CMake, tetapi tidak menyertakan metadata Git
gitlink untuk membuktikan SHA submodule bersarang yang sama dengan checkout
penuh. Gunakan full recursive Git clone untuk build yang sepenuhnya dapat
direproduksi.

Build source tidak membuktikan kompatibilitas semua game atau kestabilan termal.
Setelah APK berhasil dibuat, lakukan pengujian pada beberapa game dan sesi
panjang: cold boot, game load, save/load state, audio, controller, device loss,
perubahan orientasi/foreground, FPS/frame-time, suhu, dan baterai. Pada Helio
G70, CPU software skinning sebaiknya tetap OFF sampai hasil A/B menunjukkan
keuntungan pada game yang diuji.
