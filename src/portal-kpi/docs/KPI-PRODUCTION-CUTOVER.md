# KPI Portal — Eksekusi Rilis Produksi & Cutover

> Panduan langkah-demi-langkah untuk menyelesaikan **Stage 4 (Deployment Produksi &
> Verifikasi)** dan **Stage 5 (Cutover & Decommissioning)** proyek `kpi-portal`
> (Spring Boot migration, context-root `/kpi`).
>
> Artefak terkait: `KPI-STAGE3-DECISIONS.md`, `KPI-STAGE4-EXECUTION-RESULTS.md`,
> `KPI-STAGE5-EXECUTION-RESULTS.md`, `sql/`, `tools/`, `src/main/webapp/WEB-INF/weblogic.xml`.
>
> Format: copy-paste ready untuk System Administrator / DBA / DevOps.

---

## 0. Ringkasan & Alur Tingkat Tinggi

```
┌─────────────────────────────────────────────────────────────────────────────┐
│ 1. PREP (DBA/IT)                                                             │
│    • Verifikasi skema platform app_* (query §2.1)                            │
│    • Eksekusi DDL KPI 01→05 (§2.2)                                           │
│    • Isi JNDI DataSource jdbc/kpi + KPI_DB_PASS (§2.3)                       │
│    • Rotasi password admin/presdir (§3)                                      │
├─────────────────────────────────────────────────────────────────────────────┤
│ 2. DEPLOY (IT/DevOps)                                                        │
│    • Deploy target/kpi.war (build -Pprod) ke WebLogic §1.1                   │
│    • Konfigurasi reverse-proxy /kpi/** §1.2                                  │
│    • Uji konektivitas LDAP §1.3                                              │
├─────────────────────────────────────────────────────────────────────────────┤
│ 3. DATA (Ops/DevOps)                                                         │
│    • Backfill 141 PDF: kpi_backfill.py --commit §2.4                         │
├─────────────────────────────────────────────────────────────────────────────┤
│ 4. VERIFY (semua)                                                            │
│    • Smoke test otomatis + parity §4                                         │
│    • Verifikasi audit log KPI_AUDIT_LOG_T §4.6                               │
├─────────────────────────────────────────────────────────────────────────────┤
│ 5. CUTOVER (IT)                                                              │
│    • Nonaktifkan endpoint KPI di serve.py lama §5.1                          │
│    • Swap reverse-proxy (rule lama disalin utk rollback) §5.2                │
│    • Pembersihan legacy jika go-live sukses §5.3                             │
├─────────────────────────────────────────────────────────────────────────────┤
│ 6. ROLLBACK (darurat) §5.4                                                   │
└─────────────────────────────────────────────────────────────────────────────┘
```

**Asumsi lingkungan (dari Stage 3/4):**
- WAR produksi: `target/kpi.war` (build `mvn -Pprod package`, ukuran ±64,3 MB).
- Context-root `/kpi`; statis `/kpi/2025/**` → `file:${kpi.root}/` (resource handler);
  API `/kpi/api/kpi/*`.
- Database Oracle prod: `10.10.1.187:1521` (nama service/profil DBA).
- JNDI DataSource: `jdbc/kpi` (dari `application-prod.properties`, tanpa credential
  di WAR).
- LDAP: `rldapbtg.badaklng.com:389`, base `o=users` / `o=jkt`, bind `cn={uid},{base}`.
- `KPI_ROOT` produksi (mirror statis): sesuai nilai DBA/IT (default di `application.properties`:
  `/home/it-project/kpi-portal/kpi/2025`).

> ⚠️ **Sebelum mulai**: catat bahwa target Oracle produksi (`10.10.1.187`) dan LDAP
> tidak reachable dari mesin dev (Stage 4). Semua langkah produksi di bawah harus
> dijalankan **dari host/jaringan produksi**.

---

## 1. Deployment WebLogic & Reverse-Proxy (Koordinasi Tim IT)

### 1.1 Panduan Deploy WAR ke WebLogic

#### Opsi A — WebLogic Admin Console (GUI)

1. Login Admin Console: `http://<wl-host>:<wl-admin-port>/console` (role `Administrator`).
2. **Deployments** → **Install**.
3. Pilih WAR: upload `target/kpi.war` (atau beri path langsung di shared disk jika
   WebLogic menggunakan domain non-admin-server, mis. `/u01/app/oracle/domains/base_domain/apps/kpi.war`).
4. **Next** → pilih **Install this deployment as an application** → **Next**.
5. Target: pilih **managed server / cluster** yang melayani `portal.badaklng.home`.
6. Set application name `kpi` dan **Context Root `/kpi`** (jika diminta; `weblogic.xml`
   sudah berisi `<context-root>/kpi</context-root>`, jadi konsol biasanya memakai itu).
7. **Finish** → **Activate Changes** → **Start** → `Servicing all requests`.

#### Opsi B — WLST (scriptable, disarankan untuk repeatability)

Script siap pakai: `scripts/prod/deploy_kpi.wlst` (lihat §1.1.1). Jalankan:

```bash
cd /u01/app/oracle/oracle_common/common/bin
./wlst.sh /path/to/scripts/prod/deploy_kpi.wlst
```

#### Opsi C — CLI `weblogic.Deployer` (tanpa WLST)

```bash
export WL_HOME=/u01/app/oracle/wlserver
CLASSPATH=$WL_HOME/server/lib/weblogic.jar java weblogic.Deployer \
  -adminurl t3://<wl-host>:<wl-admin-port> \
  -username <admin> -password <pass> \
  -name kpi \
  -deploy /u01/app/oracle/domains/base_domain/apps/kpi.war \
  -targets <ManagedServerName> \
  -stage
```

> Context-root dibaca dari `weblogic.xml` (`/kpi`). Jika deploy tidak menempatkan
> context-root, set secara eksplisit:
> `-contextpath /kpi`.

#### 1.1.1 `scripts/prod/deploy_kpi.wlst`

