# XBx16 Stage 7.4 — Pre-build Hardening

## Update toolchain untuk repositori GitHub

Konfigurasi awal Stage 7.4 mengunci NDK r29. Untuk pipeline GitHub yang
dipublikasikan pada Desember 2026, pin tersebut diselaraskan ke NDK r30
`30.0.16248370`, yaitu LTS terbaru yang tercantum pada dokumentasi resmi
Android. Perubahan ini hanya menyentuh toolchain build; tidak mengubah source
CPU, renderer, timing Xbox, dashboard, atau runtime emulator. Build dengan NDK
r30 tetap harus dibuktikan oleh hasil GitHub Actions sebelum dinyatakan lulus.

## Tujuan

Menutup celah yang masih dapat membuat build gagal terlambat, mencampur hasil
Debug/Release, atau memasukkan native library yang salah ABI/page-layout ke APK.
Perubahan ini hanya menyentuh konfigurasi build, validasi file, dokumentasi,
dan pipeline packaging. Tidak ada perubahan pada CPU interpreter/JIT, timing
Xbox, renderer Vulkan, dashboard, audio, controller, save state, atau fitur
runtime Stage 6/7.

## Perubahan

### 0. Android build plugin matrix

Kombinasi build dikunci pada AGP `8.13.2`, Gradle `8.13`, dan Kotlin Android /
Compose plugin `2.3.10`. AGP `8.13.2` membawa R8 `8.13.19`; catatan Android
menyatakan versi tersebut mendukung Kotlin `2.3`. Kotlin `2.4` membutuhkan R8
`9.1.29`, sehingga KGP `2.4.21` yang sebelumnya dipakai tidak cocok dengan
R8 bawaan AGP ini. KGP `2.3.10` berada dalam rentang resmi Gradle `8.13` dan
AGP `8.13`. Script build memeriksa tuple ini sebelum menjalankan Wrapper.

### 1. Gradle Wrapper

`gradle-wrapper.properties` mengunci Gradle 8.13 `-bin` dan SHA-256 resmi
`20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`.

JAR yang sebelumnya berada di source memiliki SHA-256
`d3b261c2820e9e3d8d639ed084900f11f4a86050a8f83342ade7b6bc9b0d2bdd`, yang
cocok dengan Wrapper resmi Gradle 8.6. Itu tidak menunjukkan file acak atau
korup, tetapi versinya tidak selaras dengan distribusi Gradle 8.13 yang
proyek gunakan.

`tools/native/verify-gradle-wrapper.sh`:

- memeriksa URL dan checksum distribusi yang dipin;
- memeriksa SHA-256 JAR Wrapper;
- `--check` gagal dengan pesan yang menyebut versi Wrapper lama;
- `--repair` mengambil Wrapper JAR dari tag resmi source Gradle `v8.13.0` lewat
  HTTPS, memverifikasi SHA-256 terhadap checksum release resmi, kemudian
  mengganti file secara atomik hanya setelah checksum cocok. Gradle sendiri
  mendokumentasikan bahwa Wrapper JAR dibuat oleh task `wrapper`, bukan
  didistribusikan sebagai unduhan JAR mandiri.

Build script sekarang menjalankan pemeriksaan/repair serta `gradlew --version`
sebelum menyiapkan dependensi native atau kompilasi C/C++. Ini memindahkan
kesalahan unduhan Gradle ke awal proses.

Preflight yang disamakan langsung dengan CMake mencakup semua 31 file C
libslirp yang didaftarkan oleh `native/CMakeLists.txt` dan keenam nested-source
path yang diwajibkan oleh `native/cmake/fex.cmake`, ditambah tiga file FEX
`.cpp` yang dikompilasi oleh target `nc_fex`.

### 2. Isolasi build native

- Debug memakai direktori `build/native/core-debug`, CMake `RelWithDebInfo`,
  LTO OFF, dan simbol native dipertahankan untuk crash diagnosis.
- Release memakai `build/native/core-release`, CMake `Release`, LTO ON
  (diaktifkan bila CMake/toolchain menyatakan dukungan IPO).
