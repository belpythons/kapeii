# Komparasi Database Lama → Baru — KPI Portal

Berkas ini membandingkan **database asal** (portal KPI 8117) dengan **database
tujuan** (pengembangan ELLDEV): tabel apa menjadi tabel apa, dan apa isi
datanya. Untuk *cara* menyalinnya dan urutan skripnya, lihat
[`README.md`](README.md) di folder yang sama.

Semua angka diambil dari `BADAK_UTIL@10.10.1.187:1521/XE` pada
**3 September 2026**, yaitu saat penyalinan dijalankan.

---

## 1. Komparasi database

| | Lama (asal) | Baru (tujuan) |
|---|---|---|
| Host : Port | `10.10.1.187` : `1521` | `10.10.214.48` : `1521` |
| Versi Oracle | 11g Express Edition 11.2.0.2.0 | 19c Enterprise Edition 19.0.0.0.0 |
| Pengenal instance | **SID** `XE` | **SERVICE NAME** `ELLDEV` |
| Bentuk JDBC | `jdbc:oracle:thin:@//10.10.1.187:1521/XE` | `jdbc:oracle:thin:@//10.10.214.48:1521/ELLDEV` |
| Schema / user | `BADAK_UTIL` | `KPI` |
| Sifat schema | **bersama** — ada juga `MG_*`, `SPARK_*`, `SHEQ_*`, `SEQ_PSV`, `SEQ_TKI` | **khusus KPI** |
| Tablespace | default XE | `KPI_DATA` (data) + `KPI_LOB` (BLOB) |
| Dipakai portal 8117 | ya, bersama | tidak |
| Profil Spring | `local` (sudah dihapus dari project) | `elldev` — **bawaan** |
| Berkas properti | `application-local.properties` (sudah dihapus) | `application-elldev.properties` |

> **SID vs service name.** URL lama berbentuk `host:port:sid`, URL baru
> `//host:port/service`. Menyalin bentuk lama apa adanya ke ELLDEV gagal connect.

> **Profil `local` dihapus.** Project ini sekarang hanya punya profil `elldev`
> dan `prod` — tabel di atas dipertahankan sebagai catatan historis migrasi,
> bukan sebagai konfigurasi yang masih ada. Database `BADAK_UTIL@XE` itu
> sendiri tidak dihapus/disentuh, tetap dipakai portal 8117.

> **Catatan alamat.** Alamat yang semula diberikan `10.10.124.48` tidak menjawab
> di port 1521. Yang benar `10.10.214.48` — digit `124` dan `214` tertukar.

Password tidak ada di berkas mana pun dalam repo; dibaca dari `${DB_USERNAME}` /
`${DB_PASSWORD}`.

---

## 2. Komparasi nama tabel — **tidak ada satu pun yang berganti nama**

| Lama | Baru |
|---|---|
| `BADAK_UTIL.APP_USER` | `KPI.APP_USER` |
| `BADAK_UTIL.KPI_DOC_T` | `KPI.KPI_DOC_T` |
| …dan seterusnya untuk ke-27 tabel | nama identik, hanya schema-nya berganti |

Ini keputusan sadar. Di seluruh kode **tidak ada satu pun referensi
berkualifikasi schema** — nol kemunculan `BADAK_UTIL.X` atau `KPI.X`, tidak ada
`hibernate.default_schema`, tidak ada `@Table(schema=…)`. Setiap tabel dirujuk
polos, sehingga Oracle menyelesaikannya ke schema user yang sedang login.
Berpindah database cukup mengganti kredensial koneksi; kode tidak disentuh.

Sebaliknya, **mengganti nama tabel justru merusaknya**: nama `KPI_*` di-hardcode
sebagai string literal SQL di ~35 tempat pada `KpiDao.java`,
`KpiPicRequestDao.java`, dan `KpiPicRequestService.java` — tanpa konstanta, tanpa
kunci konfigurasi, tanpa cara meng-override.