Isi file (sesuaikan `ADMIN_URL`, kredensial, target):

```python
# deploy_kpi.wlst — deploy WAR KPI Portal ke WebLogic
# Usage: wlst.sh deploy_kpi.wlst
import os

ADMIN_URL   = os.environ.get('WL_ADMIN_URL', 't3://wl-admin:7001')
WL_USER     = os.environ.get('WL_USER', 'weblogic')
WL_PASS     = os.environ.get('WL_PASS', '')
WAR_PATH    = os.environ.get('KPI_WAR', '/u01/app/oracle/domains/base_domain/apps/kpi.war')
APP_NAME    = 'kpi'
TARGET      = os.environ.get('WL_TARGET', 'AdminServer')   # atau nama managed server
CONTEXT     = '/kpi'

connect(WL_USER, WL_PASS, ADMIN_URL)

# Ganti deployment lama bila ada (idempotent)
try:
    undeploy(appName=APP_NAME, targets=TARGET)
except Exception:
    pass

deploy(appName=APP_NAME, path=WAR_PATH, targets=TARGET,
       upload='true', stageMode='stage')

# Set context-root (fallback; weblogic.xml sudah set /kpi)
cd('/AppDeployments/' + APP_NAME)
cmo.setContextRoot(CONTEXT)

start(APP_NAME, targets=TARGET, block='true')
disconnect()
exit()
```

### 1.2 Konfigurasi Reverse-Proxy `/kpi/**`

Prinsip: `portal.badaklng.home/kpi/**` → WebLogic baru. **Salin rule lama dulu**
untuk rollback cepat.

#### Apache HTTPD — `mod_proxy` + `mod_proxy_http`

```apache
# /etc/httpd/conf.d/kpi.conf
# BACKUP rule lama sebelum cutover:
#   cp /etc/httpd/conf.d/kpi.conf /etc/httpd/conf.d/kpi.conf.bak.<tanggal>

# Arahkan seluruh /kpi ke WebLogic baru (context-root /kpi)
ProxyPass        /kpi  http://<weblogic-host>:<wl-http-port>/kpi  retry=0
ProxyPassReverse /kpi  http://<weblogic-host>:<wl-http-port>/kpi

# Jika WebLogic dipasang di belakang HTTPS, tambahkan:
#   ProxyPreserveHost On
#   RequestHeader set X-Forwarded-Proto "https"
```

Uji & reload:

```bash
httpd -t && systemctl reload httpd
```

#### Apache HTTPD — plugin `mod_wl` (WebLogic Plugin, jika tersedia)

```apache
LoadModule weblogic_module modules/mod_wl.so
<Location /kpi>
    SetHandler weblogic-handler
    WebLogicHost <weblogic-host>
    WebLogicPort <wl-http-port>
    WLProxySSLPassThrough Off
</Location>
```

#### Nginx

```nginx
# /etc/nginx/conf.d/kpi.conf
location /kpi/ {
    proxy_pass http://<weblogic-host>:<wl-http-port>/kpi/;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_read_timeout 120s;
}
```

Uji & reload:

```bash
nginx -t && systemctl reload nginx
```

> Catatan: `kpi-portal.js` memakai `KPI_API_BASE` (context-aware) sehingga rute
> `/kpi/api/kpi/*` dan asset `/kpi/2025/**` otomatis benar di belakang proxy —
> tidak perlu rewrite tambahan.

#### F5 BIG-IP (LTM)

- Buat **pool** `kpi-wl-pool` (member = WebLogic node `ip:port`), monitor HTTP `GET /kpi/api/kpi/health`.
- Virtual Server dengan `Destination: portal.badaklng.home:443`, SSL profile, dan **iRule**:

```tcl
when HTTP_REQUEST {
    if { [string tolower [HTTP::uri]] starts_with "/kpi" } {
        pool kpi-wl-pool
    }
}
```

### 1.3 Konektivitas LDAP dari Host Produksi

Target: `rldapbtg.badaklng.com:389` (LDAPv3, simple bind).

#### a) Tes TCP (nc / bash)

```bash
# netcat
nc -zv -w 5 rldapbtg.badaklng.com 389 && echo "TCP OK"
# atau bash /dev/tcp
timeout 5 bash -c 'echo > /dev/tcp/rldapbtg.badaklng.com/389' && echo "TCP OK"
```

#### b) Tes bind dengan `ldapsearch` (OpenLDAP clients)

```bash
ldapsearch -x -H ldap://rldapbtg.badaklng.com:389 \
  -D "cn=<badge>,o=users" -w '<PASSWORD_BADGE>' \
  -b "o=users" -s base "(objectClass=*)" 1>&2 \
  && echo "LDAP BIND OK"
```

> Ganti `<badge>` dan `<PASSWORD_BADGE>` dengan akun directory sungguhan milik tim IT.

#### c) Tes bind dengan `openssl s_client` (bila LDAPS/STARTTLS)

```bash
# LDAPS (636) bila diaktifkan
openssl s_client -connect rldapbtg.badaklng.com:636 -showcerts </dev/null 2>/dev/null | head -20
# atau STARTTLS di 389
openssl s_client -starttls ldap -connect rldapbtg.badaklng.com:389 </dev/null 2>/dev/null | head -20
```

#### d) Script `scripts/prod/check_ldap.sh`

```bash
#!/usr/bin/env bash
# check_ldap.sh — uji TCP + bind LDAP untuk KPI Portal
set -u
HOST="${1:-rldapbtg.badaklng.com}"
PORT="${2:-389}"
echo "== TCP $HOST:$PORT =="
timeout 5 bash -c "echo > /dev/tcp/$HOST/$PORT" 2>/dev/null \
  && echo "TCP OK" || { echo "TCP GAGAL"; exit 1; }

if command -v ldapsearch >/dev/null; then
  echo "== BIND (ldapsearch, base o=users, -s base) =="
  ldapsearch -x -H "ldap://$HOST:$PORT" \
    -D "$LDAP_BIND_DN" -w "$LDAP_BIND_PW" \
    -b "o=users" -s base "(objectClass=*)" >/dev/null 2>&1 \
    && echo "LDAP BIND OK" || { echo "LDAP BIND GAGAL"; exit 2; }
else
  echo "(ldapsearch tidak terpasang; hanya tes TCP yang dijalankan)"
fi
echo "OK"
```

