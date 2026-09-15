# Perubahan Database — KPI New Platform

Dokumentasi lengkap setiap perubahan yang dilakukan aplikasi ini terhadap Oracle
`BADAK_UTIL@10.10.1.187:1521/XE` — schema yang **sama persis** dengan portal KPI
lama di `http://10.10.1.187:8117/kpi`.

> **`BADAK_UTIL` adalah schema BERSAMA.** Selain tabel `APP_*` dan `KPI_*`, di
> dalamnya juga ada objek milik aplikasi lain (`MG_*`, `SPARK_*`, `SEQ_SHEQ_*`,
> `SEQ_PSV`, `SEQ_TKI`, …). Setiap skrip di sini dibuat aditif dan idempoten.
>
> **JANGAN PERNAH menjalankan `platform/sql/01_ddl.sql` di schema ini.** Skrip
> platform itu diawali blok PL/SQL yang `DROP` `app_page`, `app_menu`, `app_user`
> dan seluruh tabel `app_*` lainnya — menjalankannya akan menghancurkan data
> portal 8117 yang sedang berjalan.

> **Struktur dan relasi antar tabel** dijelaskan terpisah di
> [`DATABASE.md`](DATABASE.md) — berkas ini fokus pada *perubahan* yang
> dilakukan dan urutan menjalankan skripnya.

---

## Urutan menjalankan

| # | Berkas | Sifat | Wajib |
|---|---|---|---|
| 0 | `00_precheck.sql` | read-only | ya, sebelum apa pun |
| 1 | `01_platform_missing.sql` | DDL, idempoten | ya |
| 2 | `02_platform_fixups.sql` | DDL, idempoten | ya |
| 3 | `03_kpi_pic_request.sql` | DDL, idempoten | ya |
| 4 | `04_kpi_pages_menu.sql` | DML, idempoten | ya |
| 5 | `05_demo_user.sql` | DML, idempoten | opsional, akun demo |
| 5 | `05_kpi_admin_pic.sql` | DML, idempoten | ya, modul PIC Management |
| 6 | `06_kpi_year_rollover_schedule.sql` | DML, idempoten | ya, jadwal rollover tahun |
| 14 | `14_kpi_capaian.sql` | DDL+DML, idempoten | ya, modul Capaian KPI |
| 9 | `90_check_pic_idempotent.sql` | read-only | opsional, verifikasi |
| 91 | `91_drop_demo_user.sql` | DML | cabut akun demo sebelum produksi |

Ke `kpi@ELLDEV` (production), `05_kpi_admin_pic.sql`, `06_kpi_year_rollover_schedule.sql`,
dan `14_kpi_capaian.sql` belum ikut tersalin lewat `SyncElldev.java` (dibuat setelah sync
terakhir) — lihat `15_deploy_elldev_gap.sql` di bagian berikutnya untuk menjalankan
ketiganya sekali jalan.

Semua sudah dijalankan pada **3 September 2026** terhadap `BADAK_UTIL@XE`.

Skrip `01`–`05` **hanya untuk `BADAK_UTIL@XE`**. Untuk `kpi@ELLDEV` yang dipakai
satu berkas lain, [`SyncElldev.java`](SyncElldev.java) — lihat bagian berikutnya.
`14_kpi_capaian.sql` dibuat **setelah** sinkronisasi terakhir ke ELLDEV
(3 September 2026), jadi **belum ikut tersalin** dan harus dijalankan manual
di kedua sisi (`BADAK_UTIL@XE` dan `kpi@ELLDEV`) sebelum modul Capaian tampil.

### Menyalin schema + data ke `kpi@ELLDEV`

Skrip `01`–`05` di atas hanya menutup **selisih** terhadap `BADAK_UTIL`, yang
sudah berisi tabel `KPI_*` sejak portal 8117. Untuk `kpi@10.10.214.48:1521/ELLDEV`
skrip itu tidak cukup — DDL tabel KPI inti tidak pernah ada di repo mana pun, dan
datanya juga harus ikut. Yang dipakai satu berkas:

