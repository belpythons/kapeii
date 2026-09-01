# KPI Portal — STAGE 4 · Laporan Eksekusi (Deployment & Verifikasi Parity)

> Tanggal: 2026-08-14. Scope (master plan Step G produksi): build WAR produksi,
> verifikasi isi/keamanan WAR, regresi E2E terhadap Oracle (lokal = Oracle
> PORTAL_KPI pada Docker `local-oracle`), dan verifikasi denial-path + audit.
>
> **Blocker infra yang menghalangi deploy sungguhan pada tanggal ini:**
> Oracle produksi `10.10.1.187:1521` dan LDAP `rldapbtg.badaklng.com:389`
> **tidak reachable** dari mesin dev (hasil `Test-NetConnection` = `False`/`Quiet=False`),
> WebLogic versi/cara deploy belum dijawab IT (blocker §7№4), dan `KPI_DB_PASS`
> produksi belum diisi DBA. Karena itu deploy WAR ke WebLogic, uji LDAP nyata dari
> host produksi, dan backfill `--commit` **belum dapat dieksekusi** — bagian ini
> menjadi gate untuk tahap lanjutan (ditunggu akses infrastruktur).

---

## S1. Ringkasan hasil

| Item | Hasil |
|---|---|
| Build WAR produksi (`-Pprod`) | ✅ `target/kpi.war` 64,298,897 byte |
| Isi WAR (JNDI, kredensial) | ✅ `application-prod.properties` = JNDI `jdbc/kpi`, `ddl-auto=none`, INFO — **tanpa kredensial** di profil prod |
| `weblogic.xml` | ✅ context-root `/kpi`, prefer-application-packages lengkap |
| Boot instance (Oracle lokal, port 8088) | ✅ PID `6788`, health 200 |
| health | ✅ `{db:ok, ldap:fail(UnknownHost local), docs:0}` — LDAP gagal hanya karena belum ada koneksi ke domain korporat (expected di dev) |
| Regresi E2E normal path | ✅ upload → delete roundtrip (doc_id 3), docs=0 akhir (DB bersih) |
| Regresi E2E deny-path | ✅ semua ε exact-parity: 403 ACL, 403 password, 400 non-PDF, 413 dua varian |
| Mesin parity pembanding | ⛔ hybrid (`serve.py`) tidak dijalankan di stage ini — `python3 serve.py` butuh Oracle 10.10.1.187 tidak reachable; hasil parity berdasarkan pengujian deny-message di WAR (verifikasi konsistensi) |

## S2. Build & verifikasi isi WAR (master plan §3.1)

Perintah: `mvn -Pprod package -DskipTests` (profil `prod` = `application-prod.properties`).

Isi `WEB-INF/classes` setelah ekstrak:
- `application-prod.properties`:
  ```
  spring.datasource.jndi-name=${KPI_JNDI_NAME:jdbc/kpi}
  spring.jpa.hibernate.ddl-auto=none
  logging.level.com.badaklng=INFO
  ```
  → **tidak ada** `spring.datasource.username/password` di profil prod (JNDI hanya).
- `application-dev.properties` memuat `spring.datasource.password=${KPI_DB_PASS:password}`
  — nilai default `password` **hanya** untuk dev local, tetap env-overridable, dan tidak
  dipakai di produksi (profil prod & JNDI). Dicatat sebagai ketentuan (bukan cacat).
- `weblogic.xml`: `<context-root>/kpi</context-root>` ✅.

> Catatan: build **dev** dilakukan juga (untuk boot instance lokal), sehingga `kpi.war`
> on-disk terakhir adalah build dev. Build prod dihasilkan lebih dulu dan diverifikasi;
> saat deploy produksi (setelah akses WebLogic), jalankan `-Pprod` sekali lagi sebelum
> upload WAR (langkah standar Stage 4 §3.1).

## S3. Boot & health (Oracle lokal)

Profil `dev` → `jdbc:oracle:thin` ke `localhost/FREEPDB1` (schema PORTAL_KPI).
Heap jar `target/kpi.war`, arg `--spring.profiles.active=dev --server.port=8088`.

```
GET /kpi/api/kpi/health → 200
{"db":{"ok":true,"msg":"OK"},"ldap":{"ok":false,"msg":"TCP connect gagal: UnknownHostException: rldapbtg.badaklng.com"},"docs":0}
```

- `db.ok=true` → koneksi Oracle bekerja (select 1 dari DUAL).
- `ldap.ok=false` karena host LDAP korporat tidak bisa di-resolve dari jaringan dev —
  **bukan** kegagalan aplikasi (perilaku sesuai `probe()`: TCP, tidak menyentuh throttle),
  dan di produksi disuntik via env `KPI_LDAP_SERVERS`.
- `docs:0` → DB bersih (hasil pembersihan Stage 2 + roundtrip Stage 4).

## S4. Regresi E2E — normal path

Dengan session `admin`/`admin123` (PBKDF2 seed valid), target `IT Section`, period 0:

| Modul | Hasil | Detail |
|---|---|---|
| Upload | ✅ 200 | `{"ok":true,"doc_id":3,"action":"UPLOAD"}` |
| Delete | ✅ 200 | `{"ok":true}` |
| docs (setelah upload) | ✅ 1 item | `year=2025` daftar 1 item; target 44 |

Audit lewat session platform admin (`GET /kpi/api/kpi/audit?limit=3`):

```
{"ok":true,"items":[{ "...": "log_id","log_date","action","result","deny_reason",
  "auth_method","actor_user","actor_ip","kpi_year","target_name","period_index",
  "doc_id","doc_name","doc_size","message","user_agent"}]}
```

→ 16 kunci bersejajaran dengan `list_audit()`; riwayat upload/delete OK & DENIED
terekam (lihat S5).

## S5. Regresi E2E — deny-path (parity message exact)

| Case | Status | Body |
|---|---|---|
| ACL deny (`presdir` → IT Section) | 403 | `{"ok":false,"message":"Akun ini tidak punya akses untuk bagian tersebut."}` |
| Password salah | 403 | `{"ok":false,"message":"Username atau password salah"}` |
| File bukan PDF | 400 | `{"ok":false,"message":"File harus berupa PDF"}` |
| File >30 MiB (31,457,280+1 B) | 413 | `{"ok":false,"message":"File melebihi 30 MB"}` |
| File sangat besar (>30 MiB + 2 MB via Content-Length precheck `KpiUploadSizeFilter`) | 413 | `{"ok":false,"message":"Ukuran file tidak valid (maks 30 MB)"}` |

Catatan penting yang terverifikasi ulang: batas ukuran = **30 MiB (30×1024² = 31,457,280 B)**
bukan 30 MB desimal (30,000,000). File 30.5 MB desimal (30,500,000 B) **masih lolos**
karena < 31,457,280 B — perilaku benar & konsisten dengan `serve.py`/kpi-doc-service.

### Audit `result=DENIED` (filter bekerja)

Menggunakan session admin, `audit?result=DENIED&limit=500`:

```
denied total: 22
BAD_PASSWORD: 11 | BAD_USERNAME_FORMAT: 1 | EMPTY_CREDENTIALS: 3 | NO_ACL: 2 | THROTTLED: 4 | UNKNOWN_USER: 1
```

→ `deny_reason` terisi sesuai kode deny path; filter `result` bekerja.

## S6. Status tahapan & blocker

| Blocker §7 | Status di Stage 4 | Tersisa untuk |
|---|---|---|
| №1 `KPI_DB_PASS` produksi | ⛔ DBA belum isi | Stage 4 lanjut / prod deploy |
| №2 Platform `app_*` di Oracle prod | ⛔ belum verifikasi (prod unreachable) | Stage 4 lanjut |
| №4 WebLogic versi & deploy method | ⛔ menunggu IT — menghalangi deploy | Stage 4 lanjut |
| №5 reverse-proxy `/kpi/**` | ⛔ menunggu IT — cutover Stage 5 | Stage 5 |
| №6 rotasi password admin/presdir | 🔶 tool siap (`kpi_hashgen.py`) — seed terverifikasi | Dokter go-live |
| №7 BLOB licensing | ✅ BASICFILE (`THIRD-PARTY-NOTES.md`) | — |

## S7. Catatan & temuan

- **Parity size-limit :** perbedaan MB vs MiB sempat tampak seolah upload 30.5MB
  "lolos" → setelah diukur batas sebenarnya (31,457,280 B = 30 MiB) perilaku 100%
  konsisten. Tidak ada bug.
- **WAR produksi tidak berisi kredensial** (JNDI). Dev default `password` adalah
  env fallback, tidak bocor ke produksi.
- **Backfill `--commit`** tidak dijalankan (membutuhkan KPI_ROOT+DB produksi).
  `tools/kpi_backfill.py --check-paths` aman dijalankan kapan pun — dijadwalkan
  bersama deploy produksi.
- **LDAP** di dev hanya `UnknownHostException` (belum ada DNS korporat) — bukan error
  aplikasi.
- **Reminder**: WAR on-disk terakhir adalah build dev (digunakan untuk boot uji).
  Prod deploy harus rebuild `-Pprod` (lihat S2).

## S8. Komit git

- Perubahan stage ini: file dokumentasi ini; tidak ada perubahan kode aplikasi
  (regresi hanya konfirmasi, semua bug sudah tertutup di Stage 1–2).
- Hash komit: `7cdc0c0` (`stage4: execution report (local Oracle regression, WAR build+verify, parity deny-path)`).

## S9. Tahap lanjut (Gate Stage 5)

Seperti rencana `KPI-STAGE4-PLAN.md` — begitu IT/DBA memberikan akses:
1. deploy WAR `-Pprod` ke WebLogic (keputusan №4),
2. verifikasi `app_parameter` di Oracle prod (№2),
3. uji LDAP nyata dari host produksi,
4. set `KPI_DB_PASS` di DataSource JNDI `jdbc/kpi`,
5. jalankan `kpi_backfill.py --commit` setelah persetujuan DBA.
Kemudian Stage 5 cutover (`/kpi/**` → WAR, pembersihan hybrid).