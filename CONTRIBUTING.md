# Panduan kontribusi

## Format commit — Conventional Commits

```
<type>(<scope>): <ringkasan imperatif, huruf kecil, tanpa titik>

<badan: alasan perubahan, bukan pengulangan diff>

- berkas/area: apa yang berubah dan kenapa
- ...

<catatan verifikasi: apa yang dijalankan dan hasilnya>
```

Baris subject maksimal ~72 karakter. Badan dan bullet berbahasa Indonesia,
mengikuti gaya commit yang sudah ada di repo ini: jelaskan **alasan** dan
**konsekuensinya**, bukan sekadar daftar berkas.

### Type

| Type | Untuk |
|---|---|
| `feat` | fitur atau perilaku baru |
| `fix` | perbaikan bug |
| `docs` | dokumentasi saja |
| `refactor` | perubahan struktur tanpa mengubah perilaku |
| `perf` | perbaikan performa |
| `sql` | skrip di `sql/` — DDL, seed, migrasi |
| `build` | `pom.xml`, dependency, versi `platform` |
| `chore` | housekeeping: `.gitignore`, konfigurasi perkakas |

### Scope

Yang dipakai repo ini: `kpi`, `viewer`, `dashboard`, `upload`, `pic-request`,
`auth`, `config`, `sql`, `git`, `repo`. Scope boleh dikosongkan kalau
perubahannya lintas area.

### Breaking change

Tambahkan `!` sesudah scope **dan** footer `BREAKING CHANGE:` yang menjelaskan
apa yang rusak serta cara migrasinya.

```
feat(auth)!: ganti sumber identitas dari username ke nomor badge

BREAKING CHANGE: baris app_user lama dengan username non-badge tidak lagi
bisa login. Jalankan sql/02_platform_fixups.sql sebelum deploy.
```

### Contoh

```
fix(viewer): render overlay di level body supaya tidak terpotong sidebar

#page-content-wrapper ber-overflow:auto, sehingga memotong turunannya —
overlay yang bersarang di dalamnya tampak terpotong walau z-index-nya 1055.

- kpi/fragments/viewer.html: pindah ke layout:fragment="overlay"

Diverifikasi manual di profil elldev: viewer menutupi navbar dan sidebar
pada ketiga wadah (jendela tengah, panel samping, halaman tersendiri).
```

---

## Branch

```
<type>/<ringkasan-kebab-case>
```

Contoh: `feat/platform-baru`, `fix/viewer-terpotong`, `sql/tabel-pic-request`.

Jangan commit langsung ke `master`.

---

## Alur pull request di Gitea

1. `git switch -c feat/nama-branch`
2. Commit sesuai format di atas — pecah jadi beberapa commit logis, bukan satu
   commit raksasa.
3. Sebelum push, pastikan tidak ada rahasia dan sampah build yang ikut:
   ```bash
   git diff master... | grep -inE "password[[:space:]]*=[[:space:]]*[^$[:space:]]"
   git diff --stat master...
   ```
   Perintah pertama harus kosong. Password database **tidak boleh** ada di repo —
   lihat README bagian "Konfigurasi & kredensial".
4. `git push -u origin feat/nama-branch`
5. Buka PR ke `master` di `https://gitea.badaklng.com/PTB_IT/kpi/pulls`.
   Judul PR memakai format yang sama dengan subject commit.
6. Deskripsi PR memuat: apa yang berubah, kenapa, dan cara mengujinya.

---

## Sebelum commit

- Build bersih: `mvn -q clean package -DskipTests`. Untuk artefak yang mau
  di-deploy ke WebLogic pakai `-Pprod` — tanpa itu profil `dev` yang
  `activeByDefault` ikut mengemas DevTools ke dalam `kpi.war`.
- Cek logika PIC request:
  `java -ea -cp boot/target/classes com.badaklng.kpi.service.KpiPicRequestSelfCheck`
- Perubahan skema: jalankan `sql/00_precheck.sql` lebih dulu, lalu
  `sql/90_check_pic_idempotent.sql` sesudahnya (kelima query harus 0 baris).
- Artefak build (`*.jar`, `*.war`), log, dan `config/` sudah di-`.gitignore` —
  jangan `git add -f` untuk menerobosnya. Berlaku juga untuk
  `boot/src/main/resources/application-local.properties`, yang memuat password
  DB sebenarnya; yang ter-track hanya berkas `.example`-nya.