Jalankan:

```bash
LDAP_BIND_DN='cn=<badge>,o=users' LDAP_BIND_PW='<pass>' \
  bash scripts/prod/check_ldap.sh rldapbtg.badaklng.com 389
```

#### e) Verifikasi melalui aplikasi

Setelah deploy, `GET /kpi/api/kpi/health` harus menunjukkan `ldap.ok=true` (ini
melakukan bind nyata via `KpiLdapService.probe()`).

---

## 2. Eksekusi Database & Migrasi PDF (Koordinasi DBA)

### 2.1 Verifikasi Skema Platform `app_*`

Tujuan: cek apakah tabel platform (untuk shell login + actuator SYSADM) sudah ada
di schema produksi. Jika kosong, KPI publik tetap berjalan (fail-open), tetapi shell
login platform tidak.

```sql
-- Jalankan sebagai schema/akun yang dipakai WAR (atau yang punya akses SELECT)
SET PAGESIZE 100
SELECT table_name FROM all_tables
 WHERE owner = USER
   AND table_name IN ('APP_PARAMETER','APP_USER','APP_CAT','APP_MENU',
                      'APP_PAGE','APP_ROLE','APP_GROUP_USER')
 ORDER BY table_name;

-- Hitung baris (opsional)
SELECT 'app_parameter' AS t, count(*) AS n FROM app_parameter
UNION ALL
SELECT 'app_user',       count(*) FROM app_user;
```

Kriteria:
- Jika daftar di atas **lengkap dan `app_user` punya baris** → platform shell tersedia.
- Jika **kosong** → putuskan: (a) seed platform (dari `src/main/resources/db/seed-data.sql`,
  sesuaikan), atau (b) dokumentasikan bahwa shell login tidak dipakai dan KPI
  berjalan sebagai API publik (opsi default, lihat `KPI-STAGE3-DECISIONS.md` §2).

### 2.2 Panduan Eksekusi DDL KPI (Urutan & Rollback)

> Setiap skrip 01–05 **belum pernah dijalankan** terhadap database mana pun — review
> setiap file sebelum dieksekusi. Rincian per file di `sql/00_README.md`.

**Urutan (wajib):**

```bash
# Dari direktori sql/ proyek, dengan SQLcl / SQL*Plus:
sqlplus -S "<schema>/<password>@//10.10.1.187:1521/<service>" @01_kpi_sequences.sql
sqlplus -S "<schema>/<password>@//10.10.1.187:1521/<service>" @02_kpi_tables.sql
sqlplus -S "<schema>/<password>@//10.10.1.187:1521/<service>" @03_kpi_constraints_indexes.sql
sqlplus -S "<schema>/<password>@//10.10.1.187:1521/<service>" @04_kpi_seed_target.sql
sqlplus -S "<schema>/<password>@//10.10.1.187:1521/<service>" @05_kpi_seed_acl.sql
```

Atau sekali jalan dengan heredoc SQLcl (`.sql` mode):

```bash
sql -S "<schema>/<password>@//10.10.1.187:1521/<service>" <<'EOF'
@01_kpi_sequences.sql
@02_kpi_tables.sql
@03_kpi_constraints_indexes.sql
@04_kpi_seed_target.sql
@05_kpi_seed_acl.sql
commit;
EOF
```

**Yang dihasilkan:**
| Skrip | Output |
|---|---|
| `01_kpi_sequences.sql` | `SEQ_KPI_DOC`, `SEQ_KPI_DOC_HISTORY`, `SEQ_KPI_AUDIT_LOG` |
| `02_kpi_tables.sql` | 6 tabel `KPI_*` (tanpa constraint) |
| `03_kpi_constraints_indexes.sql` | PK, CHECK, UNIQUE slot, FK, index |
| `04_kpi_seed_target.sql` | 44 `KPI_TARGET_T` untuk `KPI_YEAR=2025` |
| `05_kpi_seed_acl.sql` | 22 `KPI_ACL_USER_T` + 95 grant `KPI_ACL_TARGET_T` |
| `06_kpi_grants.sql` | (opsional) grant ke user aplikasi terpisah |
| `99_kpi_drop_all.sql` | **rollback total** — idempotent, aman diulang |

**Verifikasi setelah DDL:**

```sql
SELECT table_name FROM user_tables WHERE table_name LIKE 'KPI%' ORDER BY 1;
SELECT count(*) FROM kpi_target_t;
SELECT count(*) FROM kpi_acl_user_t;
SELECT count(*) FROM kpi_acl_target_t;
SELECT last_number FROM user_sequences WHERE sequence_name='SEQ_KPI_DOC';
```

**Rollback:** jalankan `99_kpi_drop_all.sql` — menghapus semua objek `KPI_*`
(aman diulang, idempotent).

> ⚠️ `05_kpi_seed_acl.sql` menyimpan hash **admin123** untuk `admin`/`presdir` — ini
> **hanya untuk dev**. Rotasi wajib (§3) sebelum go-live.

### 2.3 Konfigurasi JNDI DataSource WebLogic (`jdbc/kpi`)

`application-prod.properties` hanya berisi `spring.datasource.jndi-name=${KPI_JNDI_NAME:jdbc/kpi}` —
kredensial **tidak** ada di WAR. DBA/IT harus membuat DataSource JNDI di WebLogic:

1. Admin Console → **Services → Data Sources** → **New** → **Generic Data Source**.
2. **Name**: `kpi`; **JNDI Name**: `jdbc/kpi`.
3. **Database Type**: Oracle; **Driver**: `Oracle's Driver (Thin) for Service Connections`
   (atau driver WebLogic default).