| Berkas | Dijalankan di | Sifat |
|---|---|---|
| `SyncElldev.java` | workstation, lewat JDBC ke **kedua** database | DROP + CREATE + salin data + verifikasi |
| `11_elldev_schema.sql` | — | **generated** oleh tool di atas; arsip DDL yang dijalankan |
| `13_elldev_fk.sql` | — | **generated**; FK yang dipasang sesudah data masuk |
| `elldev_views_backup.sql` | — | **generated**; cadangan DDL ke-14 view ELLDEV |

```powershell
$env:SRC_URL="jdbc:oracle:thin:@//10.10.1.187:1521/XE"
$env:SRC_USER="BADAK_UTIL"; $env:SRC_PW="<password>"
$env:DST_URL="jdbc:oracle:thin:@//10.10.214.48:1521/ELLDEV"
$env:DST_USER="kpi";        $env:DST_PW="<password>"

$OJ="$env:USERPROFILE\.m2epository\com\oracle\database\jdbc\ojdbc11.5.0.24.07\ojdbc11-23.5.0.24.07.jar"
$JAVA="C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspotin\java.exe"

& $JAVA -cp $OJ "-Duser.timezone=UTC" "-Doracle.jdbc.timezoneAsRegion=false" sql\SyncElldev.java          # dry-run
& $JAVA -cp $OJ "-Duser.timezone=UTC" "-Doracle.jdbc.timezoneAsRegion=false" sql\SyncElldev.java --yes    # sungguhan
```

Tanpa `--yes` tool hanya mencetak rencana dan menulis ketiga berkas `generated`
di atas — tidak ada satu pun perubahan di database.

#### Kenapa JDBC, bukan dblink atau Data Pump

Rencana awal repo ini (`10_extract_ddl.sql` + `12_elldev_copy_data.sql`, keduanya
sudah dihapus) menyalin lewat database link. **Tidak bisa:** user `kpi` di ELLDEV
tidak punya privilege `CREATE DATABASE LINK` — yang dimiliki hanya
`CREATE SESSION/TABLE/VIEW/SEQUENCE/PROCEDURE/TRIGGER/SYNONYM/TYPE/MATERIALIZED VIEW`.
Data Pump juga tertutup: tidak ada `sqlplus`/`sqlcl`/`expdp` di workstation dan
tidak ada akses DBA di kedua sisi. Yang tersisa: satu proses JDBC di workstation,
karena hanya workstation yang menjangkau kedua host.

#### Yang dilakukan tool, berurutan

1. **DROP** tabel `APP_*`/`KPI_*` dan sequence `SEQ_APP_*`/`SEQ_KPI_*` di tujuan.
2. **CREATE** dari `DBMS_METADATA.GET_DDL` sumber — sequence, tabel (PK/UK/CHECK
   inline), index non-constraint. Tablespace & storage dibuang; tujuan memakai
   `KPI_DATA`/`KPI_LOB` sendiri.
3. **Salin data** 24 tabel non-LOB secara batch.
4. **Salin BLOB** `APP_FILE` (~2,2 GB), `KPI_DOC_T`, `KPI_DOC_HISTORY_T` (~346 MB)
   baris-per-baris secara streaming. **Resumable**: baris yang PK-nya sudah ada di
   tujuan dilewati, jadi kalau koneksi putus cukup jalankan ulang perintah yang sama.
5. **FK** dipasang setelah semua data masuk — urutan insert jadi tidak relevan.
   Gagal di sini berarti ada baris yatim, bukan constraint yang salah.
6. **Sequence** diselaraskan ke `last_number` sumber. Tanpa ini upload dokumen
   pertama kena `ORA-00001`.
7. **View di-`COMPILE` ulang**, lalu diverifikasi.

#### Yang TIDAK disentuh: ke-14 view di ELLDEV

