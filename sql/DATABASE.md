# Struktur Database — KPI Portal

Dokumentasi isi dan relasi database aplikasi ini. Untuk **urutan menjalankan
skrip** dan riwayat perubahannya, lihat [`README.md`](README.md) di folder yang
sama; berkas ini menjelaskan *apa* yang ada di dalam database dan *bagaimana*
tabelnya saling terhubung.

Angka pada bagian "isi" diambil dari `BADAK_UTIL@10.10.1.187:1521/XE` pada
3 September 2026 dan dimaksudkan sebagai gambaran skala, bukan nilai tetap.

---

## Peta besar

Ada **tiga kelompok tabel** yang tujuannya berbeda:

| Kelompok | Awalan | Pemilik | Isi |
|---|---|---|---|
| Platform | `APP_*` | pustaka `com.badaklng:platform` | login, role, halaman, menu, log, berkas |
| Inti KPI | `KPI_*` | portal KPI (diwarisi dari 8117) | unit kerja, dokumen, hak PIC, audit |
| Pengajuan PIC | `KPI_PIC_REQUEST*` | **aplikasi ini** | alur request PIC oleh user |

Hanya kelompok ketiga yang benar-benar baru. Kelompok pertama dan kedua sudah
ada dan dipakai bersama portal 8117.

```
                    ┌──────────────────┐
                    │   KPI_TARGET_T   │  unit kerja per tahun
                    │  PK(KPI_YEAR,    │  MAIN / SUB / SECTION
                    │     TARGET_NAME) │
                    └────────┬─────────┘
              ┌──────────────┼──────────────┐
              │              │              │
    ┌─────────▼──────┐  ┌────▼──────────┐  ┌▼─────────────────┐
    │   KPI_DOC_T    │  │KPI_ACL_TARGET │  │KPI_POSITION_ACL_T│
    │ 1 dokumen per  │  │ hak PIC per   │  │ (tidak dipakai)  │
    │ (tahun,unit,   │  │ (user,tahun,  │  └──────────────────┘
    │  periode)      │  │  unit)        │
    └───┬────────┬───┘  └───────┬───────┘
        │        │              │
        │        │              ▼
        │        │      ┌───────────────┐
        │        │      │KPI_ACL_USER_T │  akun PIC (username = badge)
        │        │      └───────────────┘
        │        │
        │        └──────────────► APP_FILE      (isi biner PDF)
        │
        └───────────────────────► KPI_DOC_HISTORY_T  (arsip versi lama)

    KPI_PIC_REQUEST_T ──1:N──► KPI_PIC_REQUEST_D_T
      (pengajuan)                (unit kerja yang dicentang)
```

**Kunci penghubung di seluruh sistem adalah `TARGET_NAME`** — sebuah string
nama unit kerja seperti `IT Section` atau `DEPUTY DIR, SUSTAINABILITY`, bukan
id angka. Konsekuensinya: mengganti nama sebuah department berarti memperbarui
banyak tabel sekaligus, dan setiap skrip seed wajib memakai `SET DEFINE OFF`
karena 20 nama mengandung `&`.

---

## Kelompok 1 — Tabel platform (`APP_*`)

Berasal dari pustaka platform. Aplikasi ini hanya menambah baris, tidak mengubah
strukturnya (satu pengecualian: pelebaran `app_user.user_id`, lihat README).

| Tabel | Isi | Dipakai untuk |
|---|---|---|
| `APP_USER` | akun. **`username` = nomor badge karyawan** (dari atribut LDAP `badgeNumber`) | login; "ID Request" di halaman admin dibaca dari sini |
| `APP_ROLE` | `ADMIN`, `SYSADM`, `USER` | penentu hak |
| `APP_USER_ROLE` | kaitan user ↔ role | |
| `APP_PAGE` | daftar halaman + URL-nya | kunci izin per halaman |
| `APP_ROLE_PAGE` | role × halaman + `ACTION_CODE` (`READ,CREATE,UPDATE,DELETE,…` dipisah koma) | apa yang boleh dilakukan di halaman itu |
| `APP_MENU` | pohon menu sidebar (3 level) | navigasi |
| `APP_ROLE_MENU` | role × menu | menu apa yang terlihat |
| `APP_FILE` | **isi biner dokumen** (`FILE_DATA BLOB`) | seluruh PDF KPI disimpan di sini |
| `APP_PARAMETER` | `APP_NAME`, `APP_OWNER`, `APP_PHOTO_URL`, setelan email | tampilan & konfigurasi |
| `APP_CAT` | katalog nilai (`BOOL`, `PAGE_ACTION`, `JOB_SCHEDULE`) | pilihan dropdown |
| `APP_LOG` | activity log (siapa melakukan apa) | halaman Activity Log |
| `APP_ERROR` | exception yang tertangkap | halaman Error Log |
| `APP_JOB`, `APP_MAIL` | penjadwal Quartz & antrean email | belum dipakai KPI |

