# Rilis otomatis ke Play Store

Dokumen ini menjelaskan alur rilis WahdahApp: dari `git push` sampai AAB masuk ke
**internal testing track** Google Play, tanpa upload manual.

Semua yang butuh akun (Play Console, Google Cloud, GitHub) hanya disiapkan **sekali**.
Setelah itu setiap rilis cuma: ubah versi → commit → tag → push.

---

## 1. Apa yang sudah otomatis

| Workflow | Kapan | Yang dikerjakan |
|---|---|---|
| `.github/workflows/tests.yml` | setiap push & pull request | unit test `shared`/`widgetcore`, build APK debug, cek isi APK, cek string 7 bahasa |
| `.github/workflows/release.yml` | tag `v*` atau manual | cek stamp jadwal salat, test, build AAB + APK ter-sign, verifikasi tanda tangan & versi, **upload ke Play internal track**, simpan artefak 14 hari |
| `.github/workflows/promote.yml` | manual | promosikan rilis yang sudah ada dari internal ke production/closed (opsional staged rollout), tanpa build ulang |
| `.github/workflows/play-check.yml` | manual | baca daftar track & release dari Play — memastikan kredensial/izin benar tanpa membangun apa pun |

`release.yml` sengaja berhenti di **internal track**. Promosi ke production lewat
`promote.yml` atau satu klik di Play Console (lihat §4).

---

## 2. Persiapan sekali saja

### 2.1 Repo GitHub

Sudah selesai: repo publik <https://github.com/pimpithecat/wahdahapp>, dengan

- `origin` = `git@github.com:pimpithecat/wahdahapp.git` (tempat CI berjalan),
- `upstream` = `https://github.com/MohamedAbulgasem/Taqwa.git` (sumber pembaruan),
- branch `main` dilindungi dari force-push dan penghapusan.

Mengambil pembaruan Taqwa:

```bash
git fetch upstream
git rebase upstream/main     # selesaikan konflik, lihat docs/FORK.md
git push origin main
```

Workflow **iOS** dan **Website** dimatikan karena fork ini Android saja. Nyalakan lagi
lewat Actions › pilih workflow › **Enable workflow** kalau suatu saat dibutuhkan.

### 2.2 Secrets

Settings › Secrets and variables › Actions › **New repository secret**:

| Nama | Isi | Cara membuat |
|---|---|---|
| `UPLOAD_KEYSTORE_BASE64` | isi file `.jks` dalam base64 | `base64 -w0 ~/keys/taqwa-upload.jks` |
| `UPLOAD_STORE_PASSWORD` | password keystore | dari `keystore.properties` |
| `UPLOAD_KEY_ALIAS` | alias kunci | `taqwa-upload` |
| `UPLOAD_KEY_PASSWORD` | password kunci | dari `keystore.properties` |
| `PLAY_SERVICE_ACCOUNT_JSON` | isi file JSON service account | lihat §2.3 |

Empat secret upload key **sudah dipasang** di repo ini. Yang masih kurang hanya
`PLAY_SERVICE_ACCOUNT_JSON`.

`keystore.properties` dan file `.jks` **tidak boleh** masuk repo — keduanya sudah
di-`.gitignore`. Simpan juga backup `.jks` + password di password manager: kalau hilang,
upload key harus di-reset lewat support Play.

### 2.3 Akses API Play Console

1. Buka <https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com>
   → **Enable** (Google Play Android Developer API).
2. Google Cloud → **IAM & Admin › Service accounts › Create service account**.
   Beri nama, tanpa role tambahan (izinnya nanti dari Play Console).
3. Buka service account itu → tab **Keys** → **Add key › Create new key › JSON**.
   File JSON terunduh — isinya dipakai sebagai `PLAY_SERVICE_ACCOUNT_JSON`.
4. Play Console → **Setup › API access**: hubungkan project Google Cloud yang sama.
5. Play Console → **Users and permissions › Invite new users**:
   - email = alamat service account (`...@....iam.gserviceaccount.com`)
   - **App permissions**: pilih WahdahApp (`com.wahdahapp.id`)
   - izin yang dicentang: **Release to testing tracks**
     (tambahkan **Release to production** kalau nanti promosi juga mau diotomatiskan)
   - simpan undangan; service account tidak perlu menerima email.

### 2.4 Play Console

- **Managed publishing: matikan.** Kalau menyala, rilis tetap menunggu tombol
  "Publish" manual walaupun sudah lolos review.
- Pastikan **Play App Signing** aktif (otomatis untuk aplikasi baru) dan aplikasi
  sudah punya minimal satu release — API tidak bisa membuat aplikasi baru dari nol,
  tapi aplikasi Anda sudah terbit, jadi aman.
- Track **Internal testing** harus sudah ada dan punya daftar tester.

---

## 3. Alur rilis sehari-hari