Delapan di antaranya (`APP_PERSON` 8834 baris, `APP_ORGANIZATION`,
`APP_EMP_INFO_VIEW`, `APP_EMP_LKP_VIEW`, `APP_POSITION_VIEW`,
`APP_POSITION_LIST_VIEW`, `APP_POSITION_LKP_VIEW`, `APP_POSITION_TMP_VIEW`)
membaca schema **`ELLORA`** — data HR sungguhan, tidak ada hubungannya dengan
tabel `APP_*`. Namanya kebetulan juga berawalan `APP_`, jadi **loop `DROP` apa pun
yang memfilter `APP\_%` tanpa membatasi `object_type='TABLE'` akan
menghancurkannya.** Filter di `SyncElldev.java` sengaja dibatasi ke `user_tables`.

Enam sisanya (`APP_FILE_VIEW`, `APP_MAIL_VIEW`, `APP_MAIL_QUEUE_VIEW`,
`APP_MENU_VIEW`, `APP_MENU_LVL_VIEW`, `APP_ROLE_MENU_VIEW`) berdiri di atas tabel
`APP_*`, jadi jadi `INVALID` sesaat setelah DROP dan di-`COMPILE` ulang di langkah 7.

#### Verifikasi yang wajib dibaca

Tool berhenti dengan exit code 1 bila ada selisih. Yang diperiksa: jumlah baris
per tabel sumber-vs-tujuan, `SUM(DBMS_LOB.GETLENGTH())` ketiga kolom BLOB,
`APP_FILE` yang panjang BLOB-nya ≠ `FILE_SIZE`, dan jumlah objek `INVALID`.
Ini bukan formalitas: `KpiDao` sengaja fail-open, jadi tabel yang gagal tersalin
muncul sebagai **grid kosong tanpa error apa pun**.

#### Sesudah sinkronisasi, `01`–`05` tidak perlu dijalankan di ELLDEV

Sumber sudah memuat hasilnya — halaman 101–107, menu `'101'`–`'104'`, tabel
`KPI_PIC_REQUEST_T`/`_D_T`, dan akun demo — jadi semuanya ikut tersalin.

### Melengkapi `kpi@ELLDEV` (production) ke keadaan terbaru repo

`05_kpi_admin_pic.sql`, `06_kpi_year_rollover_schedule.sql`, dan `14_kpi_capaian.sql`
dibuat **setelah** sinkronisasi terakhir (3 Sep 2026), jadi belum ikut tersalin.
`15_deploy_elldev_gap.sql` menjalankan ketiganya sekali jalan lewat `@@`, tanpa
menduplikasi isinya:

```bash
sqlplus kpi@//10.10.214.48:1521/ELLDEV @sql/15_deploy_elldev_gap.sql
```

Kredensial diisi interaktif di prompt SQL*Plus — **jangan** ditulis ke berkas
mana pun, termasuk skrip ini sendiri. Aman dijalankan berulang.

### Menyalin schema + data ke `kpi@ELLPRD` (produksi) — DISIAPKAN, BELUM DIJALANKAN

[`SyncElprd.java`](SyncElprd.java) adalah adaptasi langsung `SyncElldev.java`
di atas (mekanisme identik), sumbernya tetap `BADAK_UTIL@10.10.1.187:1521/XE`,
tujuannya `kpi@ellprd.badaklng.com:1521/ELLPRD`. **Belum pernah dijalankan
maupun diverifikasi**: `ellprd.badaklng.com` tidak terjangkau dari workstation
development biasa (beda jaringan/perlu VPN produksi), jadi cuma bisa
dieksekusi oleh yang punya akses ke situ. Berkas generated-nya sengaja diberi
nama beda (`21_ellprd_schema.sql`, `23_ellprd_fk.sql`,
`ellprd_views_backup.sql`) supaya tidak menimpa arsip ELLDEV di atas.

Sebelum menjalankan `--yes` sungguhan: konfirmasi dulu bentuk JDBC URL yang
benar-benar didukung ELLPRD (`application-prod.properties` memakai bentuk SID
`host:port:SID`, beda dari ELLDEV yang service-name `//host:port/service`) —
lihat komentar di kepala `SyncElprd.java` untuk detail lengkap.

---