4. Connection properties:
   - `Driver Class`: `oracle.jdbc.OracleDriver`
   - `URL`: `jdbc:oracle:thin:@//10.10.1.187:1521/<service>`
   - **User**: `<db_user>`; **Password**: `<KPI_DB_PASS>` ← **isi di sini**
   - (JNDI ini yang menjawab blocker `KPI_DB_PASS`; nilai dipegang DBA, tidak
     disimpan di repo).
5. Target: pilih managed server/cluster yang sama dengan deploy WAR.
6. **Test Configuration** → harus sukses.
7. Simpan & **Activate**.

Opsional via WLST:

```python
# create_ds_kpi.wlst (contoh)
connect(WL_USER, WL_PASS, ADMIN_URL)
edit()
startEdit()
cd('/JDBCSystemResources')
create('kpiDs', 'JDBCSystemResource')
cd('kpiDs/JDBCDataSource/kpiDs/JDBCDriverParams/kpiDs')
cmo.setUrl('jdbc:oracle:thin:@//10.10.1.187:1521/<service>')
cmo.setDriverName('oracle.jdbc.OracleDriver')
cmo.setPassword('KPI_DB_PASS_PLACEHOLDER')
cmo.setUser('<db_user>')
cd('kpiDs/JDBCDataSource/kpiDs/JDBCDataSourceParams/kpiDs')
cmo.setJNDIName('jdbc/kpi')
save(); activate(); disconnect()
```

> Kredensial produksi tidak boleh dicantumkan di file repo ini. Ganti placeholder
> `KPI_DB_PASS_PLACEHOLDER` saat eksekusi.

### 2.4 Migrasi Data (Backfill 141 PDF)

Tool: `tools/kpi_backfill.py` (port parity `kpi_db.py`). Alur aman: **dry-run dulu,
lalu commit**.

```bash
# 0) Self-check (tanpa DB)
python3 tools/kpi_hashgen.py --self-test

# 1) Parsing + cek keberadaan file, TANPA menyentuh DB
python3 tools/kpi_backfill.py --check-paths

# 2) Dry-run penuh (default aman, tanpa --commit): cetak kandidat & masalah
python3 tools/kpi_backfill.py

# 3) Jika ada MISSING/INVALID_PDF: tinjau daftarnya; lanjut hanya bila yakin
#    python3 tools/kpi_backfill.py --allow-missing --check-paths

# 4) Commit sungguhan (menulis ke KPI_DOC_T)
python3 tools/kpi_backfill.py --commit

# 5) Komit dengan batas/opsi lain bila diperlukan
python3 tools/kpi_backfill.py --commit --max-total-mb 2048
python3 tools/kpi_backfill.py --commit --target "IT Section"   # per-target
python3 tools/kpi_backfill.py --commit --force                 # re-migrasi slot terisi
```

**Env yang wajib diset:** `KPI_ROOT` (mirror statis produksi) dan koneksi DB
(`KPI_DB_*` sesuai `application.properties`), mis.:

```bash
export KPI_ROOT=/home/it-project/kpi-portal/kpi/2025
export KPI_DB_HOST=10.10.1.187
export KPI_DB_PORT=1521
export KPI_DB_SERVICE=<service>
export KPI_DB_USER=<db_user>
export KPI_DB_PASS=<KPI_DB_PASS>
```

**Verifikasi setelah backfill:**

```sql
SELECT count(*) AS total_docs FROM kpi_doc_t WHERE status='A';
SELECT count(*) AS deleted     FROM kpi_doc_t WHERE status='D';
SELECT count(*) AS audit_rows  FROM kpi_audit_log_t;
```

---

## 3. Keamanan & Rotasi Kata Sandi

### 3.1 Generate Hash PBKDF2 baru (admin & presdir)

Gunakan `tools/kpi_hashgen.py` (format `iters$salt_HEX$hash_HEX`, PBKDF2-HMAC-SHA256
200k iterasi). **Password dimasukkan via prompt** agar tidak masuk shell history.

```bash
cd /path/to/kpi-portal/tools

# Hash baru untuk admin
python3 kpi_hashgen.py generate --iterations 200000
# -> ketik password baru saat prompt; catat output hash

# Hash baru untuk presdir
python3 kpi_hashgen.py generate --iterations 200000
# -> catat output hash kedua
```

Opsional: gunakan password acak sekali pakai:

```bash
python3 kpi_hashgen.py generate --password "$(openssl rand -base64 24)"
```

> Simpan hash hanya di tempat aman (password manager / catatan DBA). Jangan commit
> plaintext.

### 3.2 UPDATE `KPI_ACL_USER_T` (produksi, sebelum go-live)

Ganti `<NEW_HASH_ADMIN>` dan `<NEW_HASH_PRESDIR>` dengan output dari §3.1.

```sql
-- Rotasi password account lokal admin (break-glass)
UPDATE KPI_ACL_USER_T
   SET PASSWORD_HASH = '<NEW_HASH_ADMIN>',
       UPDATED_BY    = '<operator>',
       UPDATED_DATE  = SYSDATE
 WHERE USERNAME = 'admin';

-- Rotasi password account presdir (LOCAL until directory confirmed, lihat STAGE3 §1)
UPDATE KPI_ACL_USER_T
   SET PASSWORD_HASH = '<NEW_HASH_PRESDIR>',
       UPDATED_BY    = '<operator>',
       UPDATED_DATE  = SYSDATE
 WHERE USERNAME = 'presdir';

COMMIT;
```

**Verifikasi hash valid** (harus `OK`):

```bash
python3 kpi_hashgen.py verify "<NEW_HASH_ADMIN>"   '<PASSWORD_BARU_ADMIN>'
python3 kpi_hashgen.py verify "<NEW_HASH_PRESDIR>" '<PASSWORD_BARU_PRESDIR>'
```

---

