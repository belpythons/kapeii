# KPI Portal — STAGE 5 · Cutover & Pembersihan Hybrid (Perencanaan)

> Status: **PLANNING** (belum dieksekusi). Fase ini = master plan **Step H** — eksekusi
> hanya boleh dimulai **setelah Stage 4 parity hijau** dan persetujuan pemilik layanan.
> Tujuan: mematikan KPI pada `portal-hybrid-v3` tanpa menyentuh layanan lain (safehours,
> CMS, dll.), pindahkan routing `/kpi/**` ke WAR baru, dan rapikan kedua repositori.

---

## 1. Tujuan

- `/kpi/**` disajikan sepenuhnya oleh aplikasi `kpi` (WAR), bukan hybrid.
- Kode KPI di hybrid dihapus/matikan; `kpi_db.py`/`kpi_ldap.py` diarsipkan.
- Tidak ada `import kpi_db`/`kpi_ldap` di serve.py yang tersisa; layanan lain tidak
  terpengaruh.
- Kedua repo punya git history bersih + README update; runbook/audit refleksikan
  kondisi baru.

## 2. Prasyarat

- [x] Stage 4 copy: parity hijau, E2E produksi lolos, backfill data selesai.
- [x] Keputusan §7№4 (WebLogic) & §7№5 (proxy) sudah punya nilai konkret.
- [ ] Jam maintenance disepakati (cutover mengubah routing → downtime singkat).
- [ ] Akses: proxy config, WebLogic, git hybrid + portal-kpi.

## 3. Item kerja & detail eksekusi

### 3.1 Routing cutover

- [ ] Update rule proxy `portal.badaklng.home`:
      - `/kpi/**` → WAR baru (WebLogic `kpi`, context `/kpi`);
      - map ulang `/kpi/2025/...` file statis ke `KPI_ROOT` (tetap di-serve WAR, bukan
        hybrid).
      Verifikasi: `GET https://portal….home/kpi/api/kpi/health` → 200 dari WAR;
      `GET /kpi/2025/index.html` → 200 (tampilkan `KPI_API_BASE` baru).
- [ ] Simpan file konfigurasi proxy + jalur rollback (salin rule lama) di docs runbook.
- [ ] Protect: jika transisi gagal dalam 15 menit (health tidak 200 / docs salah) →
      **rollback** ke rule lama (hybrid masih hidup).

### 3.2 Pembersihan kode hybrid (`portal-hybrid-v3`)

- [ ] `serve.py`:
      - hapus `import kpi_db` (line 25) & `import kpi_ldap` (line 26);
      - hapus konstanta KPI (661–681) + `_parse_multipart` (684–709) bila tak dipakai
        lain; hapus branch `/api/kpi/*` di `do_GET` (docs/file/targets/audit/health) dan
        `do_POST` (upload/delete + alias `upload_process.php`); hapus `_kpi_*` helpers
        (1139–1500) dan mapping KPI_ROOT di `translate_path`.
      - pastikan **tidak ada referensi `_kpi_` / `kpi_db` / `kpi_ldap`** tersisa
        (`rg -n "kpi_" serve.py` → kosong untuk KPI).
- [ ] Hapus file modul KPI: `kpi_db.py`, `kpi_ldap.py`, `sql/`, `tools/kpi_backfill.py`
      (atau tandai `moved → portal-kpi/tools|sql` via `.gitignore` + README).
- [ ] Jangan menyentuh layanan lain (safehours, CMS, dll.) — diff hanya menampilkan
      penghapusan KPI. Unit sanity: `python -m py_compile serve.py` OK; health hybrid
      (non-KPI endpoint) 200.

### 3.3 Commit terpisah & update repo

- [ ] `portal-hybrid-v3`: commit `remove kpi portal from hybrid (moved to portal-kpi)`;
      update README (hilangkan referensi KPI, sisakan catatan migrasi).
- [ ] `portal-kpi`: commit final stage opsional (tambah `docs/KPI-STAGE*-PLAN.md`,
      `KPI-STAGE3-DECISIONS.md`, parity log, dsb. — kalau belum dilakukan Stage 3/4).
- [ ] Update `docs/KPI-RUNBOOK.md`: panduan run/ops WAR, env, backup, pemulihan.

### 3.4 Post-cutover monitoring (jendela 1–2 minggu)

- [ ] Pantau harian: `GET /kpi/api/kpi/health` (db/ldap/docs), audit trail upload/delete,
      error log WAR (INFO di prod), uptime.
- [ ] Bandingkan ukuran `KPI_DOC_T` vs hybrid lama secara manual sekali di awal window.
- [ ] Log sprint: isu yang muncul + penanganannya ke `CHANGELOG-KPI-PORT.md`.
- [ ] Konfirmasi tak ada request `/kpi` masuk ke hybrid setelah cutover (proxy access log);
      bila masih ada → hapus aturan lama sepenuhnya.

### 3.5 Pemusnahan / arsip hybrid data

- [ ] Setelah window monitoring bersih & berjalan ≥2 minggu (atau sesuai SLA tim):
      - tandai repo hybrid non-aktif utk KPI; backup `kpi_db.py`/`kpi_ldap.py`/`sql/` ke
        `kpi-portallama` atau cabang arsip;
      - tutup akses proxy rule KPI lama.
- [ ] Titik akhir: hybrid tidak lagi menangani permintaan KPI apa pun; seluruh permintaan
      lewat WAR.

## 4. Kriteria penerimaan

Checklist §8 disentuh ulang:

- [ ] `portal-kpi` WAR buildable & tidak import hybrid (runtime check EOF).
- [ ] Semua `/api/kpi/*` JSON/status identik hybrid (Stage-4 log parity tetap hijau
      setelah cutover = regression drift).
- [ ] Frontend `/kpi/2025/` render, upload/download/delete dengan LDAP/ACL produksi.
- [ ] Hybrid berhenti menyajikan KPI tapi layanan lain (safehours, CMS) normal
      (sanity test).
- [ ] Dokumen operasional (runbook/audit/changelog) di `portal-kpi/docs/`.
- [ ] Git history tiap repo rapi (baseline + commit fitur terpisah).

## 5. Risiko & pendekatan

- **Downtime** minimal (proxy swap); rollback cepat dengan aturan lama yang disalin
  (§3.1). Backfill ID tidak diulang (guard Stage 4).
- **Nama/host prod bila berbeda dari `portal-kpi/kpi/2025`** (path `KPI_ROOT` di env) —
  pastikan konten sinkron sebelum proxy swap; pengembalian file lama tetap mungkin
  (mirror di `kpi/2025` masih dicek).
- **Multi-instance WebLogic / throttle** (master plan §7№8) — dicatat di runbook;
  tidak shared antar instance = paritas hybrid, diterima.
- **Triple-check** sebelum menghapus kode di hybrid: backup branch / commit terpisah
  sehingga `git revert` selalu memungkinkan.

## 6. Definition of done

- [ ] Proxy `/kpi/**` → WAR baru; rule hybrid dihapus; health 200 + index render.
- [ ] serve.py bersih dari `kpi_*`; `kpi_db.py`/`kpi_ldap.py`/`sql/` diarsipkan (repo
      hybrid commit `remove kpi`).
- [ ] Layanan lain hybrid normal (sanity pass).
- [ ] Monitoring window berjalan tanpa regresi; runbook update.
- [ ] Artikel operasional lengkap di `portal-kpi/docs/`; git log bersih kedua repositori.
- [ ] Master plan Step H → ✅; §8 seluruh baris checklist selesai; stage close-out
      dilaporkan di `KPI-STAGE1-EXECUTION-RESULTS.md`.