- Kedua varian tidak berbagi CMake cache atau output native.

### 3. ELF dan JNI

Sebelum staging, `verify-android-elf.py` memeriksa:

- ELF64, shared object (`DYN`), dan machine `AArch64`;
- setiap `PT_LOAD` memiliki alignment minimal 16 KiB;
- offset file dan virtual address kongruen pada batas 16 KiB;
- tidak ada segmen writable-executable (W^X);
- `PT_GNU_RELRO` berada di writable `PT_LOAD` yang sesuai dan tidak membuat
  data writable berikutnya terkunci read-only.

Khronos validation layer yang dibundel pada debug source lolos pemeriksaan.

### 4. APK verifier

`verify-apk.py` memastikan APK memuat `AndroidManifest.xml`, `classes.dex`,
`lib/arm64-v8a/libhakuxcore.so` dan `lib/arm64-v8a/libSDL3.so`. Ia menolak entri
wajib yang hilang, kosong atau duplikat, kemudian menjalankan ZIP CRC check.

### 5. Toolchain path

Build script mengubah SDK/NDK ke absolute path sebelum menjalankan CMake dan
mengenali `aapt2` maupun `aapt2.exe`. Wrapper checksum juga mendukung
`sha256sum`, `shasum`, atau Python 3.

## Verifikasi dalam lingkungan ini

| Pemeriksaan | Hasil |
|---|---|
| `bash -n` untuk shell scripts | PASS |
| Python bytecode compilation | PASS |
| Savestate schema lock | PASS — 17 sections |
| Android XML parsing | PASS — 12 files |
| GitHub Actions YAML parse | PASS |
| Validation-layer ELF check | PASS — AArch64, 16 KiB, W^X, RELRO |
| CPU skinning sanitizer tests | PASS — 5/5 dengan ASan + UBSan |
| Gradle Wrapper policy | Expected fail — source JAR resmi 8.6, helper menjelaskan dan mengharuskan repair ke 8.13 |
| Full Android build | NOT RUN — Android SDK/NDK tidak dikonfigurasi; jaringan DNS untuk `services.gradle.org` / `raw.githubusercontent.com` tidak tersedia |
| Device validation | NOT RUN — belum ada APK baru yang dibangun |

## Batasan dan langkah build

Tidak ada klaim bahwa APK sudah berhasil dibuat. Jalur penuh masih memerlukan
JDK 21+, Android SDK Platform 36, Build Tools 36.1.0, NDK 30.0.16248370,
CMake, Ninja, dependensi native pinned, akses internet untuk Gradle/dependency
bootstrap, lalu build dan tes pada perangkat Android.

Untuk publikasi Stage 7.4 ke repositori XBx16-Stage5., direktori `external/fex`
dilacak sebagai source vendored biasa karena ZIP sumber tidak menyertakan
metadata Gitlink upstream. Commit repositori akan mengunci isi file FEX yang
dipakai build, tetapi tidak dapat membuktikan riwayat atau SHA commit upstream
FEX yang tidak ada di arsip. Preflight tetap memeriksa seluruh header dan source
path FEX yang digunakan target CMake. Jika pada masa depan FEX diubah menjadi
Git submodule sungguhan, helper akan mengenali mode Gitlink dan menginisialisasi
submodule seperti biasa.

Jalankan dari root proyek:

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export ANDROID_NDK="$ANDROID_SDK_ROOT/ndk/30.0.16248370"
export NC_DEPS="$PWD/native-deps"
export BUILD_JOBS=2
bash tools/native/prepare-deps.sh "$NC_DEPS"
bash tools/native/build-android.sh debug
```

Build berhenti sebelum kompilasi bila versi toolchain atau input wajib tidak
tersedia. Setelah APK dibuat, jalankan pengujian Vulkan, boot game, audio,
controller, save/load state, device reset/loss, serta sesi 30–60 menit pada
Helio G70. FPS, frame-time, RAM, suhu dan baterai hanya dapat dinilai dari
pengukuran pada perangkat fisik.