## Keadaan awal (hasil `00_precheck.sql`)

**Sudah ada** — seed platform ternyata sudah terpasang dan sudah di-branding KPI:

```
APP_AUDIT   APP_CAT   APP_FILE   APP_MENU   APP_PAGE   APP_PARAMETER
APP_ROLE    APP_ROLE_MENU   APP_ROLE_PAGE   APP_USER   APP_USER_ROLE
KPI_ACL_TARGET_T  KPI_ACL_USER_T  KPI_AUDIT_LOG_T  KPI_DOC_HISTORY_T
KPI_DOC_T  KPI_HR_EMPLOYEE_T  KPI_POSITION_ACL_T  KPI_SCHEMA_HISTORY
KPI_TARGET_T  KPI_YEAR_T
```

- `app_role`: `1=ADMIN`, `2=SYSADM`, `3=USER`
- `app_page`: 18 baris; `app_menu`: 13 baris (Administration › System Adm.)
- `app_user`: `admin`, `sysadm`, `presdir` — **`admin`/`admin123` valid**
  (hash BCrypt bawaan platform)
- `app_parameter`: `APP_NAME='KPI Portal'`, `APP_OWNER='PT Badak NGL'`,
  `APP_PHOTO_URL='http://10.10.1.63/employee/'`
- `app_cat`: `BOOL` (2), `JOB_SCHEDULE` (8), `PAGE_ACTION` (7)
- **Tidak ada satu pun foreign key** pada tabel `APP_*`

**Belum ada** → dibuat oleh langkah 1: `APP_LOG`, `APP_ERROR`, `APP_JOB`, `APP_MAIL`.

### Penyimpangan schema terhadap DDL platform 1.2.2

Tabel `APP_*` di schema ini **bukan** hasil `platform/sql/01_ddl.sql`; bentuknya
memakai kunci bertipe string. Aplikasi tetap berjalan karena Oracle melakukan
konversi implisit, tetapi ini harus diketahui sebelum menyentuh apa pun:

| Kolom | Di schema ini | Di DDL platform 1.2.2 |
|---|---|---|
| `app_role.role_id` | `VARCHAR2(32)` | `NUMBER` |
| `app_menu.menu_id` | `VARCHAR2(32)` | `NUMBER` |
| `app_menu.parent_menu_id` | `VARCHAR2(32)` | `NUMBER` |
| `app_menu.page_id` | `VARCHAR2(64)` | `NUMBER` (FK) |
| `app_role_page.role_id` | `VARCHAR2(36)` | `NUMBER` |
| `app_user.user_id` | `VARCHAR2(32)` → **dilebarkan ke 36** | `VARCHAR2(36)` |
| `app_file` | punya `CREATED_BY`/`CREATED_DATE`/`FILE_SHA256` tambahan | tidak punya |

`app_file.CREATED_BY` dan `CREATED_DATE` berstatus `NOT NULL` tetapi keduanya
ber-`DEFAULT` (`'MIGRATE'` dan `SYSTIMESTAMP`), sehingga `INSERT` platform yang
tidak menyebut kolom itu tetap berhasil.

Konsekuensi praktis: **`spring.jpa.hibernate.ddl-auto` wajib `none`.**
`validate` akan menggagalkan boot, `update` akan mengubah tabel produksi.

---

## 1. `01_platform_missing.sql` — melengkapi tabel platform

Menyalin definisi dari `platform/sql/01_ddl.sql` **tanpa blok `DROP`**, hanya
untuk objek yang belum ada. Dibungkus prosedur `ddl()` yang menelan ORA-00955
(*name already used*) dan ORA-01408, jadi aman dijalankan berulang.

| Objek | Isi |
|---|---|
| `APP_LOG` | activity log platform — dipakai `AppLogService` untuk mencatat SUBMIT/APPROVE/REJECT/UPLOAD/DELETE |
| `APP_ERROR` | error log platform — `GlobalExceptionHandler` menulis ke sini |
| `APP_JOB` | definisi job Quartz |
| `APP_MAIL` | antrean email |
| `SEQ_APP_JOB` | sequence untuk `APP_JOB` |
| 5 indeks | `idx_app_log_created`, `idx_app_log_module`, `idx_app_error_time`, `idx_app_error_solv`, `idx_app_mail_sent` |