Awalan `KPI_` **bukan nama schema**, melainkan bagian dari nama tabel. Di
database lama awalan itu yang memisahkan tabel KPI dari `MG_*`/`SPARK_*`/`SHEQ_*`
di schema bersama. Di schema `KPI` yang khusus, awalan itu jadi mubazir secara
logis tetapi tetap dipertahankan supaya kode tidak perlu diubah.

---

## 3. Rekap data — kelompok platform (`APP_*`)

Milik pustaka `com.badaklng:platform`: login, role, halaman, menu, log, berkas.

| Lama → Baru | Baris | Rekap isi |
|---|---:|---|
| `APP_USER` | **4** | `admin` (Administrator), `sysadm` (System Administrator), `presdir` (President Director), `user` (Demo User) — keempatnya `AUTH_TYPE='LOCAL'`, semuanya aktif. `username` = nomor badge karyawan untuk akun hasil LDAP |
| `APP_ROLE` | **3** | `1=ADMIN`, `2=SYSADM`, `3=USER` — semuanya aktif |
| `APP_USER_ROLE` | **4** | ADMIN 2 user, SYSADM 1, USER 1 |
| `APP_PAGE` | **25** | 18 halaman bawaan platform + **7 halaman KPI id 101–107** |
| `APP_ROLE_PAGE` | **55** | ADMIN 25 halaman, SYSADM 25, USER 5 |
| `APP_MENU` | **17** | 13 menu platform (Administration › System Adm. › 11 leaf) + **4 menu KPI id 101–104** |
| `APP_ROLE_MENU` | **37** | ADMIN 17 menu, SYSADM 17, USER 3 (tanpa *Requested*) |
| `APP_FILE` | **2011** | **isi biner seluruh dokumen**, `FILE_DATA BLOB` — **2196 MB**. Hanya **497** di antaranya milik KPI; sisanya milik aplikasi lain di schema bersama |
| `APP_PARAMETER` | **6** | `APP_NAME='KPI Portal'`, `APP_OWNER='PT Badak NGL'`, `APP_PHOTO_URL='http://10.10.1.63/employee/'`, `MAIL_FROM`, `MAIL_SERVER`, `ADMIN_MAIL` (kosong) |
| `APP_CAT` | **17** | `PAGE_ACTION` 7, `JOB_SCHEDULE` 8, `BOOL` 2 |
| `APP_LOG` | **14** | activity log platform |
| `APP_ERROR` | **3** | exception yang tertangkap `GlobalExceptionHandler` |
| `APP_AUDIT` | **0** | belum dipakai |
| `APP_JOB` | **0** | definisi job Quartz — belum dipakai |
| `APP_MAIL` | **0** | antrean email — belum dipakai |

### Tujuh halaman KPI di `APP_PAGE`

| id | URL | Nama |
|---|---|---|
| 101 | `/upload` | Upload File |
| 102 | `/upload/form` | Upload File Action — URL virtual, kunci izin |
| 103 | `/dashboard` | Dashboard KPI |
| 104 | `/dashboard/form` | Dashboard KPI Action — URL virtual, kunci izin |
| 105 | `/pic-request` | Request PIC |
| 106 | `/admin/request` | PIC Request Approval |
| 107 | `/admin/request/form` | PIC Request Action — URL virtual, kunci izin |

URL berakhiran `/form` tidak dipetakan controller mana pun; keberadaannya murni
sebagai kunci izin untuk aksi tulis.

### Empat menu KPI di `APP_MENU`

```
KPI  (101, grup, tanpa page)
 ├─ Upload File     (102 → page 101)
 ├─ Dashboard KPI   (103 → page 103)
 └─ Requested       (104 → page 106)   ← hanya ADMIN & SYSADM
```

---

## 4. Rekap data — kelompok inti KPI (`KPI_*`)

Diwarisi dari portal 8117: unit kerja, dokumen, hak PIC, audit.