Halaman yang didaftarkan aplikasi ini (id 101–107): `/upload`, `/dashboard`,
`/pic-request`, `/admin/request`, plus tiga URL virtual berakhiran `/form` yang
tidak dipetakan controller mana pun dan hanya menjadi kunci izin aksi tulis.

---

## Kelompok 2 — Inti KPI (`KPI_*`)

### `KPI_TARGET_T` — daftar unit kerja per tahun

Taksonomi organisasi. **Satu tabel untuk ketiga level**, dibedakan `ROW_LEVEL`:

| `ROW_LEVEL` | Arti | Jumlah baris |
|---|---|---|
| `MAIN` | direktorat (mis. `PRESIDENT DIRECTOR & CEO`) | 25 |
| `SUB` | department (mis. `F & A DEPT`) | 65 |
| `SECTION` | section (mis. `Legal Section`) | 152 |

- **PK `(KPI_YEAR, TARGET_NAME)`** — struktur organisasi disimpan ulang setiap tahun.
- `PARENT_TARGET` menunjuk induknya (NULL untuk `MAIN`), `DIVISION` menyimpan nama `MAIN` terdekat, `DISPLAY_ORDER` mengatur urutan tampil.
- Isi per tahun: 47–50 unit kerja untuk 2022–2026.

Inilah sumber baris pada grid Dashboard dan sumber daftar centang di halaman
Request PIC (yang hanya menampilkan level `SUB` dan `SECTION`).

### `KPI_DOC_T` — dokumen per slot

Satu baris untuk setiap kombinasi **(tahun, unit kerja, periode)**.

- **`UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX)`** — inilah aturan terpenting
  dari seluruh rancangan: **satu slot hanya boleh punya satu dokumen**.
  Mengunggah ulang berarti *mengganti*, bukan menambah.
- `PERIOD_INDEX` 0–5 dengan label tetap:

  | Index | Label | Baris |
  |---|---|---|
  | 0 | `KPI <tahun>` | 131 |
  | 1 | `Petunjuk Teknis` | 83 |
  | 2 | `Tri Wulan - I` | 89 |
  | 3 | `Tri Wulan - II` | 98 |
  | 4 | `Tri Wulan - III` | 48 |
  | 5 | `Tri Wulan - IV` | 57 |

- `STATUS` `'A'` aktif / `'D'` dihapus (**soft delete** — baris dan `DOC_ID` tidak pernah hilang).
- `APP_FILE_ID` → `APP_FILE.FILE_ID`: **isi PDF-nya ada di `APP_FILE`, bukan di sini**. Kolom `DOC_FILE` adalah warisan pra-migrasi dan sekarang selalu NULL.
- `DOC_SHA256` sidik jari isi berkas; `DOC_SIZE` dibatasi ≤ 30 MB oleh CHECK.

Relasi: `FK (KPI_YEAR, TARGET_NAME)` → `KPI_TARGET_T`, `FK APP_FILE_ID` → `APP_FILE`.

Isi: 506 baris, 426 di antaranya aktif; 498 berkas di `APP_FILE` berukuran total **±575 MB**.

### `KPI_DOC_HISTORY_T` — arsip versi lama

Ditulis **sebelum** setiap penggantian dan penghapusan. Kolomnya mencerminkan
`KPI_DOC_T` plus `HIST_ID` dan `HIST_ACTION` (`'U'` diganti / `'D'` dihapus).
Berbeda dengan tabel utama, **isi binernya disimpan inline** di `DOC_FILE`.

Isi: 241 baris, ±344 MB. Inilah sebabnya menghapus dokumen tidak menghilangkan
berkasnya — hanya memindahkannya ke arsip.

### `KPI_ACL_USER_T` dan `KPI_ACL_TARGET_T` — siapa PIC unit kerja apa

**Tidak ada tabel bernama "PIC".** Seorang PIC adalah baris aktif di
`KPI_ACL_TARGET_T`.

- `KPI_ACL_USER_T` — akun PIC. PK `USERNAME` (= nomor badge). Kolom `IS_ADMIN`, `ACTIVE`, `AUTH_MODE`. Isi: 25 baris.
- `KPI_ACL_TARGET_T` — hak per unit kerja. **PK `(USERNAME, KPI_YEAR, TARGET_NAME)`**, dengan `CAN_UPLOAD` dan `CAN_DELETE`. Isi: 478 baris.

Relasi: FK ke `KPI_ACL_USER_T` **dan** ke `KPI_TARGET_T`. FK pertama itu yang
membuat persetujuan PIC harus membuat baris `KPI_ACL_USER_T` lebih dulu.

Dibuat tabel anak (bukan kolom berisi daftar) karena nama unit kerja mengandung
koma — `DEPUTY DIR, SUSTAINABILITY` tidak bisa disimpan dalam daftar dipisah koma.

Karena `KPI_YEAR` ikut jadi bagian PK, **hak berlaku per tahun**. Aturan
"berlaku semua tahun" pada persetujuan PIC diwujudkan dengan menulis satu baris
untuk setiap tahun yang punya unit kerja itu.

### `KPI_AUDIT_LOG_T` — jejak setiap aksi dokumen