Tanpa `APP_LOG` setiap pemanggilan `AppLogService.log(...)` gagal; tanpa
`APP_ERROR` setiap exception tak tertangani gagal dicatat.

---

## 2. `02_platform_fixups.sql` — menyelaraskan schema lama

### (a) Pelebaran kolom — **wajib**

```sql
ALTER TABLE app_user      MODIFY (user_id VARCHAR2(36));
ALTER TABLE app_user_role MODIFY (user_id VARCHAR2(36));
```

`AppUser` platform meng-generate UUID 36 karakter di `@PrePersist`, sedangkan
kolomnya `VARCHAR2(32)`. Tanpa pelebaran ini **setiap pembuatan user baru gagal
`ORA-12899`** — termasuk auto-provisioning karyawan yang login LDAP pertama kali,
yang merupakan premis seluruh fitur request PIC.

Aman: tidak ada FK, dan tiga baris lama (id numerik 32 karakter) tetap valid.

### (b) Reset sequence

`SEQ_APP_PAGE`, `SEQ_APP_MENU`, `SEQ_APP_ROLE` masih di angka **1**, padahal
baris seed sudah memakai id sampai 18 / 13 / 3 (dimasukkan dengan id eksplisit).
`NEXTVAL` pertama dari UI admin akan bentrok `ORA-00001`. Ketiganya dibuat ulang
mulai **200**, di atas rentang seed platform maupun halaman KPI (100-an).

---

## 3. `03_kpi_pic_request.sql` — satu-satunya tabel baru

Dua tabel + satu sequence. **Tidak ada tabel PIC baru** — hak akses yang
dihasilkan ditulis ke `KPI_ACL_TARGET_T` yang sudah ada.

### `KPI_PIC_REQUEST_T` — header pengajuan

| Kolom | Tipe | Keterangan |
|---|---|---|
| `REQ_ID` | `NUMBER(12)` PK | dari `SEQ_KPI_PIC_REQ` |
| `USERNAME` | `VARCHAR2(64)` NOT NULL | = nomor badge = `app_user.username` |
| `STATUS` | `VARCHAR2(10)` NOT NULL, default `'PENDING'` | `PENDING` / `APPROVED` / `REJECTED` |
| `REJECT_REASON` | `VARCHAR2(500 CHAR)` | diisi admin saat menolak |
| `NOTIFIED` | `VARCHAR2(1)` NOT NULL, default `'N'` | `'Y'` setelah pop-up ditutup user |
| `CREATED_BY` / `CREATED_DATE` | `VARCHAR2(50)` / `DATE` NOT NULL | siapa & kapan mengajukan |
| `UPDATED_BY` / `UPDATED_DATE` | `VARCHAR2(50)` / `DATE` | siapa & kapan memutuskan |

Constraint: `KPI_PIC_REQ_PK`, `KPI_PIC_REQ_CK_STATUS`, `KPI_PIC_REQ_CK_NOTIF`.
Indeks: `IDX_KPI_PIC_REQ_USER (USERNAME, STATUS)`, `IDX_KPI_PIC_REQ_STATUS (STATUS, CREATED_DATE)`.

Kolom `Date` di tabel admin membaca `CREATED_DATE` selama `PENDING` dan
`UPDATED_DATE` setelah diputuskan — persis seperti yang diminta.

### `KPI_PIC_REQUEST_D_T` — detail centang

| Kolom | Tipe | Keterangan |
|---|---|---|
| `REQ_ID` | `NUMBER(12)` | FK → `KPI_PIC_REQUEST_T` |
| `TARGET_NAME` | `VARCHAR2(100 CHAR)` | = `KPI_TARGET_T.TARGET_NAME` |
| `SELECTED` | `VARCHAR2(1)` NOT NULL, default `'Y'` | admin boleh meng-`'N'`-kan sebelum approve |