| Lama → Baru | Baris | Rekap isi |
|---|---:|---|
| `KPI_TARGET_T` | **242** | daftar unit kerja per tahun. Per level: `SECTION` 152, `SUB` 65, `MAIN` 25. Per tahun: 2022→47, 2023→48, 2024→47, 2025→50, 2026→50. PK `(KPI_YEAR, TARGET_NAME)` |
| `KPI_DOC_T` | **506** | satu baris per (tahun, unit kerja, periode). Status `A` 426 / `D` 80 (soft delete). Per tahun: 2022→54, 2023→63, 2024→111, 2025→149, 2026→129 |
| `KPI_DOC_HISTORY_T` | **243** | arsip versi lama, **346 MB inline** di `DOC_FILE`. `HIST_ACTION`: `U` (diganti) 158, `D` (dihapus) 85 |
| `KPI_ACL_USER_T` | **26** | akun PIC, PK `USERNAME` (= nomor badge). 1 admin, 26 aktif |
| `KPI_ACL_TARGET_T` | **483** | hak PIC per unit kerja, PK `(USERNAME, KPI_YEAR, TARGET_NAME)`. 482 aktif, 26 user unik, 44 unit kerja unik |
| `KPI_AUDIT_LOG_T` | **414** | jejak setiap aksi dokumen, **termasuk yang ditolak**. Tanpa FK sama sekali |
| `KPI_HR_EMPLOYEE_T` | **577** | snapshot karyawan; sekali muat, tanpa job penyegar |
| `KPI_YEAR_T` | **5** | 2022–2026, `IS_CURRENT='Y'` hanya pada 2026. **Tidak dibaca kode mana pun** |
| `KPI_SCHEMA_HISTORY` | **12** | ledger migrasi milik portal 8117 |
| `KPI_POSITION_ACL_T` | **0** | hak baca berbasis jabatan — fiturnya nonaktif |

### Enam periode dokumen (`KPI_DOC_T.PERIOD_INDEX`)

| Index | Label | Baris |
|---|---|---:|
| 0 | `KPI <tahun>` | 131 |
| 1 | `Petunjuk Teknis` | 83 |
| 2 | `Tri Wulan - I` | 89 |
| 3 | `Tri Wulan - II` | 98 |
| 4 | `Tri Wulan - III` | 48 |
| 5 | `Tri Wulan - IV` | 57 |

`UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX)` — **satu slot hanya boleh punya
satu dokumen**; mengunggah ulang berarti *mengganti*, bukan menambah.

### Rekap `KPI_AUDIT_LOG_T`

| Aksi / hasil | Baris |
|---|---:|
| `REPLACE/OK` | 153 |
| `UPLOAD/OK` | 120 |
| `DELETE/OK` | 85 |
| `UPLOAD/DENIED` | 16 |
| `DOWNLOAD/OK` | 13 |
| `DELETE/DENIED` | 7 |
| `LOGIN/DENIED` | 6 |
| `SWITCH_USER/OK` | 6 |
| `SAVE_PIC/DENIED` | 4 |
| `SWITCH_BACK/OK` | 3 |
| `DELETE_PIC/DENIED` | 1 |

---

## 5. Rekap data — kelompok pengajuan PIC (`KPI_PIC_REQUEST*`)

Satu-satunya kelompok yang **baru dibuat aplikasi ini** (bukan warisan 8117).
Menyimpan *pengajuannya*, bukan hak aksesnya — hak yang dihasilkan ditulis ke
`KPI_ACL_TARGET_T`.

| Lama → Baru | Baris | Rekap isi |
|---|---:|---|
| `KPI_PIC_REQUEST_T` | **2** | `REQ_ID 4` user → `REJECTED`; `REQ_ID 5` user → `APPROVED` |
| `KPI_PIC_REQUEST_D_T` | **16** | detail centang: 14 baris untuk REQ 4, 2 baris untuk REQ 5. PK `(REQ_ID, TARGET_NAME)` |

