# Modul Capaian KPI — tab publik + halaman pelaporan PIC

## Context

Landing page KPI (`/dashboard` untuk yang sudah login, `/dashboard-public` untuk anonymous —
dibangun di commit `807aaa5`/`38ef555`) saat ini cuma menampilkan satu panel: grid dokumen KPI
per unit kerja (`kpi/fragments/dashboard-content.html :: grid(...)`). User minta panel kedua:
tabel **Capaian KPI** — persentase capaian TW-I/II/III dan tanggal Pelaksanaan Performance
Dialogue TW-I/II/III per Fungsi (unit kerja), sesuai contoh di `modul capaian kpi.jpeg`.

Konsepnya sengaja disamakan dengan modul Upload Dokumen yang sudah ada: satu PIC hanya boleh
mengisi capaian untuk department/section yang jadi tanggung jawabnya (baris `KPI_ACL_TARGET_T`),
dan hasil laporannya tetap terbuka tanpa login di landing page (read-only, tanpa kolom audit),
sementara PIC yang login mengelolanya lewat halaman sidebar baru.

Tiga keputusan sudah dikonfirmasi ke user:
1. **Reuse `CAN_UPLOAD`** dari `KPI_ACL_TARGET_T` sebagai izin edit capaian — tidak ada kolom ACL
   baru. PIC dokumen = PIC pelaporan capaian.
2. Tab Capaian menampilkan **seluruh unit kerja aktif** di `KPI_TARGET_T` tahun berjalan (sama
   populasinya dengan tab Dashboard), bukan cuma yang sudah punya PIC — baris tanpa data tampil
   kosong/strip.
3. Form input PIC ditaruh di **halaman/menu sidebar baru** `/capaian`, mengikuti pola `/upload`
   persis (route, page/menu SQL, controller, view terpisah) — bukan digabung ke halaman Upload.

Stack: Spring Boot 2.7.18 + Thymeleaf (layout dialect), Oracle via `JdbcTemplate` (tanpa JPA di
modul KPI), Bootstrap 5 (tab JS sudah termuat lewat `bootstrap.bundle.min.js`, tidak perlu
dependency baru), DataTables untuk listing (pola sudah dipakai di `kpi/admin/pic.html`).

## Skema database — `sql/14_kpi_capaian.sql` (file baru)

Ikuti pola idempoten `sql/03_kpi_pic_request.sql` (satu-satunya DDL benar-benar baru di repo ini,
`EXECUTE IMMEDIATE` + abaikan `ORA-00955`/`ORA-01408`), **bukan** `sql/11_elldev_schema.sql` yang
GENERATED oleh `SyncElldev.java` dan tidak boleh diedit tangan.

```sql
CREATE TABLE KPI_CAPAIAN_T (
    KPI_YEAR         NUMBER(4)                NOT NULL,
    TARGET_NAME      VARCHAR2(100 CHAR)       NOT NULL,
    CAPAIAN_TW1      NUMBER(5,2),
    CAPAIAN_TW2      NUMBER(5,2),
    CAPAIAN_TW3      NUMBER(5,2),
    DIALOG_TW1_DATE  DATE,
    DIALOG_TW2_DATE  DATE,
    DIALOG_TW3_DATE  DATE,
    CREATED_BY       VARCHAR2(32)             NOT NULL,
    CREATED_DATE     DATE DEFAULT SYSDATE     NOT NULL,
    UPDATED_BY       VARCHAR2(32),
    UPDATED_DATE     DATE,
    CONSTRAINT KPI_CAPAIAN_PK PRIMARY KEY (KPI_YEAR, TARGET_NAME),
    CONSTRAINT KPI_CAPAIAN_FK_TARGET FOREIGN KEY (KPI_YEAR, TARGET_NAME)
               REFERENCES KPI_TARGET_T (KPI_YEAR, TARGET_NAME),
    CONSTRAINT KPI_CAPAIAN_CK_TW1 CHECK (CAPAIAN_TW1 BETWEEN 0 AND 100),
    CONSTRAINT KPI_CAPAIAN_CK_TW2 CHECK (CAPAIAN_TW2 BETWEEN 0 AND 100),
    CONSTRAINT KPI_CAPAIAN_CK_TW3 CHECK (CAPAIAN_TW3 BETWEEN 0 AND 100)
);
```

Tambahkan page/menu registration di file yang sama (helper `add_page`/`grant_page`/`add_menu`/
`grant_menu` — salin persis dari `sql/04_kpi_pages_menu.sql`). Id lanjutan yang masih kosong
(dicek lewat grep seluruh `sql/*.sql`: terpakai sampai page `109`, menu `'105'`):