PK `(REQ_ID, TARGET_NAME)`.

**Sengaja tanpa FK ke `KPI_TARGET_T`**: PK tabel itu `(KPI_YEAR, TARGET_NAME)`
sedangkan pengajuan berlaku lintas tahun. Validasi keberadaan target dilakukan di
`KpiPicRequestService.submit()`.

Baris yang di-uncheck admin **tetap disimpan** dengan `SELECTED='N'`, sehingga
selisih antara "apa yang diminta user" dan "apa yang akhirnya diberikan" terekam.

---

## 4. `04_kpi_pages_menu.sql` — halaman, hak akses, menu

Semua `INSERT` memakai `WHERE NOT EXISTS`; `grant_page` memakai UPDATE-lalu-INSERT.

### Halaman baru di `app_page` (id 101–107)

| id | `page_url` | Nama | Catatan |
|---|---|---|---|
| 101 | `/upload` | Upload File | landing setelah login |
| 102 | `/upload/form` | Upload File Action | URL virtual, kunci izin |
| 103 | `/dashboard` | Dashboard KPI | grid dokumen |
| 104 | `/dashboard/form` | Dashboard KPI Action | URL virtual, kunci izin |
| 105 | `/pic-request` | Request PIC | form checklist |
| 106 | `/admin/request` | PIC Request Approval | khusus admin |
| 107 | `/admin/request/form` | PIC Request Action | URL virtual, kunci izin |

`page_url` **relatif terhadap context-path**, mengikuti konvensi platform
(`/admin/user`, bukan `/myapps/admin/user`). URL publiknya menjadi
`http://host:8119/kpi/upload` dan seterusnya.

URL ber-akhiran `/form` tidak dipetakan controller mana pun; keberadaannya murni
sebagai kunci izin untuk aksi tulis.

### Hak akses di `app_role_page`

| Role | Halaman | `action_code` |
|---|---|---|
| `ADMIN` (1), `SYSADM` (2) | ketujuh halaman | `READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT` |
| `USER` (3) | `/upload` | `READ` |
| | `/upload/form` | `SUBMIT,DELETE` |
| | `/dashboard` | `READ` |
| | `/dashboard/form` | `DELETE` |
| | `/pic-request` | `READ,SUBMIT` |

`USER` **tidak diberi** `/admin/request` maupun `/admin/request/form`.

> **"Akun demo admin/admin123 bypass semua role dan page access control"**
> diwujudkan lewat data ini — ADMIN memegang seluruh action code pada seluruh
> halaman. Tidak ada satu pun `if (isAdmin) skipCheck()` di dalam kode.
>
> Batas per department/section **tidak** ditentukan `action_code`. `action_code`
> hanya membuka tombolnya; siapa boleh menyentuh unit kerja mana ditegakkan
> `KpiAccessService` lewat `KPI_ACL_TARGET_T`, dan diulang di server pada setiap
> aksi tulis.

### Menu di `app_menu` (id `'101'`–`'104'`)

```
KPI  ('101', grup, page_id NULL, bi-clipboard-data, order 20)
 ├─ Upload File     ('102' → page 101, bi-cloud-arrow-up, order 10)
 ├─ Dashboard KPI   ('103' → page 103, bi-grid-3x3-gap,   order 20)
 └─ Requested       ('104' → page 106, bi-inbox,          order 30)
```

`app_role_menu`: ADMIN & SYSADM mendapat `101,102,103,104`; USER mendapat
`101,102,103` — **tanpa `104`**.

> Platform menjatuhkan child yang parent-nya tidak ikut di-grant, jadi grup
> `'101'` harus diberikan ke **setiap** role yang boleh melihat leaf-nya.

`/pic-request` sengaja tanpa menu — diakses dari tombol di halaman Upload File.

---

## 5. `05_demo_user.sql` — akun demo role USER

Menambah **baris saja**, tanpa perubahan skema.