DDL keduanya satu-satunya yang ditulis tangan di repo
([`03_kpi_pic_request.sql`](03_kpi_pic_request.sql)). Sisanya di-generate dari
struktur nyata database lama.

---

## 6. Rekap objek non-tabel

| Jenis | Lama | Baru | Keterangan |
|---|---:|---:|---|
| Tabel `APP_*` + `KPI_*` | 27 | 27 | nama identik |
| Sequence `SEQ_APP_*` / `SEQ_KPI_*` | 8 | 8 | `last_number` diselaraskan dari sumber |
| Index non-constraint | 23 | 23 | |
| Foreign key | 6 | 6 | semuanya pada tabel `KPI_*`; `APP_*` memang tanpa FK |
| Trigger pada `APP_*`/`KPI_*` | 0 | 0 | tidak ada |
| View | 0 | **14** | milik ELLDEV, tidak ada di database lama — lihat §8 |

### Kedelapan sequence

`SEQ_APP_JOB`, `SEQ_APP_MENU`, `SEQ_APP_PAGE`, `SEQ_APP_ROLE`,
`SEQ_KPI_AUDIT_LOG`, `SEQ_KPI_DOC`, `SEQ_KPI_DOC_HISTORY`, `SEQ_KPI_PIC_REQ`.

`last_number` disalin dari sumber, bukan dihitung dari `MAX(id)`. Tanpa langkah
itu sequence di schema baru mulai dari 1 sementara tabelnya sudah berisi ratusan
baris — **upload dokumen pertama langsung kena `ORA-00001`**.

### Keenam foreign key

| Constraint | Dari | Ke |
|---|---|---|
| `KPI_ACL_TGT_FK_TARGET` | `KPI_ACL_TARGET_T (KPI_YEAR, TARGET_NAME)` | `KPI_TARGET_T` |
| `KPI_ACL_TGT_FK_USER` | `KPI_ACL_TARGET_T (USERNAME)` | `KPI_ACL_USER_T` — `ON DELETE CASCADE` |
| `KPI_DOC_FK_TARGET` | `KPI_DOC_T (KPI_YEAR, TARGET_NAME)` | `KPI_TARGET_T` |
| `KPI_DOC_FK_APPFILE` | `KPI_DOC_T (APP_FILE_ID)` | `APP_FILE` |
| `KPI_POS_ACL_FK_TARGET` | `KPI_POSITION_ACL_T (KPI_YEAR, TARGET_NAME)` | `KPI_TARGET_T` |
| `KPI_PIC_REQ_D_FK` | `KPI_PIC_REQUEST_D_T (REQ_ID)` | `KPI_PIC_REQUEST_T` |

**Kunci penghubung di seluruh sistem adalah `TARGET_NAME`** — string nama unit
kerja seperti `IT Section` atau `DEPUTY DIR, SUSTAINABILITY`, bukan id angka.
Konsekuensinya: 20 nama mengandung `&`, sehingga setiap skrip seed wajib memakai
`SET DEFINE OFF`.

---

## 7. Kondisi `kpi@ELLDEV` **sebelum** disinkronkan

Schema tujuan tidak berangkat dari kosong. Isinya 14 tabel `APP_*` versi
**platform 1.2.2** beserta seed-nya sendiri — struktur yang **berbeda** dari
database lama:

| Tabel | Baris sebelum (platform) | Baris sesudah (dari sumber) |
|---|---:|---:|
| `APP_PAGE` | 20 | **25** |
| `APP_ROLE_PAGE` | 36 | **55** |
| `APP_ROLE_MENU` | 28 | **37** |
| `APP_CAT` | 16 | **17** |
| `APP_MENU` | 15 | **17** |
| `APP_USER` | 3 | **4** |
| `APP_USER_ROLE` | 3 | **4** |
| `APP_ROLE` | 3 | 3 |
| `APP_PARAMETER` | 6 | 6 |
| `APP_FILE` | 0 | **2011** |
| `APP_ERROR`, `APP_JOB`, `APP_LOG`, `APP_MAIL` | 0 | 3 / 0 / 14 / 0 |
| `APP_AUDIT` | **tidak ada** | 0 |
| seluruh `KPI_*` (12 tabel) | **tidak ada** | terisi penuh |