## 4. Automated Smoke Test & Parity Verification

### 4.1 Skrip siap pakai

- **Bash (host produksi/Linux):** `scripts/prod/smoke_test.sh`
- **PowerShell (ops Windows):** `scripts/prod/smoke_test.ps1`

Keduanya menjalankan urutan berikut terhadap instance yang sedang berjalan:

| # | Uji | Harapan |
|---|---|---|
| 1 | `GET /kpi/api/kpi/health` | 200, `db.ok=true` **dan** `ldap.ok=true`, `docs>=0` |
| 2 | `GET /kpi/` | 302 → `/kpi/2025/index.html` (atau 200 grid setelah redirect) |
| 3 | Asset statis `/kpi/2025/index.html` | 200, HTML berisi `Key Performance Indicator` |
| 4 | Upload PDF valid (akun ber-ACL) | 200 `{"ok":true,"doc_id":N,"action":"UPLOAD"}` |
| 5 | Docs menampilkan dokumen | 200, item baru muncul (retry ≤35 s utk cache TTL) |
| 6 | Download `GET /kpi/api/kpi/file?id=N&dl=0` | 200, `application/pdf`, body tidak kosong |
| 7 | Delete doc `POST /kpi/api/kpi/delete` | 200 `{"ok":true}` |
| 8 | Deny — akun tanpa ACL | 403 `Akun ini tidak punya akses untuk bagian tersebut.` |
| 9 | Deny — file >30 MiB (31,457,280+1 B) | 413 `File melebihi 30 MB` |
| 10 | Deny — file non-PDF | 400 `File harus berupa PDF` |
| 11 | Delete doc tak dikenal | 404 `Dokumen tidak ditemukan` |

> Ingat: batas ukuran = **30 MiB** (31,457,280 B), bukan 30 MB desimal. File
> 30,5 MB desimal masih lolos (parity serve.py, terverifikasi Stage 4).

### 4.2 `scripts/prod/smoke_test.sh`

```bash
#!/usr/bin/env bash
# smoke_test.sh — smoke test + parity untuk KPI Portal (produksi)
# Dependensi: curl, dd, tr
set -uo pipefail

BASE_URL="${KPI_BASE_URL:-https://portal.badaklng.home/kpi}"
UPLOAD_USER="${KPI_SMOKE_USER:-admin}"
UPLOAD_PASS="${KPI_SMOKE_PASS:-}"
ACL_TARGET="${KPI_SMOKE_TARGET:-IT Section}"     # target yang DIMILIKI UPLOAD_USER
DENY_TARGET="${KPI_DENY_TARGET:-DIRECTORATE}"     # target yang TIDAK dimiliki oleh akun deny
DENY_USER="${KPI_DENY_USER:-presdir}"
DENY_PASS="${KPI_DENY_PASS:-}"
WORKDIR="$(mktemp -d)"
PASS=0; FAIL=0
TMP_PDF="$WORKDIR/smoke.pdf"

ok()   { echo "  [OK] $1"; PASS=$((PASS+1)); }
bad()  { echo "  [FAIL] $1"; FAIL=$((FAIL+1)); }
json() { python3 -c "import sys,json;d=json.load(sys.stdin);print(d)" 2>/dev/null || cat; }

check_health() {
  echo "== 1. health =="
  local j; j=$(curl -sS --max-time 15 "$BASE_URL/api/kpi/health")
  echo "$j" | head -c 300; echo
  echo "$j" | python3 -c "
import sys,json
d=json.load(sys.stdin)
db=d.get('db',{}); ld=d.get('ldap',{})
assert db.get('ok') is True, 'db.ok != true'
assert ld.get('ok') is True, 'ldap.ok != true'
print('HEALTH OK (db,ldap)')
" && ok "health db.ok+ldap.ok" || bad "health db.ok+ldap.ok (lihat output)"
}

check_root_redirect() {
  echo "== 2. root redirect =="
  local code loc
  code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 15 "$BASE_URL/")
  if [ "$code" = "302" ] || [ "$code" = "200" ]; then ok "root -> $code"; else bad "root -> $code"; fi
  loc=$(curl -s -D - -o /dev/null --max-time 15 "$BASE_URL/" | grep -i '^Location:' | tr -d '\r' | awk '{print $2}')
  echo "   Location: $loc"
}

check_static() {
  echo "== 3. static grid =="
  if curl -sS --max-time 15 "$BASE_URL/2025/index.html" | grep -q "Key Performance Indicator"; then
    ok "index.html memuat grid"
  else
    bad "index.html tidak ditemukan/tidak memuat grid"
  fi
}

upload() { # user pass target period file
  local u="$1" p="$2" t="$3" pi="$4" f="$5"
  curl -sS --max-time 60 -X POST "$BASE_URL/api/kpi/upload" \
    -F "username=$u" -F "password=$p" \
    -F "target_name=$t" -F "period_index=$pi" \
    -F "pdf_file=@$f;type=application/pdf"
}

check_roundtrip() {
  echo "== 4. upload =="
  printf '%%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\ntrailer<</Root 1 0 R>>\n%%%%EOF\n' > "$TMP_PDF"
  local up docid
  up=$(upload "$UPLOAD_USER" "$UPLOAD_PASS" "$ACL_TARGET" 0 "$TMP_PDF")
  echo "   $up"
  docid=$(echo "$up" | python3 -c "
import sys,json
d=json.load(sys.stdin)
assert d.get('ok') is True, 'upload ok != true'
print(d['doc_id'])
" 2>/dev/null) || { bad "upload gagal"; return; }
  ok "upload doc_id=$docid"

  echo "== 5. docs (retry 35s, cache TTL) =="
  local found=""
  for i in $(seq 1 35); do
    if curl -sS --max-time 15 "$BASE_URL/api/kpi/docs?year=2025" | grep -q "\"doc_id\":$docid"; then
      found=1; break
    fi
    sleep 1
  done
  if [ -n "$found" ]; then ok "docs memuat doc_id=$docid"; else bad "docs tidak memuat doc_id=$docid"; fi

  echo "== 6. download =="
  local dl
  dl=$(curl -sS -o "$WORKDIR/out.pdf" -w '%{http_code}' --max-time 30 "$BASE_URL/api/kpi/file?id=$docid&dl=0")
  if [ "$dl" = "200" ] && [ -s "$WORKDIR/out.pdf" ]; then ok "download 200 ($(wc -c < "$WORKDIR/out.pdf") B)"; else bad "download $dl"; fi

  echo "== 7. delete =="
  local del
  del=$(curl -sS --max-time 30 -X POST "$BASE_URL/api/kpi/delete" \
        -H 'Content-Type: application/json' \
        -d "{\"username\":\"$UPLOAD_USER\",\"password\":\"$UPLOAD_PASS\",\"doc_id\":$docid}")
  echo "   $del"
  echo "$del" | python3 -c "import sys,json;d=json.load(sys.stdin);assert d.get('ok') is True, d" \
    && ok "delete ok" || bad "delete gagal"
}

check_deny() {
  echo "== 8. deny: akun tanpa ACL (403) =="
  printf '%%PDF-1.4\ndenied\n%%%%EOF\n' > "$WORKDIR/d.pdf"
  local r
  r=$(upload "$DENY_USER" "$DENY_PASS" "$DENY_TARGET" 0 "$WORKDIR/d.pdf")
  echo "   $r"
  echo "$r" | grep -q "Akun ini tidak punya akses" && ok "403 ACL" || bad "403 ACL: $r"

  echo "== 9. deny: file >30 MiB (413) =="
  dd if=/dev/zero of="$WORKDIR/big.pdf" bs=1M count=31 2>/dev/null
  printf '%%PDF-1.4\n' | dd of="$WORKDIR/big.pdf" conv=notrunc 2>/dev/null
  r=$(upload "$UPLOAD_USER" "$UPLOAD_PASS" "$ACL_TARGET" 0 "$WORKDIR/big.pdf")
  echo "   $r"
  echo "$r" | grep -q "File melebihi 30 MB" && ok "413 ukuran" || bad "413 ukuran: $r"

  echo "== 10. deny: non-PDF (400) =="
  printf '%%PDF-1.4\n' > /dev/null   # placeholder
  printf 'This is definitely not a pdf' > "$WORKDIR/fake.pdf"
  r=$(upload "$UPLOAD_USER" "$UPLOAD_PASS" "$ACL_TARGET" 0 "$WORKDIR/fake.pdf")
  echo "   $r"
  echo "$r" | grep -q "File harus berupa PDF" && ok "400 non-PDF" || bad "400 non-PDF: $r"

  echo "== 11. delete doc tak dikenal (404) =="
  r=$(curl -sS --max-time 30 -X POST "$BASE_URL/api/kpi/delete" \
       -H 'Content-Type: application/json' \
       -d "{\"username\":\"$UPLOAD_USER\",\"password\":\"$UPLOAD_PASS\",\"doc_id\":999999}")
  echo "   $r"
  echo "$r" | grep -q "Dokumen tidak ditemukan" && ok "404 unknown doc" || bad "404 unknown doc: $r"
}

echo "== Smoke Test KPI Portal: $BASE_URL =="
check_health
check_root_redirect
check_static
check_roundtrip
check_deny
echo "================================================="
echo "PASS=$PASS FAIL=$FAIL"
rm -rf "$WORKDIR"
[ "$FAIL" -eq 0 ]
```