| | |
|---|---|
| username | `user` |
| password | `user123` |
| role | `USER` (role_id `3`) |
| `auth_type` | `LOCAL` |
| `user_id` | `00000000-0000-0000-0000-000000000010` |

`auth_type='LOCAL'` membuatnya hidup berdampingan dengan akun LDAP:
`CustomAuthenticationProvider` bercabang pada kolom itu per-user, jadi
menyalakan `app.ldap.enabled=true` tidak mematikan akun ini — sama seperti
`admin`. Hash BCrypt-nya dihasilkan `BCryptPasswordEncoder` versi yang sama
dengan yang dipakai aplikasi, dan sudah diverifikasi cocok dengan hash
`admin123` yang lebih dulu ada di `app_user`.

**Sengaja tanpa penanggungan PIC**, supaya satu akun ini bisa mendemokan
seluruh alur: layar kosong → ajukan → admin setujui/tolak → daftar dokumen.
Kalau langsung dibuat ber-PIC, tiga langkah pertama tidak bisa ditunjukkan
tanpa membersihkan database lebih dulu. Skrip menyertakan blok `INSERT` yang
dikomentari untuk langsung memberi PIC bila memang diperlukan.

Cabut dengan `91_drop_demo_user.sql` sebelum serah-terima produksi. Skrip itu
juga menampilkan dokumen yang pernah diunggah akun demo — hapus lewat aplikasi,
bukan `DELETE` langsung, agar arsip history dan audit tetap konsisten.

---

## 14. `14_kpi_capaian.sql` — modul Capaian KPI

Satu tabel baru + halaman/menu, digabung satu berkas (beda dari pola 03+04
terpisah) karena keduanya selalu dijalankan bersama untuk fitur ini.

### `KPI_CAPAIAN_T`

| Kolom | Tipe | Keterangan |
|---|---|---|
| `KPI_YEAR` / `TARGET_NAME` | `NUMBER(4)` / `VARCHAR2(100 CHAR)` | PK, FK → `KPI_TARGET_T` |
| `CAPAIAN_TW1/2/3` | `NUMBER(5,2)` | persentase capaian, `CHECK BETWEEN 0 AND 100` |
| `DIALOG_TW1/2/3_DATE` | `DATE` | tanggal Pelaksanaan Performance Dialogue |
| `CREATED_BY`/`CREATED_DATE`/`UPDATED_BY`/`UPDATED_DATE` | | audit baris |

Diisi lewat halaman `/capaian` oleh PIC unit kerja tersebut — **tidak ada
kolom ACL baru**, izinnya `CAN_UPLOAD` di `KPI_ACL_TARGET_T` yang sudah ada
(sama dengan izin unggah dokumen). Ditampilkan sebagai tab "Capaian" di
Dashboard (publik & setelah login).

### Halaman & menu (id 110–111, lanjutan dari 101–107)

| id | `page_url` | Nama |
|---|---|---|
| 110 | `/capaian` | Capaian KPI |
| 111 | `/capaian/form` | Capaian KPI Action (URL virtual, kunci izin) |

`USER` mendapat `READ` di `/capaian` dan `SUBMIT` di `/capaian/form` — batas
per unit kerja tetap ditegakkan `KpiAccessService.canUpload()`, bukan
`action_code`. Menu `'106'` (`Capaian KPI`, grup `'101'`) diberikan ke ADMIN,
SYSADM, dan USER.

---

## Tabel yang TIDAK diubah strukturnya

`KPI_TARGET_T`, `KPI_DOC_T`, `KPI_DOC_HISTORY_T`, `KPI_AUDIT_LOG_T`,
`KPI_ACL_USER_T`, `KPI_ACL_TARGET_T`, `KPI_POSITION_ACL_T`, `KPI_YEAR_T`,
`KPI_HR_EMPLOYEE_T`, `KPI_SCHEMA_HISTORY`, `APP_FILE`, `APP_AUDIT`,
`APP_USER` (selain pelebaran `user_id`), `APP_CAT`, `APP_PARAMETER`.

---

## Baris yang ditulis aplikasi saat berjalan