### Kenapa tabel lama itu harus di-DROP, bukan diisi apa adanya

Struktur platform 1.2.2 tidak muat menampung data sumber:

| Kolom | Sumber `BADAK_UTIL` | ELLDEV sebelumnya |
|---|---|---|
| `APP_ROLE.ROLE_ID`, `APP_MENU.MENU_ID`, `APP_ROLE_PAGE.ROLE_ID` | `VARCHAR2` | `NUMBER` |
| `APP_MENU.PAGE_ID`, `PARENT_MENU_ID` | `VARCHAR2(64)` / `(32)` | `NUMBER` |
| `APP_USER.FULL_NAME`, `EMAIL` | `VARCHAR2(400)` | `VARCHAR2(100)` |
| `APP_USER.PASSWORD` | `VARCHAR2(200)` | `VARCHAR2(100)` |
| `APP_PARAMETER.PARAM_VALUE` | `VARCHAR2(4000)` | `VARCHAR2(500)` |
| `APP_CAT.CAT_LABEL` | `VARCHAR2(1020)` | `VARCHAR2(200)` |
| `APP_FILE.FILE_SIZE` | `NUMBER` | `BINARY_DOUBLE` |
| `APP_FILE` | punya `CREATED_BY`, `CREATED_DATE`, `UPDATED_BY`, `UPDATED_DATE`, `FILE_SHA256` | **tidak punya kelimanya** |
| kolom `*_DATE` | `TIMESTAMP(6)` | `DATE` |

Karena `11_elldev_schema.sql` di-generate dari struktur **nyata** di
`BADAK_UTIL`, penyimpangan terhadap DDL platform 1.2.2 ikut terbawa dan tetap
konsisten di kedua database. Inilah sebabnya `spring.jpa.hibernate.ddl-auto`
wajib `none` di kedua profil: `validate` menggagalkan boot, `update` mengubah
tabel produksi.

---

## 8. Yang ada di ELLDEV tapi **tidak** di database lama: 14 view

Kode aplikasi tidak merujuk satu pun dari ke-14 view ini, dan tidak ada satu pun
yang ikut disalin dari sumber — semuanya milik ELLDEV.

**Delapan view HR** membaca schema `ELLORA` — data karyawan sungguhan:

| View | Sumber | Baris |
|---|---|---:|
| `APP_PERSON` | `ELLORA.TBL_PERSON` | 8834 |
| `APP_POSITION_VIEW` | `ELLORA.PS_BX_EMP_INFO_DETAIL` + `TBLPOSITION_*` | 660 |
| `APP_POSITION_LIST_VIEW` | `ELLORA.TBLPOSITION_LIST` | 658 |
| `APP_EMP_INFO_VIEW` | `ELLORA.PS_BX_EMP_INFO_DETAIL` | 585 |
| `APP_POSITION_LKP_VIEW` | `ELLORA.TBLPOSITION_LIST` | 349 |
| `APP_ORGANIZATION` | `ELLORA.CSS_ORGANIZATION` | 110 |
| `APP_POSITION_TMP_VIEW` | `ELLORA.TBLPOSITION_TMP` | 56 |
| `APP_EMP_LKP_VIEW` | `ELLORA.TBL_PERSON` | 1 |

Namanya berawalan `APP_` persis seperti tabel platform, sehingga **loop `DROP`
apa pun yang memfilter `APP\_%` tanpa membatasi `object_type='TABLE'` akan
menghancurkan kedelapannya.** Filter di `SyncElldev.java` sengaja dibatasi ke
`user_tables`.