- `add_page(110, 'Capaian KPI', '/capaian', ...)`, `add_page(111, 'Capaian KPI Action', '/capaian/form', ...)`
- USER: `grant_page(role, '/capaian', 'READ')`, `grant_page(role, '/capaian/form', 'SUBMIT')`
- ADMIN/SYSADM: `c_all` seperti halaman lain
- `add_menu('106', 'Capaian KPI', '110', 'bi-bar-chart-line', 15, '101')` (grup `'101'` = KPI),
  grant ke ADMIN/SYSADM/USER — pola persis baris `add_menu('102', ...)` untuk Upload File.

Catatan: **bukan** kolom ACL baru — pemeriksaan akses tetap lewat `KpiAccessService.canUpload()`
yang sudah ada.

## Backend

**Model** — `boot/src/main/java/com/badaklng/kpi/model/KpiCapaian.java` (baru): POJO polos
seperti `KpiDoc.java` (getter/setter, tanpa anotasi) — `kpiYear`, `targetName`, `capaianTw1/2/3`
(`BigDecimal`, nullable), `dialogTw1/2/3Date` (`String` format `yyyy-MM-dd`, nullable),
`createdBy/createdDate/updatedBy/updatedDate`.

**DAO** — tambah method di `KpiDao.java` yang sudah ada (jangan bikin DAO baru, ikuti pola satu
DAO per modul):
- `List<KpiCapaian> listCapaian(int year)` — `SELECT * FROM KPI_CAPAIAN_T WHERE KPI_YEAR = ?`,
  fail-closed (try/catch/log/return empty list) seperti method lain di file ini.
- `void upsertCapaian(KpiCapaian c)` — `UPDATE ...`, kalau `SQL%ROWCOUNT`/`jdbc.update(...)==0`
  baru `INSERT` — pola dua-langkah yang sama dipakai `grant_page()` di SQL (bukan `MERGE`, biar
  konsisten gaya penulisan DAO di file ini).
- **Tidak perlu** method ACL baru — reuse `dao.aclCan(username, year, target, "UPLOAD")` dan
  `dao.aclTargets(username, year)` yang sudah ada.

**Service** — `KpiCapaianService.java` (baru, kecil):
- `listForDashboard(int year)` — join `dao.listCapaian(year)` ke `dao.listTargets(year)` (semua
  target aktif tahun itu, urut `DISPLAY_ORDER`), baris tanpa data capaian tetap muncul dengan
  field null → template render strip/kosong. Dipakai tab publik & tab Capaian setelah login.
- `myRows(int year)` — target yang boleh dikelola user: `access.isAdmin() ? semua target :
  access.myTargets(year)`, join ke data capaian yang sudah ada — pola identik
  `KpiUploadController.rowsFor()` (`boot/.../controller/KpiUploadController.java:167-216`).
- Normalisasi & validasi persen di sisi server (pertahanan kedua setelah JS): method privat kecil
  yang strip `%` di akhir, `parse`, tolak kalau bukan angka atau di luar 0–100 — jangan bikin
  kelas util terpisah untuk ini, satu method statis cukup.

**Controller `/dashboard`** — tambahkan pada `KpiDashboardController.dashboard()`
(`boot/.../controller/KpiDashboardController.java:62-98`): satu baris
`model.addAttribute("capaianRows", capaianService.listForDashboard(year))`, memakai `year` yang
sudah dihitung di method itu. Tidak ada percabangan auth tambahan — kolom Update Date/By yang
dikondisikan di template lewat `authenticated` yang sudah ada di model.

**Controller baru** — `KpiCapaianController.java`, mengikuti pola gabungan
`KpiUploadController.java` (list, `guard.require(LIST_URL)`, blank-state reuse `KpiPicRequestService`)
+ `KpiDocActionController.java` (aksi tulis, re-validasi `access.canUpload()` di server — jangan
percaya field form tersembunyi, audit log tiap DENIED/OK lewat `KpiAuditService`):
- `GET /capaian` → `kpi/capaian`, model: `rows` dari `capaianService.myRows(year)`, `isAdmin`,
  `years`, plus `pending`/`rejection` (reuse `KpiPicRequestService`, sama seperti Upload — satu
  alur "Request PIC" untuk kedua modul, jangan diduplikasi).
- `POST /capaian/save` → terima `target_name`, `year`, `capaian_tw1/2/3` (string mentah, mis.
  `"85"` atau `"85%"`), `dialog_tw1/2/3_date`; cek ulang `access.canUpload(target, year)`; kalau
  ditolak → audit `DENIED` + redirect flash pesan (pola `KpiDocActionController.java:86-94`);
  kalau lolos → normalisasi persen, `dao.upsertCapaian(...)` dengan `updatedBy =
  access.currentUsername()`, `updatedDate = sekarang`; audit `OK`; redirect balik ke `/capaian`.