| Tabel | Kapan | Dampak ke portal 8117 |
|---|---|---|
| `KPI_PIC_REQUEST_T` / `_D_T` | user mengajukan, admin memutuskan | nihil — tabel baru |
| `KPI_ACL_TARGET_T` | **saat approve**, satu baris per tahun per target; juga oleh `SCHEDULER` saat rollover tahun (menyalin baris `ACTIVE='Y'` ke tahun baru) | **PIC langsung aktif di 8117 juga** — disengaja |
| `KPI_ACL_USER_T` | saat approve, bila belum ada | chip "PIC: …" muncul di 8117 |
| `KPI_DOC_T`, `APP_FILE`, `KPI_DOC_HISTORY_T` | unggah / hapus dokumen | dokumen langsung tampil/hilang di 8117 |
| `KPI_AUDIT_LOG_T` | setiap UPLOAD / DOWNLOAD / DELETE, termasuk yang DITOLAK | format sama dengan 8117 |
| `APP_LOG` | setiap aksi, lewat `AppLogService` | nihil — 8117 tidak membacanya |
| `APP_USER`, `APP_USER_ROLE` | login LDAP pertama kali seorang karyawan, dan `05_demo_user.sql` | nihil — 8117 hanya `SELECT` |

### Aturan "berlaku semua tahun"

Saat admin menyetujui, untuk setiap target yang tercentang dijalankan:

```sql
UPDATE KPI_ACL_TARGET_T
   SET CAN_UPLOAD='Y', CAN_DELETE='Y', ACTIVE='Y', UPDATED_BY=?, UPDATED_DATE=SYSDATE
 WHERE USERNAME=? AND TARGET_NAME=?;

INSERT INTO KPI_ACL_TARGET_T
       (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, CREATED_BY, CREATED_DATE)
SELECT ?, t.KPI_YEAR, t.TARGET_NAME, 'Y','Y','Y', ?, SYSDATE
  FROM KPI_TARGET_T t
 WHERE t.TARGET_NAME = ? AND t.ACTIVE = 'Y'
   AND NOT EXISTS (SELECT 1 FROM KPI_ACL_TARGET_T a
                    WHERE a.USERNAME = ? AND a.KPI_YEAR = t.KPI_YEAR
                      AND a.TARGET_NAME = t.TARGET_NAME);
```

**UPDATE dulu, baru INSERT** — sengaja bukan pola "nonaktifkan lalu INSERT" milik
`KpiDao.upsertPic`. Pola lama itu kena `ORA-00001` bila baris nonaktif untuk
(username, tahun, target) yang sama sudah pernah ada, yaitu persis saat seseorang
di-PIC-kan ulang setelah dicabut. Bentuk di atas aman dijalankan berulang kali
(sudah diverifikasi: baris `ACTIVE='N'` diaktifkan kembali, tanpa duplikat).

---

## Rollback

```sql
DROP TABLE KPI_PIC_REQUEST_D_T;
DROP TABLE KPI_PIC_REQUEST_T;
DROP SEQUENCE SEQ_KPI_PIC_REQ;

DELETE FROM app_role_menu WHERE menu_id IN ('101','102','103','104');
DELETE FROM app_menu      WHERE menu_id IN ('101','102','103','104');
DELETE FROM app_role_page WHERE page_id BETWEEN 101 AND 107;
DELETE FROM app_page      WHERE page_id BETWEEN 101 AND 107;
COMMIT;
```

`APP_LOG` / `APP_ERROR` / `APP_JOB` / `APP_MAIL` dan pelebaran `user_id`
**sebaiknya dibiarkan** — keempatnya memang bagian dari platform dan tidak
mengganggu portal 8117.

---

## Verifikasi

```bash
# Invarian database (harus 0 baris di kelima query)
sqlplus BADAK_UTIL/<password>@10.10.1.187:1521/XE @sql/90_check_pic_idempotent.sql

# Logika penyaringan target saat approve
java -ea -cp boot/target/classes com.badaklng.kpi.service.KpiPicRequestSelfCheck
```