**Enam view platform** berdiri di atas tabel `APP_*` — `APP_FILE_VIEW`,
`APP_MAIL_VIEW`, `APP_MAIL_QUEUE_VIEW`, `APP_MENU_VIEW`, `APP_MENU_LVL_VIEW`,
`APP_ROLE_MENU_VIEW`. Keenamnya jadi `INVALID` sesaat setelah DROP dan
di-`COMPILE` ulang di akhir proses. DDL ke-14-nya dicadangkan ke
`elldev_views_backup.sql`.

---

## 9. Yang TIDAK ikut pindah

| | Keterangan |
|---|---|
| Tabel `MG_*`, `SPARK_*`, `SHEQ_*`, `SEQ_PSV`, `SEQ_TKI` | milik aplikasi lain di schema bersama `BADAK_UTIL`. Filter `APP_`/`KPI_` di `SyncElldev.java` sengaja menyaringnya |
| Berkas di filesystem | **tidak ada.** Semua PDF berupa BLOB di `APP_FILE.FILE_DATA` dan `KPI_DOC_HISTORY_T.DOC_FILE`. `KpiProps.root` (`/home/it-project/kpi-portal/kpi/2025`) adalah dead code — getter-nya tidak pernah dipanggil. Memigrasi dokumen = memigrasi baris, bukan menyalin folder |
| Foto karyawan | dilayani HTTP dari luar lewat `APP_PARAMETER.APP_PHOTO_URL`. Tidak ada di database mana pun |
| Tabel "profile" | tidak pernah ada. `ProfileController` hanya membaca dan menulis `APP_USER` |
| 2 synonym (`ART_STOP_VIEW`, `EXT_PODS_OVERVIEW` → `SHEQADMIN`) | milik aplikasi lain |

---

## 10. Kriteria terima

Angka pada §3–§5 berlaku ganda: gambaran skala **dan kriteria terima**. Kalau
`kpi@ELLDEV` menunjukkan angka yang lebih kecil, penyalinannya tidak lengkap.
`SyncElldev.java` memeriksanya sendiri di akhir proses dan berhenti dengan exit
code 1 bila ada selisih:

1. `COUNT(*)` per tabel, sumber vs tujuan — 27 tabel harus cocok semua;
2. `SUM(DBMS_LOB.GETLENGTH(...))` untuk `APP_FILE.FILE_DATA`,
   `KPI_DOC_T.DOC_FILE`, `KPI_DOC_HISTORY_T.DOC_FILE` — **2196 MB** dan
   **346 MB** harus sama persis di kedua sisi;
3. `APP_FILE` yang panjang BLOB-nya ≠ `FILE_SIZE` — harus 0;
4. objek `INVALID` di tujuan — harus 0.

> **Kenapa harus dicek dengan query, bukan dengan membuka aplikasi.**
> Seluruh jalur baca `KpiDao` menangkap exception dan mengembalikan list kosong
> (`:164`, `:199`, `:231`, `:266`, `:296`). Tabel yang hilang atau kosong muncul
> sebagai **grid kosong tanpa pesan error apa pun** — sama persis tampilannya
> dengan "memang belum ada datanya".

Invarian PIC diperiksa terpisah oleh
[`90_check_pic_idempotent.sql`](90_check_pic_idempotent.sql); kelima query-nya
harus mengembalikan 0 baris. Berkas itu berjalan apa adanya di kedua database —
yang menentukan hanya sebagai siapa sesi-nya login.

---

## 11. Konsekuensi operasional

Di database lama aplikasi ini **berbagi tabel dengan portal 8117**: PIC yang
disetujui dan dokumen yang diunggah langsung tampil di sana juga. Di ELLDEV
tidak — schema-nya terpisah. Setelah penyalinan, kedua database mulai
**menyimpang sejak menit pertama**. ELLDEV adalah salinan sesaat, bukan replika
yang tersinkron; tidak ada job atau trigger yang menyatukannya kembali.

`KPI_SCHEMA_HISTORY` di ELLDEV berisi riwayat migrasi **portal lama**, bukan
riwayat schema ELLDEV — jangan dipakai sebagai penanda versi.