```bash
# 1. naikkan versi (versionName + versionCode di semua tempat)
./scripts/bump-version.sh 1.3.3 42

# 2. tulis catatan rilis di docs/store/release-notes/1.3.3-42.txt
#    (format <locale> dipakai untuk Play Console maupun untuk upload otomatis)

# 3. commit & tag
git add -A
git commit -m "WahdahApp 1.3.3 (42)"
git tag v1.3.3
git push origin main --tags
```

Workflow `Release artefacts` lalu:

1. menolak jalan kalau tag `v1.3.3` ≠ `versionName` di `androidApp/build.gradle.kts`;
2. memecah catatan rilis menjadi `distribution/whatsnew/whatsnew-<locale>`
   (`scripts/play-whatsnew.sh`, menolak catatan > 500 karakter per bahasa);
3. build AAB + APK dengan upload key;
4. upload AAB ke track **internal** dan langsung `completed`;
5. menyimpan AAB/APK sebagai artefak GitHub selama 14 hari.

Untuk build uji **tanpa** upload: Actions › Release artefacts › **Run workflow**,
matikan centang `upload`.

### versionCode harus naik

Play menolak AAB dengan `versionCode` yang sudah dipakai. `scripts/bump-version.sh`
selalu menaikkannya; jangan mengulang nomor yang sudah pernah terkirim, termasuk
build yang gagal setelah upload.

Jangan memakai `github.run_number` sebagai versionCode: re-run workflow memakai nomor
yang sama dan Play akan menolaknya.

---

## 4. Setelah build internal

1. Play Console › **Testing › Internal testing** → tunggu rilis diproses
   (biasanya beberapa menit, tanpa review penuh).
2. Bagikan link opt-in ke tester, pasang dari Play Store, jalankan
   `docs/store/smoke-tests/` untuk versi itu.
3. Kalau lolos: **Promote release** ke Closed/Production.
   Untuk production pilih **staged rollout** 10% → 50% → 100%.

   Tanpa membuka Console: Actions › **Promote a Play release** › Run workflow.
   Isi `from_track` (default `internal`), `to_track` (default `production`), dan
   `user_fraction` (`0.1` = 10%, kosongkan atau `1` = 100%). Workflow ini **tidak**
   membangun ulang dan **tidak** mengunggah AAB — ia memakai rilis yang sudah diuji
   di internal, jadi versionCode-nya tidak mungkin bentrok.

---

## 5. Troubleshooting

| Gejala | Sebab & solusi |
|---|---|
| `Package not found` | `packageName` salah, atau aplikasi belum ada di akun Play yang dipakai service account. |
| `The caller does not have permission` | Service account belum di-invite di Play Console, atau izin track-nya kurang. |
| `Precondition check failed` | Ada edit/draft lain yang belum selesai di Play Console, atau track production belum pernah dilewati. Tutup draft di Console lalu jalankan ulang. |
| `Version code ... has already been used` | Naikkan `versionCode` lewat `scripts/bump-version.sh`. |
| Catatan rilis ditolak | Batas Play 500 karakter per bahasa; `scripts/play-whatsnew.sh` gagal lebih awal dengan nama file yang salah. |
| `Request had insufficient authentication scopes` | Token Play butuh scope `https://www.googleapis.com/auth/androidpublisher`; token `gcloud` bawaan hanya `cloud-platform`. Workflow sudah memintanya lewat `--scopes=`. |
| `The caller does not have permission` | Service account belum diundang di Play Console, atau izin app-nya belum tersimpan. Cek lewat workflow **Check Play access**. |
| Build gagal di "Prayer-time proof stamps are fresh" | Jalankan `./gradlew -p tools/timetables gate` lalu `generateProofStamps` seperti pesan errornya. |

---

## 6. Catatan lisensi (GPLv3)

Taqwa berlisensi **GPLv3**. Selama WahdahApp didistribusikan di Play Store, source code
versi yang dipasang wajib tersedia bagi penerimanya. Play Store tidak menyediakan
mekanisme itu, jadi:

- paling sederhana: repo ini **publik**;
- alternatif: repo privat + mirror publik yang di-push setiap rilis;
- jangan hapus `LICENSE` dan `NOTICE`, dan cantumkan bahwa ini versi modifikasi
  (mis. di `README` dan layar About aplikasi).

---

## 7. Langkah lanjutan (opsional)

- **Promosi otomatis** sudah tersedia lewat `.github/workflows/promote.yml`
  (`scripts/play-promote.sh`), memakai secret service account yang sama.
- **Fastlane `supply`** untuk memperbarui listing, screenshot, dan catatan rilis
  di 7 bahasa tanpa membuka Play Console.
- **Firebase App Distribution** untuk tester internal sebelum menyentuh Play.
- **Workload Identity Federation** menggantikan JSON key service account yang
  berumur panjang (lebih aman, sedikit lebih rumit).
