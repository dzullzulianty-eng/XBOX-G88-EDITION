# Publikasikan XBx16 Stage 7.4 dari Termux

Repositori tujuan: https://github.com/dzullzulianty-eng/XBx16-Stage5.

1. Unduh `XBx16-Stage7-4-GitHub-Ready.zip` ke folder Download Android.
2. Jalankan Termux dan salin perintah berikut. Perintah ini membuat initial commit ke branch `main` pada repositori yang masih kosong.

```bash
pkg update -y
pkg install -y git unzip
termux-setup-storage

cd "$HOME"
git clone https://github.com/dzullzulianty-eng/XBx16-Stage5. XBx16
cd "$HOME/XBx16"
git switch main 2>/dev/null || git switch -c main

unzip -q /sdcard/Download/XBx16-Stage7-4-GitHub-Ready.zip -d "$HOME/xbx16-stage74-import"
cp -a "$HOME/xbx16-stage74-import/." "$HOME/XBx16/"
rm -rf "$HOME/xbx16-stage74-import"

# Isi identitas commit lokal memakai nama dan email yang terdaftar di GitHub.
git config user.name "dzullzulianty-eng"
read -r -p "Email GitHub Anda: " GH_EMAIL
git config user.email "$GH_EMAIL"

git add -A
git status --short
git commit -m "Import XBx16 Stage 7.4 ARM64 build hardening"
git push -u origin main
```

Saat `git push` meminta kredensial HTTPS, gunakan Personal Access Token GitHub
sebagai password (bukan password akun). Jangan kirim token ke chat. Untuk token
fine-grained, beri akses repositori ini dengan `Contents: Read and write` dan
`Workflows: Read and write`, karena commit mencakup workflow di `.github`.

Setelah push berhasil, buka tab **Actions** repositori. Workflow
`Xbx16 Android ARM64 Build` akan berjalan otomatis pada push ke `main`; artefak
APK debug ARM64 diunggah dengan nama `Xbx16-Android-ARM64-Debug`. Build baru
berhasil hanya bila job berstatus sukses dan artifact APK benar-benar tersedia.

Catatan: workflow membangun native core di runner GitHub, bukan di HP. Termux
hanya dipakai untuk mengirim source ke GitHub dan mengambil APK hasil build.