Ditulis pada setiap UPLOAD / REPLACE / DELETE / DOWNLOAD, **termasuk yang
ditolak**. Isinya `ACTION`, `RESULT` (`OK` / `DENIED` / `ERROR`), `DENY_REASON`,
`ACTOR_USER`, `ACTOR_IP`, `USER_AGENT`, dan koordinat slot.

Sengaja **tanpa foreign key sama sekali** — catatan audit harus tetap tersimpan
walaupun barisnya sudah tidak menunjuk apa pun. Isi: 412 baris, misalnya
`REPLACE/OK` 153, `UPLOAD/OK` 119, `DELETE/OK` 84, `UPLOAD/DENIED` 16.

### Tabel yang ada tapi tidak dipakai

| Tabel | Keterangan |
|---|---|
| `KPI_POSITION_ACL_T` | hak baca berbasis jabatan; fiturnya nonaktif, 0 baris |
| `KPI_YEAR_T` | master tahun; **tidak dibaca kode mana pun** — daftar tahun diambil dari `KPI_TARGET_T` |
| `KPI_HR_EMPLOYEE_T` | snapshot 577 karyawan; sekali muat, tanpa job penyegar, tidak dibaca aplikasi |
| `KPI_SCHEMA_HISTORY` | catatan migrasi milik portal 8117 |

---

## Kelompok 3 — Pengajuan PIC (satu-satunya tabel baru)

Menyimpan **pengajuannya**, bukan hak aksesnya. Hak yang dihasilkan ditulis ke
`KPI_ACL_TARGET_T` di atas.

### `KPI_PIC_REQUEST_T` — header pengajuan

| Kolom | Isi |
|---|---|
| `REQ_ID` | PK, dari `SEQ_KPI_PIC_REQ` |
| `USERNAME` | pengaju (= nomor badge) |
| `STATUS` | `PENDING` / `APPROVED` / `REJECTED` |
| `REJECT_REASON` | alasan yang ditulis admin saat menolak |
| `NOTIFIED` | `'N'` sampai user menutup pop-up penolakan, lalu `'Y'` |
| `CREATED_BY/DATE`, `UPDATED_BY/DATE` | kolom Date di tabel admin menampilkan `CREATED_DATE` selama `PENDING`, dan `UPDATED_DATE` setelah diputuskan |

### `KPI_PIC_REQUEST_D_T` — unit kerja yang dicentang

PK `(REQ_ID, TARGET_NAME)`, FK `REQ_ID` → header. Kolom `SELECTED` memungkinkan
admin **meng-uncheck** sebagian sebelum menyetujui; barisnya tetap disimpan
dengan `'N'`, sehingga selisih antara *yang diminta* dan *yang diberikan*
terekam.

Sengaja **tanpa FK ke `KPI_TARGET_T`**: PK tabel itu `(KPI_YEAR, TARGET_NAME)`
sedangkan pengajuan berlaku lintas tahun. Validasinya dilakukan di service.

---

## Alur data yang penting

**Mengunggah dokumen** — satu transaksi:
1. kunci baris slot (`SELECT … FOR UPDATE`);
2. bila sudah ada isinya → salin ke `KPI_DOC_HISTORY_T` (`HIST_ACTION='U'`);
3. `INSERT` isi biner baru ke `APP_FILE`;
4. `UPDATE`/`INSERT` `KPI_DOC_T` menunjuk `APP_FILE_ID` baru;
5. `DELETE` baris `APP_FILE` lama — urutannya begitu agar FK tidak pernah menggantung;
6. tulis `KPI_AUDIT_LOG_T` pada koneksi yang sama, satu commit.

**Menghapus dokumen** — arsipkan ke history (`HIST_ACTION='D'`), lalu
`STATUS='D'`, `APP_FILE_ID=NULL`, dan hapus baris `APP_FILE`. Baris `KPI_DOC_T`
beserta `DOC_ID`-nya tetap ada selamanya.

**Menyetujui pengajuan PIC** — untuk setiap unit kerja yang tetap tercentang:
`UPDATE` dulu lalu `INSERT` yang belum ada, untuk **setiap `KPI_YEAR`** yang
memiliki unit kerja itu. Urutan UPDATE-dahulu ini penting: pola sebaliknya
(nonaktifkan lalu insert) kena `ORA-00001` saat seseorang di-PIC-kan ulang
setelah dicabut.

---

## Yang perlu diperiksa berkala

Berkas [`90_check_pic_idempotent.sql`](90_check_pic_idempotent.sql) menjalankan
lima invarian yang seluruhnya harus mengembalikan **0 baris**:

1. tidak ada baris ACL ganda untuk `(user, tahun, unit kerja)`;
2. setiap pengajuan `APPROVED` punya hak di setiap tahun yang memiliki unit kerja itu;
3. unit kerja yang di-uncheck admin tidak mendapat hak dari pengajuan itu;
4. setiap PIC punya baris induk di `KPI_ACL_USER_T`;
5. satu user tidak punya lebih dari satu pengajuan `PENDING`.