### 4.3 `scripts/prod/smoke_test.ps1`

```powershell
# smoke_test.ps1 — smoke test + parity untuk KPI Portal (ops Windows)
$ErrorActionPreference = 'Stop'
$Base = $env:KPI_BASE_URL; if (-not $Base) { $Base = 'http://localhost:8088/kpi' }
$UpUser = if ($env:KPI_SMOKE_USER) { $env:KPI_SMOKE_USER } else { 'admin' }
$UpPass = $env:KPI_SMOKE_PASS
$AclTarget = if ($env:KPI_SMOKE_TARGET) { $env:KPI_SMOKE_TARGET } else { 'IT Section' }
$DenyTarget = if ($env:KPI_DENY_TARGET) { $env:KPI_DENY_TARGET } else { 'DIRECTORATE' }
$DenyUser = if ($env:KPI_DENY_USER) { $env:KPI_DENY_USER } else { 'presdir' }
$DenyPass = $env:KPI_DENY_PASS
$pass = 0; $fail = 0
function Ok($m)  { Write-Host "  [OK] $m" -ForegroundColor Green; $script:pass++ }
function Bad($m) { Write-Host "  [FAIL] $m" -ForegroundColor Red;   $script:fail++ }

$fake = @"
%PDF-1.4
1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj
trailer<</Root 1 0 R>>
%%EOF
"@
$bytes = [Text.Encoding]::ASCII.GetBytes($fake)

Write-Host "== Smoke Test KPI Portal: $Base =="
try {
  Write-Host "== 1. health =="
  $h = Invoke-RestMethod -Uri "$Base/api/kpi/health" -TimeoutSec 20
  if ($h.db.ok -and $h.ldap.ok) { Ok 'health db.ok+ldap.ok' } else { Bad "health db.ok=$($h.db.ok) ldap.ok=$($h.ldap.ok)" }

  Write-Host "== 2. root redirect =="
  try { Invoke-WebRequest -Uri "$Base/" -UseBasicParsing -MaximumRedirection 0 -TimeoutSec 20 | Out-Null }
  catch { $resp = $_.Exception.Response; if ([int]$resp.StatusCode -in 302,200) { Ok "root -> $([int]$resp.StatusCode)" } else { Bad "root -> $([int]$resp.StatusCode)" } }

  Write-Host "== 3. static grid =="
  $html = (Invoke-WebRequest -Uri "$Base/2025/index.html" -UseBasicParsing -TimeoutSec 20).Content
  if ($html -match 'Key Performance Indicator') { Ok 'index.html memuat grid' } else { Bad 'index.html tidak memuat grid' }

  Write-Host "== 4. upload =="
  $body = @{
    username = $UpUser; password = $UpPass
    target_name = $AclTarget; period_index = '0'
    pdf_file = [System.IO.File]::Create('')  # placeholder
  }
  $form = @{
    username = $UpUser; password = $UpPass
    target_name = $AclTarget; period_index = '0'
  }
  $mf = New-Object System.Net.Http.MultipartFormDataContent
  $mf.Add([Net.Http.StringContent]::new($form.username), 'username')
  $mf.Add([Net.Http.StringContent]::new($form.password), 'password')
  $mf.Add([Net.Http.StringContent]::new($form.target_name), 'target_name')
  $mf.Add([Net.Http.StringContent]::new($form.period_index), 'period_index')
  $bc = [Net.Http.ByteArrayContent]::new($bytes)
  $bc.Headers.ContentType = [Net.Http.Headers.MediaTypeHeaderValue]::new('application/pdf')
  $mf.Add($bc, 'pdf_file', 'smoke.pdf')
  $up = Invoke-RestMethod -Uri "$Base/api/kpi/upload" -Method Post -Body $mf -TimeoutSec 60
  if (-not $up.ok) { Bad "upload: $($up | ConvertTo-Json -Compress)" } else {
    Ok "upload doc_id=$($up.doc_id)"
    $docid = $up.doc_id

    Write-Host "== 5. docs (retry 35s) =="
    $found = $false
    for ($i=0; $i -lt 35; $i++) {
      $docs = Invoke-RestMethod -Uri "$Base/api/kpi/docs?year=2025" -TimeoutSec 20
      if (@($docs.items).doc_id -contains $docid) { $found = $true; break }
      Start-Sleep 1
    }
    if ($found) { Ok 'docs memuat doc_id' } else { Bad 'docs tidak memuat doc_id' }

    Write-Host "== 6. download =="
    $dl = Invoke-WebRequest -Uri "$Base/api/kpi/file?id=$docid&dl=0" -UseBasicParsing -TimeoutSec 30
    if ($dl.StatusCode -eq 200 -and $dl.RawContentLength -gt 0) { Ok "download 200 ($($dl.RawContentLength) B)" } else { Bad "download $($dl.StatusCode)" }

    Write-Host "== 7. delete =="
    $del = Invoke-RestMethod -Uri "$Base/api/kpi/delete" -Method Post -ContentType 'application/json' -Body (@{username=$UpUser;password=$UpPass;doc_id=$docid} | ConvertTo-Json) -TimeoutSec 30
    if ($del.ok) { Ok 'delete ok' } else { Bad 'delete gagal' }
  }
} catch { Bad "pengecualian: $($_.Exception.Message)" }
Write-Host "================================================="
Write-Host "PASS=$pass FAIL=$fail"
if ($fail -gt 0) { exit 1 }
```