## Views

**`kpi/fragments/capaian-content.html`** (baru) — fragment `capaian(showAudit)`, mirror
`dashboard-content.html :: grid(showTitle)`: tabel `<table class="table table-hover table-sm"
id="capaianTable">` dengan kolom Fungsi, Capaian TW-I/II/III, Pelaksanaan PD TW-I/II/III, dan
`<th th:if="${showAudit}">Update Date</th>`/`Update By` di akhir — `th:each` atas `capaianRows`.
DataTables enhance persis pola `kpi/admin/pic.html:57-88,166-173` (`dom:'rtip'`, tanpa
server-side processing — datanya kecil, ≤250 baris).

**Tab wiring di `dashboard-public.html` dan `dashboard.html`** — bungkus body yang sekarang cuma
satu panel (`dashboard-content :: grid(...)`) dengan Bootstrap native tabs (JS-nya sudah termuat
lewat `bootstrap.bundle.min.js`, **tidak ada dependency baru**):
```html
<ul class="nav nav-tabs" role="tablist">
  <li class="nav-item"><button class="nav-link active" data-bs-toggle="tab" data-bs-target="#tabDashboard">Dashboard</button></li>
  <li class="nav-item"><button class="nav-link" data-bs-toggle="tab" data-bs-target="#tabCapaian">Capaian</button></li>
</ul>
<div class="tab-content">
  <div class="tab-pane fade show active" id="tabDashboard">
      <th:block th:replace="~{kpi/fragments/dashboard-content :: grid(...)}"/>
  </div>
  <div class="tab-pane fade" id="tabCapaian">
      <th:block th:replace="~{kpi/fragments/capaian-content :: capaian(...)}"/>
  </div>
</div>
```
`dashboard-public.html` → `capaian(false)` (anon selalu tanpa kolom audit — halaman ini cuma
dirender untuk `authenticated == false`, lihat `KpiDashboardController.dashboard()`).
`dashboard.html` → `capaian(true)` (halaman ini cuma dirender untuk user yang login).

**`kpi/capaian.html`** (baru, halaman sidebar) — decorate `layout/kpi-base` seperti
`kpi/upload.html`: satu `<table>` per target milik user, kolom TW1-3 % (`<input type="text"
class="kpi-percent-input">`, bukan `type=number` supaya bisa terima `"85%"` sekaligus `"85"`) dan
3 tanggal (`<input type="date">` — native HTML5, sudah cukup; Flatpickr sudah ter-vendor & di-load
global di `layout/kpi-base.html` tapi belum pernah benar-benar dipakai di manapun, jadi tidak ada
alasan menambah setup baru untuk satu form ini), tombol Simpan per baris → `POST /capaian/save`.
Reuse blok blank-state "belum ada penanggungan"/"pengajuan menunggu" dari `upload.html:53-83` apa
adanya (struktur `pending`/`rejection` sama).

## Frontend JS

Tambahkan ke `static/js/kpi-ui.js` (jangan file baru — sudah jadi tempat behavior spesifik-KPI
lain): listener `blur` pada `.kpi-percent-input` — kalau isinya angka valid dan belum diakhiri
`%`, tambahkan `%`; kalau sudah ada `%`, biarkan. ~15 baris, tanpa dependency.

## Verifikasi

1. `mvn spring-boot:run -pl boot -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC
   -Doracle.jdbc.timezoneAsRegion=false"` (perlu `DB_USERNAME`/`DB_PASSWORD` — lihat
   `README.md:56-73`), jalankan `sql/14_kpi_capaian.sql` dulu di skema `ELLDEV`.
2. Buka `http://localhost:8119/kpi/dashboard-public` **tanpa login** → dua tab muncul, tab Capaian
   tampil sebagai tabel read-only tanpa kolom Update Date/By.
3. Login `user`/`user123` (demo account tanpa penanggungan, `README.md:73`) → `/capaian` harus
   menampilkan blank-state "belum ada penanggungan" yang sama dengan `/upload`.
4. Login `admin`/`admin123` → `/capaian` menampilkan seluruh unit kerja; isi salah satu baris
   (ketik `85` di Capaian TW-I → cek auto-format jadi `85%` saat blur; ketik `90%` → tidak dobel
   jadi `90%%`), isi tanggal, Simpan.
5. Buka `/dashboard` (login) → tab Capaian menunjukkan baris yang baru disimpan lengkap dengan
   Update Date & Update By; buka `/dashboard-public` (logout/incognito) → baris sama tampil tanpa
   dua kolom itu.
6. Jalankan ulang `sql/14_kpi_capaian.sql` dua kali → tidak error (idempotent).
