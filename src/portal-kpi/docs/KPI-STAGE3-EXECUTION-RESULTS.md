# KPI Portal — STAGE 3 · Laporan Eksekusi (Kesiapan Produksi)

> Tanggal: 2026-08-14. Scope: penyelesaian prasyarat ops/deploy di sisi
> konfigurasi & dokumentasi (master plan Step E residual + Step F), penutupan
> blocker §7 yang bisa diputuskan secara lokal, dan penyiapan tool rotasi
> password. Deploy ke WebLogic & verifikasi Oracle produksi ada di Stage 4.

---

## S1. Ringkasan hasil

| Item | Hasil |
|---|---|
| Tool rotasi password | ✅ `tools/kpi_hashgen.py` dibuat & lolos self-test 4/4 |
| Format hash seed DDL | ✅ `admin` & `presdir` di `sql/05_kpi_seed_acl.sql` valid utk `admin123` (hex, bukan base64) |
| Konsistensi seed ACL | ✅ 22 akun, 95 grants (51 VALUES + 44 via INSERT...SELECT) |
| Seed H2 | ✅ `200000$3243aa…$f2dae9…` valid `admin123` |
| Step F (arsip & docs operasional) | ✅ `KPI-RUNBOOK.md`, `KPI-ORACLE-AUDIT.md`, `CHANGELOG-KPI.md` identik dengan hybrid; `CHANGELOG-KPI-PORT.md` baru |
| Keputusan blocker | ✅ `docs/KPI-STAGE3-DECISIONS.md` (living log) + `THIRD-PARTY-NOTES.md` (BLOB BASICFILE) |
| Blocker menunggu pihak eksternal | ⛔ WebLogic versi/cara deploy, reverse-proxy routing, platform `app_*` di prod, nilai `KPI_DB_PASS` |

## S2. `tools/kpi_hashgen.py` (baru)

Generate / verifikasi PBKDF2-HMAC-SHA256 dengan format `iters$salt_hex$hash_hex`
— paritas penuh dengan `serve.py:_hash_password` (`serve.py:85-88`) dan
`KpiAuthService.verifyPasswordHash` (Java). Default iterasi 200000, salt 16B, dklen 32.

Hasil self-test (`python tools/kpi_hashgen.py --self-test`):

```
[OK ] verify('200000$MkOqEOPgHBAW/WCmcFSDDQ==$8trp…') -> False (base64 legacy ditolak)
[OK ] verify('200000$3243aa10e3e01c1016fd60a67054830d$f2dae9…') -> True (seed H2)
[OK ] verify('200000$<salt acak>$0000…0000') -> False (hash salah)
[OK ] generate/verify roundtrip
```

Pemakaian produksi (rotasi password sebelum go-live, §7 №6):
`python tools/kpi_hashgen.py generate` → hash, lalu
`UPDATE KPI_ACL_USER_T SET PASSWORD_HASH='<hash>', UPDATED_BY='<you>', UPDATED_DATE=SYSDATE WHERE USERNAME='admin'`
(dan `presdir`). **Hash produksi tidak boleh di-commit ke repo.**

## S3. Verifikasi hash seed DDL & H2

Dengan tool di atas (dan `hashlib` silang), dikonfirmasi:

| Sumber | Hash | `admin123`? |
|---|---|---|
| `sql/05_kpi_seed_acl.sql` — `admin` | `200000$bed6424268a44086e27284158b06ef1b$f01648ba9420e531f40fde189c270484a4a9bba057b571108840be9f59bae955` | ✅ |
| `sql/05_kpi_seed_acl.sql` — `presdir` | `200000$f308ac15c9c3983232af2187872fbae5$77061aa19817d3cb94d0f580cf07fea1c2e59ff0b736102d8ff25f326f679dc3` | ✅ |
| `db/kpi-h2-schema.sql` — seed | `200000$3243aa10e3e01c1016fd60a67054830d$f2dae92e38e8cb14903be63e74153a0363d8345a33a4cb45f2eddef5da714366` | ✅ |

Catatan: base64 legacy `200000$MkOqEOPgHBAW/WCmcFSDDQ==$…` **tidak** diterima Java
(HexFormat) → seed H2 sudah dikonversi ke hex (Stage 2). DDL seed sudah hex sejak awal.

## S4. Konsistensi seed ACL (SQL statik)

Analisis `sql/05_kpi_seed_acl.sql`:

- 22 akun distinct (`admin` + `presdir` + 20 badge number).
- 73 baris `VALUES` = 22 user + 51 grant ACL (KPI_ACL_TARGET_T) + 1 baris
  `INSERT...SELECT 'admin', 2025, TARGET_NAME` (= 44 grant admin).
- Total grant = 51 + 44 = **95** ✅ (sesuai master plan §1.2).
- Pola seed: akun LDAP `PASSWORD_HASH NULL` (badge = cn LDAP), `admin` AUTH_MODE
  `BOTH` + IS_ADMIN `Y`, `presdir` AUTH_MODE `LOCAL`; `LEGACY_HASH` menyimpan bcrypt
  lama (tidak dibaca runtime).

Tidak ada anomali. DDL siap untuk diterapkan di produksi (Stage 4 / DBA).

## S5. Step F — arsip & dokumentasi operasional

- `portal-kpi/docs/` kini berisi (selain plan/execution results):
  - `KPI-RUNBOOK.md` — disalin dari hybrid, **hash identik** (perbandingan dilakukan).
  - `KPI-ORACLE-AUDIT.md` — disalin dari hybrid, **hash identik**.
  - `CHANGELOG-KPI.md` — disalin dari hybrid, **hash identik**.
  - `CHANGELOG-KPI-PORT.md` — baru, riwayat porting (Stage 1→3).
- `kpi-portallama/` — arsip read-only (README penanda sudah ada; `.gitignore` memuatnya).

## S6. Keputusan blocker (detail lengkap di `KPI-STAGE3-DECISIONS.md`)

| No | Item | Status Stage 3 | Tindak lanjut |
|---|---|---|---|
| 1 | `KPI_DB_PASS` | 🔶 diset via JNDI prod | DBA set DataSource `jdbc/kpi` |
| 2 | Platform `app_*` di Oracle prod | ⛔ menunggu DBA | cek `app_parameter` count saat Stage 4 |
| 3 | `kpi-admin.html` (audit UI) | 🔶 skip sementara | audit tetap via API; UI opsional |
| 4 | Versi WebLogic & deploy | ⛔ menunggu IT | gating Stage 4 |
| 5 | Reverse-proxy `/kpi/**` | ⛔ menunggu IT | cutover Stage 5 (rule lama disalin utk rollback) |
| 6 | Rotasi password admin/presdir | 🔶 tool siap | eksekusi sebelum go-live |
| 7 | BLOB BASICFILE vs SECUREFILE | ✅ **BASICFILE** | lihat `THIRD-PARTY-NOTES.md` |
| 8 | Throttle per-proses | ✅ diterima | catatan runbook |
| 9 | KPI_PERIODS 2026 vs 2025 | ✅ via `kpi.year` | default 2025 |
| 10 | Cache 30s in-process | ✅ non-issue | — |

## S7. Gate keluar Stage 3 → Stage 4

Selesai ✅:
- [x] Tool rotasi password & verifikasi hash (semua seed valid).
- [x] Step F lengkap (docs operasional + changelog port).
- [x] Keputusan BLOB & rekap blocker terdokumentasi.

Tetap terbuka (di-track di Decisions Log, tidak menghambat Stage 4 karena asumsi
eksplisit ada): WebLogic deploy method, proxy routing, platform `app_*`, `KPI_DB_PASS`.
Hanya rotasi password yang **wajib** tuntas sebelum go-live (bukan syarat Stage 4).

## S8. Catatan & temuan

- Selama verifikasi sempat muncul hash DDL `bed642…` gagal diverifikasi `admin123` —
  penyebabnya artefak PowerShell (`$bed6…` diinterpretasikan sebagai variabel saat
  argumen command line). Diverifikasi ulang via script/Python murni → **hash benar**.
- `tools/kpi_hashgen.py` sengaja tidak menyimpan password (input via prompt/`--password`).
- DDL produksi TIDAK diterapkan di stage ini (butuh akses/izin DBA) — ini satu-satunya
  item Step E yang tersisa, dijadwalkan ke Stage 4.

## S9. Komit git

- Perubahan stage ini: `tools/kpi_hashgen.py`, `docs/CHANGELOG-KPI-PORT.md`,
  `docs/KPI-STAGE3-DECISIONS.md`, `docs/THIRD-PARTY-NOTES.md`, plus file plan
  `KPI-STAGE3/4/5-PLAN.md` (dari sesi sebelumnya).
- Hash komit: `07eb2f3` (`stage3: production readiness — hashgen tool, decisions log, BLOB decision, docs`).