> Untuk deny-path (403/413/400/404) di PowerShell, sesuaikan dengan pola yang sama
> (upload dengan `presdir` ke `DIRECTORATE`, file 31,457,281 B, file non-PDF).

### 4.4 Menjalankan dari host produksi

```bash
# Bash
export KPI_BASE_URL="https://portal.badaklng.home/kpi"
export KPI_SMOKE_USER="admin"        # akun yang punya ACL utk KPI_SMOKE_TARGET
export KPI_SMOKE_PASS="<pass>"
export KPI_SMOKE_TARGET="IT Section"
export KPI_DENY_USER="presdir"
export KPI_DENY_PASS="<pass>"
bash scripts/prod/smoke_test.sh
```

### 4.5 Verifikasi Audit Log (`KPI_AUDIT_LOG_T`)

Setelah smoke test, konfirmasi jejak audit (DBA/schema):

```sql
-- Baris terbaru dari smoke test
SELECT log_id, TO_CHAR(log_date,'YYYY-MM-DD HH24:MI:SS') AS tgl,
       action, result, deny_reason, auth_method,
       actor_user, target_name, doc_name, doc_size
  FROM kpi_audit_log_t
 WHERE actor_user IN ('admin','presdir')
 ORDER BY log_id DESC FETCH FIRST 15 ROWS ONLY;

-- Hitung ringkasan deny dari smoke test
SELECT action, result, count(*) AS n
  FROM kpi_audit_log_t
 WHERE log_date >= SYSDATE - 1
 GROUP BY action, result
 ORDER BY 1,2;
```

Harus terlihat:
- `UPLOAD/OK`, `DELETE/OK` (roundtrip berhasil).
- `UPLOAD/DENIED` `NO_ACL` (deny 403).
- `UPLOAD/DENIED` `BAD_PASSWORD`/`THROTTLED` (bila deny password diuji).
- Entri `ERROR` bila ada (tidak diharapkan).

Admin API (jika session platform aktif): `GET /kpi/api/kpi/audit?from=...&to=...&user=...`.

---

## 5. Cutover & Pembersihan Backend Legacy Python

### 5.1 Checklist penghentian endpoint KPI di `serve.py`

Di repo **hybrid lama** (`portal-hybrid-v3` — sudah di-backup ke `D:\KOD ING\KPI-CLONE`):

- [ ] Backup `serve.py` dan `kpi_db.py`/`kpi_ldap.py` (sudah ada di clone; buat juga
      file `*.bak-<tanggal>` di server).
- [ ] Hapus / matikan branch handler KPI di `do_GET` / `do_POST`:
      `/api/kpi/docs`, `/api/kpi/file`, `/api/kpi/targets`, `/api/kpi/audit`,
      `/api/kpi/health`, `/api/kpi/upload`, `/api/kpi/delete`.
- [ ] Hentikan penggunaan `kpi_db.py` (Oracle client) dan `kpi_ldap.py` oleh hybrid.
- [ ] Pastikan `translate_path` tidak lagi menyajikan `KPI_ROOT` sebagai folder statis
      (statis kini di-serve WAR `/kpi/2025/**`).
- [ ] Jangan hapus `serve.py` — nonaktifkan dulu (rollback membutuhkannya). Lihat §5.4.

### 5.2 Swap reverse-proxy

1. **Backup rule lama** (wajib sebelum ubah):
   ```bash
   cp /etc/httpd/conf.d/kpi.conf /etc/httpd/conf.d/kpi.conf.bak.$(date +%Y%m%d%H%M%S)
   ```
2. Aktifkan rule baru (§1.2) → arahkan `/kpi/**` ke WebLogic baru.
3. `httpd -t && systemctl reload httpd` (atau `nginx -t && systemctl reload nginx`).
4. Verifikasi `curl -I https://portal.badaklng.home/kpi/` → 302/200 grid.
5. Verifikasi smoke test penuh (§4) terhadap URL publik.

### 5.3 Pembersihan file legacy (jika go-live sukses)

> Lakukan HANYA setelah smoke test + observasi berjalan (mis. 1–2 hari tanpa masalah).
> Semua operasi ini irreversibel — pastikan backup di `D:\KOD ING\KPI-CLONE` ada.

- [ ] Nonaktifkan & hentikan service `serve.py` (systemd / supervisor / screen).
- [ ] Arsipkan/matikan aturan reverse-proxy lama yang menunjuk ke hybrid (sudah
      ditimpa di §5.2).
- [ ] Hapus data KPI yang sudah dipindah dari sistem hybrid: baris JSON di
      `uploads.json`/`content.json` yang sudah ada di `KPI_DOC_T` (opsional, setelah
      verifikasi backfill).
- [ ] Jangan hapus PDF di `KPI_ROOT` — WAR tetap membacanya untuk path lama/asset
      bila `KPI_ROOT` sama. Verifikasi dulu apakah WAR memakai `KPI_ROOT` sebagai
      sumber statis (ya, resource handler `/2025/**` → `file:${kpi.root}/`).
- [ ] Catat hasil di `KPI-STAGE5-EXECUTION-RESULTS.md` (update status blocker).

### 5.4 Emergency Rollback Plan

Trigger rollback: health `db.ok=false` / `ldap.ok=false` persisten, upload/delete
gagal, 5xx meluas, atau temuan kritis lain saat cutover.

**Matriks rollback:**

| Kondisi | Tindakan |
|---|---|
| WAR baru bermasalah (crash/5xx) | Re-deploy WAR lama hybrid + balik rule proxy ke backup |
| Reverse-proxy salah rute | Restore `kpi.conf.bak.*` dari §5.2 → reload |
| Data salah/duplikat (backfill) | Jalankan `sql/99_kpi_drop_all.sql` + re-run DDL + re-run backfill (atau restore point RMAN) |
| Password terkunci | Reset via SQL §3.2 (hash baru) |
| LDAP bermasalah | Cek §1.3; sementara set `kpi.ldap.enabled=false` + akun LOCAL (break-glass) |

**Langkah rollback cepat (rule proxy):**

```bash
# 1) Pulihkan rule lama
cp /etc/httpd/conf.d/kpi.conf.bak.<tanggal> /etc/httpd/conf.d/kpi.conf
# 2) Reload
httpd -t && systemctl reload httpd
# 3) Start ulang service hybrid lama (jika dihentikan)
systemctl start portal-hybrid   # sesuai nama service sebenarnya
# 4) Verifikasi
curl -I https://portal.badaklng.home/kpi/
```

**Langkah rollback data (DBA):**

```sql
-- Opsional: bersihkan seluruh objek KPI lalu mulai ulang dari 01
@99_kpi_drop_all.sql
-- lalu eksekusi 01→05 sesuai §2.2
```

> Catat: `99_kpi_drop_all.sql` menghapus SEMUA objek `KPI_*` termasuk data hasil
> backfill — gunakan hanya bila memang perlu reset penuh (atau siapkan RMAN restore).

---

## 6. Checklist Koordinasi (RACI ringkas)

| Aktivitas | PIC | Praktik terbaik |
|---|---|---|
| Verifikasi skema `app_*` | DBA | §2.1 |
| Eksekusi DDL 01–05 | DBA | §2.2, review di scratch dulu |
| Isi JNDI `jdbc/kpi` + `KPI_DB_PASS` | DBA/IT | §2.3, tanpa credential di repo |
| Rotasi password admin/presdir | DevOps/DBA | §3, wajib sebelum go-live |
| Backfill 141 PDF | DevOps | §2.4, dry-run → commit |
| Deploy WAR | IT/DevOps | §1.1 |
| Reverse-proxy swap | IT | §1.2 + §5.2, backup rule dulu |
| Tes LDAP | IT/DevOps | §1.3 |
| Smoke test + parity | DevOps | §4 |
| Verifikasi audit log | DBA | §4.5 |
| Nonaktifkan hybrid | IT/DevOps | §5.1 |
| Rollback (bila perlu) | semua | §5.4 |

---

## Lampiran — isi `scripts/prod/`

| File | Fungsi |
|---|---|
| `deploy_kpi.wlst` | Deploy WAR via WLST (opsi B §1.1) |
| `check_ldap.sh` | Tes TCP + bind LDAP (§1.3) |
| `smoke_test.sh` | Smoke test + parity, Linux (§4.2) |
| `smoke_test.ps1` | Smoke test + parity, Windows (§4.3) |
| `proxy_apache.conf` | Snippet Apache mod_proxy (§1.2) |
| `proxy_nginx.conf` | Snippet Nginx (§1.2) |
| `verify_schema.sql` | Verifikasi skema platform + KPI (§2.1/§2.2) |

> **Kredensial**: semua nilai `KPI_DB_PASS`, password admin, dan hash adalah
> placeholder di dokumen ini — isi pada saat eksekusi oleh PIC yang berwenang.
