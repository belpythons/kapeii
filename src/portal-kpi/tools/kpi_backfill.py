#!/usr/bin/env python3
"""
tools/kpi_backfill.py — migrasi dokumen KPI 2025 lama (PDF statis di
KPI_ROOT + entri KPI_ROOT/uploads.json format lama) ke KPI_DOC_T (Oracle).

KONTEKS & KETERBATASAN PENTING
-------------------------------
Script ini HANYA bisa benar-benar dijalankan (--commit, atau bahkan
--dry-run yang berguna) di host produksi: itu satu-satunya tempat 141 PDF
sungguhan ada di disk. Salinan lokal (`portal-kpi/kpi/2025/`) punya
index.html yang identik tapi NOL PDF sungguhan di folder departemen dan
`uploads.json` kosong (`{"items":[]}`) -- semua folder <dept>/ ada tapi
kosong. Karena itu bagian yang BISA dan SUDAH diuji secara lokal, sungguhan,
tanpa I/O jaringan/DB sama sekali, adalah `parse_index_html()` lewat mode
`--check-paths` terhadap index.html lokal yang nyata.

Desain mengikuti itu:
  - Parsing index.html (fungsi `parse_index_html`) adalah fungsi murni:
    tidak ada I/O selain membaca path yang diberikan, tidak menyentuh
    jaringan/DB, dan logikanya SENGAJA disalin 1:1 dari
    `kpi/2025/kpi-portal.js` (annotatePills/getRowName/resolvePeriodIndex)
    supaya slot (target_name, period_index) yang dihasilkan Python ini
    TIDAK PERNAH bisa mencar dari apa yang sungguhan ditampilkan browser.
  - `--check-paths` menjalankan HANYA parser + cek keberadaan file di
    disk, mencetak laporan, dan keluar -- nol interaksi DB, aman dijalankan
    di mana saja kapan saja, termasuk laptop pengembangan ini.
  - `--dry-run` (default kalau `--commit` tidak diberikan) menambahkan
    pengecekan slot yang sudah ada di KPI_DOC_T (lewat kpi_db.list_docs,
    yang sendirinya sudah aman dipanggil tanpa DB terpasang -- lihat
    kpi_db.py, ia degrade ke [] alih-alih melempar) dan mencoba mencatat
    file ORPHAN ke audit log (lihat poin 5 di bawah) -- tapi TIDAK PERNAH
    menulis ke KPI_DOC_T.
  - `--commit` adalah satu-satunya mode yang benar-benar menulis, dan hanya
    make sense dijalankan di produksi (KPI_DB_PASS diset, KPI_ROOT berisi
    PDF sungguhan).

KETERBATASAN YANG DIKETAHUI (WAJIB DIBACA sebelum --commit di produksi):
  1. `kpi_db.upsert_doc()` SELALU menstempel CREATED_DATE/UPDATED_DATE
     dengan SYSTIMESTAMP milik server DB pada saat baris ditulis -- tidak
     ada parameter untuk menyuntikkan tanggal upload ASLI dari masa lalu
     (lihat kpi_db.py, fungsi upsert_doc, tidak menerima created_date sama
     sekali; ini disengaja di sisi kpi_db.py, bukan lupa -- lihat komentar
     transaksinya). Jadi `uploadedAt` dari uploads.json TIDAK BISA
     dipertahankan sebagai kolom tanggal di KPI_DOC_T/KPI_DOC_HISTORY_T.
     Best-effort yang dilakukan script ini: menulis SATU baris tambahan ke
     KPI_AUDIT_LOG_T (action='MIGRATE', result='OK') lewat
     kpi_db.log_attempt() dengan `uploadedBy`/`uploadedAt` asli disimpan di
     kolom MESSAGE (satu-satunya tempat tersedia tanpa mengubah skema) --
     bukan pengganti kolom tanggal sungguhan, hanya jejak arsip.
  2. `uploadedBy` ASLI dari uploads.json (kalau ada) dipakai sebagai
     `actor` pada upsert_doc -- ini AKAN muncul sebagai CREATED_BY/
     UPDATED_BY yang benar. Kalau tidak ada (anchor statis dari index.html,
     yang memang tidak pernah punya kolom "siapa yang upload"), actor jatuh
     ke literal 'MIGRASI'.
  3. Format kolom "url" pada uploads.json format lama TIDAK diketahui
     persis -- fungsi `_kpi_write_uploads` yang dulu menulisnya sudah
     dihapus dari serve.py sebelum modul ini ditulis (diganti total oleh
     kpi_db.py). `_url_to_rel_path()` di bawah menerapkan asumsi masuk akal
     (path web absolut berawalan '/kpi/2025/' ATAU path relatif terhadap
     KPI_ROOT) dan didokumentasikan di situ. Kalau asumsi itu salah untuk
     sebagian entri produksi, entri tsb akan muncul sebagai MISSING di
     laporan -- BUKAN diam-diam terlewat -- dan --check-paths/--dry-run
     akan memperlihatkannya sebelum --commit apa pun terjadi.

Tidak pernah menghapus atau mengubah apa pun di disk (persyaratan mutlak):
script ini hanya `open()`/`read_bytes()` sumber PDF, tidak pernah
`unlink()`/`write()`/`rename()` path apa pun di KPI_ROOT.
"""
from __future__ import annotations

import argparse
import hashlib
import html
import json
import os
import re
import sys
from pathlib import Path

# kpi_backfill.py hidup di tools/ -- kpi_db.py ada satu level di atasnya.
# Sisipkan SEBELUM `import kpi_db` supaya import berhasil baik dijalankan
# sebagai `python3 tools/kpi_backfill.py` (cwd sembarang) maupun lewat
# `python3 -m tools.kpi_backfill` dari root proyek.
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import kpi_db  # noqa: E402  -- lihat sisipan sys.path di atas


# ── Konstanta yang HARUS sama persis dengan serve.py / kpi-portal.js ──────
# Kalau salah satu dari ketiganya berubah, dua yang lain wajib ikut berubah
# di hari yang sama -- ini "satu sumber kebenaran" yang disebutkan di
# rencana bagian F, diduplikasi 3x (Python server, Python backfill, JS
# klien) karena tidak ada modul bersama yang bisa diimpor lintas bahasa.
PERIODS = (
    'KPI 2025', 'Petunjuk Teknis', 'Tri Wulan - I', 'Tri Wulan - II',
    'Tri Wulan - III', 'Tri Wulan - IV',
)
KPI_YEAR = 2025
KPI_UPLOAD_SUBDIR = '_uploads'  # sama seperti serve.py:662
DEFAULT_KPI_ROOT = '/home/it-project/kpi-portal/kpi/2025'  # sama seperti serve.py:661

# ── Status baris pada laporan akhir ────────────────────────────────────────
STATUS_OK = 'OK'
STATUS_MISSING = 'MISSING'
STATUS_INVALID_PDF = 'INVALID_PDF'
STATUS_SKIPPED_EXISTS = 'SKIPPED-EXISTS'
STATUS_ERROR = 'ERROR'


# ═══════════════════════════════════════════════════════════════════════
# BAGIAN 1 — parse_index_html(): fungsi MURNI, tiruan persis dari
# kpi-portal.js (annotatePills/getRowName/resolvePeriodIndex). Tidak ada
# I/O selain membaca `path`; tidak ada state global; deterministik.
# ═══════════════════════════════════════════════════════════════════════

_ROW_OPEN_RE = re.compile(r'<div\s+class="kpi-row\b[^"]*"[^>]*>')
_ROW_NAME_RE = re.compile(r'<div\s+class="kpi-row-name"[^>]*>(.*?)</div>', re.S)
_LINKS_RE = re.compile(r'<div\s+class="kpi-links"[^>]*>(.*?)</div>', re.S)
_PILL_TAG_RE = re.compile(r'<(a|button)\b[^>]*\bclass="kpi-pill\b[^"]*"[^>]*>')
_SVG_RE = re.compile(r'<svg\b.*?</svg>', re.S)
_BADGE_RE = re.compile(r'<span\s+class="kpi-badge"[^>]*>.*?</span>', re.S)
_TAG_RE = re.compile(r'<[^>]+>')
_HREF_RE = re.compile(r'href="([^"]*)"')
_DATA_PERIOD_RE = re.compile(r'data-period="([^"]*)"')
_DIV_TOKEN_RE = re.compile(r'<div\b[^>]*>|</div>')


def _matching_div_end(text: str, after_open_pos: int) -> int:
    """`text[after_open_pos]` persis setelah '>' dari SATU tag pembuka
    <div ...> yang baru dilihat pemanggil. Hitung kedalaman <div>/</div>
    yang bersarang mulai dari situ dan kembalikan index TEPAT SETELAH
    '</div>' penutup yang berpasangan. Dipakai untuk mengambil isi persis
    satu blok `.kpi-row` tanpa bergantung pada urutan/keberadaan div lain
    yang menyusul (mis. `.kpi-sections` yang mengikuti baris has-sections
    sebagai SIBLING, bukan child -- lihat catatan di annotatePills()).
    ValueError kalau tag tidak pernah ditutup (HTML tidak well-formed);
    pemanggil (parse_index_html) melewati baris itu, bukan crash total."""
    depth = 1
    for m in _DIV_TOKEN_RE.finditer(text, after_open_pos):
        depth += -1 if m.group(0) == '</div>' else 1
        if depth == 0:
            return m.end()
    raise ValueError('tag <div> tidak pernah ditutup (HTML tidak well-formed)')


def _extract_row_name(name_html: str) -> str:
    """Persis getRowName() di kpi-portal.js: buang <svg>...</svg> (caret
    accordion) dan <span class="kpi-badge">...</span> ("N Section" badge),
    lalu buang sisa tag, unescape entity HTML, dan rapikan whitespace."""
    s = _SVG_RE.sub('', name_html)
    s = _BADGE_RE.sub('', s)
    s = _TAG_RE.sub('', s)
    s = html.unescape(s)
    return re.sub(r'\s+', ' ', s).strip()


def _parse_index_html_text(text: str) -> list[dict]:
    """Logika inti, dipisah dari parse_index_html() supaya bisa diuji unit
    dengan string di memori (tanpa file apa pun) kalau suatu saat
    dibutuhkan -- parse_index_html() di bawah cuma pembungkus baca-file."""
    out = []
    for row_m in _ROW_OPEN_RE.finditer(text):
        content_start = row_m.end()
        try:
            content_end = _matching_div_end(text, content_start)
        except ValueError:
            continue  # satu baris cacat dilewati, bukan menghentikan seluruh parser
        row_content = text[content_start:content_end - len('</div>')]

        name_m = _ROW_NAME_RE.search(row_content)
        links_m = _LINKS_RE.search(row_content)
        if not name_m or not links_m:
            continue
        target_name = _extract_row_name(name_m.group(1))
        links_html = links_m.group(1)

        # Posisi di antara SEMUA pill (<a> maupun <button>) dalam urutan
        # dokumen -- sama seperti `:scope > .kpi-pill` di JS, dipakai
        # sebagai fallback resolvePeriodIndex() kalau data-period tidak
        # cocok dengan PERIODS.
        for i, pill_m in enumerate(_PILL_TAG_RE.finditer(links_html)):
            if pill_m.group(1) != 'a':
                continue  # <button class="kpi-pill is-empty"> = slot kosong, bukan kandidat migrasi
            tag_html = pill_m.group(0)
            href_m = _HREF_RE.search(tag_html)
            if not href_m:
                continue
            period_m = _DATA_PERIOD_RE.search(tag_html)
            raw_period = html.unescape(period_m.group(1)) if period_m else ''
            if raw_period in PERIODS:
                period_index = PERIODS.index(raw_period)
            else:
                print(
                    f'[kpi_backfill] PERINGATAN: label periode pill {raw_period!r} '
                    f'pada baris {target_name!r} tidak cocok PERIODS, fallback ke posisi {i}',
                    file=sys.stderr,
                )
                period_index = i

            # html.unescape() SENGAJA, BUKAN urllib.parse.unquote(): href
            # ditulis server dgn entity HTML (&amp; utk '&' literal di nama
            # file/folder), TAPI nama file itu sendiri bisa memuat karakter
            # '%' harfiah (mis. dari nama dokumen yang di-copy manual) yang
            # BUKAN URL-encoding dan akan RUSAK kalau di-unquote().
            rel_path = html.unescape(href_m.group(1))

            out.append({
                'target_name': target_name,
                'period_index': period_index,
                'period_label': PERIODS[period_index],
                'rel_path': rel_path,
            })
    return out


def parse_index_html(path) -> list[dict]:
    """Baca `path` (index.html) dan kembalikan satu dict per anchor
    `<a class="kpi-pill">` terisi, dengan bentuk:
        {target_name, period_index, period_label, rel_path}
    Tidak ada I/O lain selain membaca `path` ini -- fungsi murni di luar
    itu, cocok diuji unit tanpa jaringan/DB/filesystem lain."""
    text = Path(path).read_text(encoding='utf-8')
    return _parse_index_html_text(text)


# ═══════════════════════════════════════════════════════════════════════
# BAGIAN 2 — uploads.json (format LAMA, bekas _kpi_write_uploads) sebagai
# kandidat migrasi TAMBAHAN yang MENANG atas anchor statis pada slot yang
# sama (itulah yang benar-benar tampil di browser hari ini lewat overlay
# lama, sebelum diganti kpi-portal.js/kpi_db.py).
# ═══════════════════════════════════════════════════════════════════════

def _url_to_rel_path(url: str) -> str:
    """Ubah field 'url' uploads.json lama jadi path relatif terhadap
    KPI_ROOT. Format persisnya tidak diketahui pasti (lihat batasan #3 di
    docstring modul) -- ditangani secara defensif: buang query/fragment,
    unescape entity HTML (konsisten dgn cara href anchor statis
    ditangani), lalu buang prefix web absolut yang umum kalau ada."""
    u = html.unescape((url or '').strip())
    u = u.split('?', 1)[0].split('#', 1)[0]
    for prefix in ('/kpi/2025/', 'kpi/2025/', '/'):
        if u.startswith(prefix):
            u = u[len(prefix):]
            break
    return u


def load_uploads_json(kpi_root: Path) -> tuple[list[dict], list[str]]:
    """Baca KPI_ROOT/uploads.json (format lama `{"items":[{"target_name",
    "period_index","url","uploadedBy","uploadedAt",...}]}`). Kembalikan
    (kandidat, peringatan) -- tidak pernah melempar; file hilang/rusak/
    berformat tak dikenal jadi peringatan + list kosong, bukan crash,
    karena file ini memang KOSONG (`{"items":[]}`) di salinan lokal dan
    absennya bukan kegagalan."""
    warnings: list[str] = []
    path = kpi_root / 'uploads.json'
    if not path.exists():
        return [], [f'uploads.json tidak ditemukan di {path} (dianggap 0 kandidat tambahan)']
    try:
        raw = json.loads(path.read_text(encoding='utf-8'))
    except (OSError, json.JSONDecodeError) as e:
        return [], [f'gagal membaca/parse {path}: {e}']

    items = raw.get('items') if isinstance(raw, dict) else None
    if not isinstance(items, list):
        return [], [f'{path} berformat tak dikenal (bukan {{"items":[...]}})']

    out = []
    for it in items:
        if not isinstance(it, dict):
            warnings.append(f'entri uploads.json dilewati (bukan objek): {it!r}')
            continue
        target_name = (it.get('target_name') or '').strip()
        try:
            period_index = int(it.get('period_index'))
        except (TypeError, ValueError):
            warnings.append(f'entri uploads.json dilewati (period_index tak valid): {it!r}')
            continue
        if not target_name or not (0 <= period_index <= 5):
            warnings.append(f'entri uploads.json dilewati (target_name/period_index tak valid): {it!r}')
            continue
        rel_path = _url_to_rel_path(it.get('url') or '')
        if not rel_path:
            warnings.append(f'entri uploads.json dilewati (url kosong setelah normalisasi): {it!r}')
            continue
        out.append({
            'target_name': target_name,
            'period_index': period_index,
            'period_label': PERIODS[period_index],
            'rel_path': rel_path,
            'uploaded_by': (it.get('uploadedBy') or '').strip() or None,
            'uploaded_at': (it.get('uploadedAt') or '').strip() or None,
        })
    return out, warnings


def build_candidates(kpi_root: Path) -> tuple[list[dict], list[str]]:
    """Gabungkan anchor statis (index.html) + uploads.json jadi satu daftar
    kandidat per slot (target_name, period_index) -- uploads.json MENANG
    kalau ada tabrakan slot, persis overlay lama di browser (lihat rencana
    bagian F)."""
    anchors = parse_index_html(kpi_root / 'index.html')
    uj_items, warnings = load_uploads_json(kpi_root)

    slots: dict[tuple[str, int], dict] = {}
    for a in anchors:
        key = (a['target_name'], a['period_index'])
        slots[key] = dict(a, source='anchor', uploaded_by=None, uploaded_at=None)
    for it in uj_items:
        key = (it['target_name'], it['period_index'])
        slots[key] = dict(it, source='uploads_json')  # menang atas anchor statis

    candidates = sorted(slots.values(), key=lambda c: (c['target_name'], c['period_index']))
    return candidates, warnings


# ═══════════════════════════════════════════════════════════════════════
# BAGIAN 3 — cek keberadaan/validitas file di disk + orphan scan.
# Tidak pernah menulis/menghapus apa pun di disk.
# ═══════════════════════════════════════════════════════════════════════

def check_candidate_file(kpi_root: Path, candidate: dict) -> dict:
    """Isi satu baris laporan dari satu kandidat: cek exists(), kalau ada
    baca bytes-nya, verifikasi magic bytes %PDF-, hitung sha256 + ukuran.
    Tidak pernah melempar -- file hilang/tak terbaca/bukan PDF jadi status
    di baris, bukan exception yang menghentikan seluruh proses (persis
    persyaratan #4 di rencana bagian F: "missing -> report as MISSING,
    don't halt")."""
    row = dict(candidate)
    full_path = kpi_root / candidate['rel_path']
    row['full_path'] = str(full_path)
    row['size'] = None
    row['sha256'] = None
    row['note'] = ''

    if not full_path.exists() or not full_path.is_file():
        row['status'] = STATUS_MISSING
        row['note'] = 'file tidak ditemukan di disk'
        return row
    try:
        content = full_path.read_bytes()
    except OSError as e:
        row['status'] = STATUS_MISSING
        row['note'] = f'gagal dibaca: {e}'
        return row

    row['size'] = len(content)
    row['sha256'] = hashlib.sha256(content).hexdigest()
    if content[:5] != b'%PDF-':
        row['status'] = STATUS_INVALID_PDF
        row['note'] = 'magic bytes bukan %PDF- (bukan PDF valid)'
        return row

    row['status'] = STATUS_OK
    row['_content'] = content  # hanya dipakai internal (upsert_doc), dibuang sebelum dicetak
    return row


def scan_orphans(kpi_root: Path, uj_items: list[dict]) -> list[Path]:
    """File di KPI_ROOT/_uploads/*.pdf yang TIDAK direferensikan oleh
    entri uploads.json manapun -- sisa dari bug orphan-file di
    upsert lama (serve.py:1146-1148 sebelum ditulis ulang, lihat rencana).
    `uj_items` harus SEMUA entri uploads.json (tanpa filter --target),
    supaya orphan scan tidak salah menganggap file "orphan" hanya karena
    --target sedang membatasi slot yang diproses run ini."""
    uploads_dir = kpi_root / KPI_UPLOAD_SUBDIR
    if not uploads_dir.is_dir():
        return []
    referenced = set()
    for it in uj_items:
        try:
            referenced.add((kpi_root / it['rel_path']).resolve())
        except OSError:
            continue
    orphans = []
    for f in sorted(uploads_dir.glob('*.pdf')):
        try:
            resolved = f.resolve()
        except OSError:
            resolved = f
        if resolved not in referenced:
            orphans.append(f)
    return orphans


# ═══════════════════════════════════════════════════════════════════════
# BAGIAN 4 — laporan tabular (dicetak di SEMUA mode: --check-paths,
# --dry-run, --commit -- persyaratan #10 di rencana bagian F).
# ═══════════════════════════════════════════════════════════════════════

def _strip_content(rows: list[dict]) -> list[dict]:
    return [{k: v for k, v in r.items() if k != '_content'} for r in rows]


def print_report(rows: list[dict], orphans: list[Path], warnings: list[str], mode: str) -> None:
    print()
    print(f'=== kpi_backfill.py — laporan ({mode}) ===')
    header = f'{"TARGET_NAME":<42} {"PER":>3} {"STATUS":<16} {"SIZE":>10} {"SHA256":<10} {"SOURCE":<12} NOTE'
    print(header)
    print('-' * len(header))
    for r in sorted(rows, key=lambda r: (r['target_name'], r['period_index'])):
        size_s = f"{r['size']:,}" if r.get('size') is not None else '-'
        sha_s = (r.get('sha256') or '-')[:10]
        print(
            f"{r['target_name'][:42]:<42} {r['period_index']:>3} {r['status']:<16} "
            f"{size_s:>10} {sha_s:<10} {r.get('source', ''):<12} {r.get('note', '')}"
        )
    print('-' * len(header))

    counts: dict[str, int] = {}
    for r in rows:
        counts[r['status']] = counts.get(r['status'], 0) + 1
    print('Ringkasan status: ' + (', '.join(f'{k}={v}' for k, v in sorted(counts.items())) or '(kosong)'))
    print(f'Total kandidat: {len(rows)}')

    if orphans:
        print()
        print(f'=== File ORPHAN di {KPI_UPLOAD_SUBDIR}/ (tidak direferensikan uploads.json manapun) ===')
        for f in orphans:
            print(f'  ORPHAN  {f}')
        print(f'Total orphan: {len(orphans)} -- TIDAK diimpor otomatis, perlu triase manual (lihat CHANGELOG/RUNBOOK).')

    if warnings:
        print()
        print('=== Peringatan ===')
        for w in warnings:
            print(f'  ! {w}')
    print()


# ═══════════════════════════════════════════════════════════════════════
# BAGIAN 5 — orkestrasi CLI.
# ═══════════════════════════════════════════════════════════════════════

def _fetch_existing_slots(year: int) -> set:
    """(target_name, period_index) yang SUDAH punya baris AKTIF di
    KPI_DOC_T. kpi_db.list_docs() sendiri sudah aman dipanggil tanpa DB
    terkonfigurasi (degrade ke [] + cetak peringatan -- lihat kontraknya di
    kpi_db.py), jadi di lokal (tanpa KPI_DB_PASS) ini akan selalu balik set
    kosong, bukan exception."""
    try:
        docs = kpi_db.list_docs(year)
    except Exception as e:  # jaring pengaman tambahan -- list_docs seharusnya tak pernah sampai sini
        print(f'[kpi_backfill] tidak bisa membaca KPI_DOC_T yang sudah ada: {e}', file=sys.stderr)
        return set()
    return {(d['target_name'], d['period_index']) for d in docs}


def _log_orphan(f: Path) -> str:
    """Catat satu file orphan ke KPI_AUDIT_LOG_T sebagai DENIED/ORPHAN_FILE
    (persyaratan #5).

    CATATAN PENTING soal try/except di sini: kpi_db.log_attempt() -- per
    kontraknya sendiri di kpi_db.py -- TIDAK PERNAH melempar exception (ia
    menelan semua kegagalan internal dan cukup `print()` peringatan ke
    stdout/stderr) DAN tidak mengembalikan nilai apa pun yang menandakan
    sukses/gagal. Akibatnya try/except di sekeliling panggilan itu TIDAK
    BISA dipakai untuk mendeteksi kegagalan tulis audit log yang sungguhan
    (mis. KPI_DB_PASS belum diset, pool penuh, jaringan putus) -- exception
    itu tidak akan pernah terjadi. Supaya baris laporan TIDAK mengklaim
    "tercatat" padahal jelas-jelas belum bisa (paling umum: KPI_DB_PASS
    belum diset, seperti saat dijalankan lokal), dilakukan pre-check murah
    dulu terhadap kpi_db.KPI_DB_PASS sebelum mencoba. Kalau env itu SUDAH
    diset tapi penulisan tetap gagal karena sebab lain, satu-satunya sinyal
    yang benar-benar bisa dipercaya adalah baris "[kpi_db] PERINGATAN: ..."
    yang dicetak kpi_db.py sendiri ke log proses saat itu juga -- bukan
    nilai balik fungsi ini."""
    if not kpi_db.KPI_DB_PASS:
        return (
            'TIDAK dicoba -- KPI_DB_PASS belum diset di proses ini (normal saat '
            '--check-paths/dry-run lokal; pastikan env ini ada sebelum --commit di produksi)'
        )
    try:
        kpi_db.log_attempt(
            action='MIGRATE', result='DENIED', deny_reason='ORPHAN_FILE',
            actor_user='MIGRASI', doc_name=f.name,
            message=f'file orphan di {KPI_UPLOAD_SUBDIR}/ tidak direferensikan uploads.json manapun: {f}',
            user_agent='kpi_backfill.py', conn=None,
        )
        return (
            'percobaan pencatatan ke KPI_AUDIT_LOG_T dikirim -- cek log proses kpi_db di atas '
            'utk konfirmasi sukses/gagal (log_attempt() tidak mengembalikan status)'
        )
    except Exception as e:  # jaring pengaman -- seharusnya tak pernah tercapai, lihat catatan di atas
        return f'GAGAL dicatat ke audit log ({e})'


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(
        prog='kpi_backfill.py',
        description='Migrasi PDF statis KPI 2025 (+ kandidat uploads.json lama) ke KPI_DOC_T.',
    )
    ap.add_argument(
        '--kpi-root', default=None,
        help=f'Override KPI_ROOT (default: env KPI_ROOT, lalu {DEFAULT_KPI_ROOT!r}, sama seperti serve.py).',
    )
    ap.add_argument(
        '--check-paths', action='store_true',
        help='HANYA jalankan parser + cek keberadaan file, cetak laporan, TANPA interaksi DB sama sekali. '
             'Aman dijalankan di mana saja (termasuk lokal tanpa PDF sungguhan).',
    )
    ap.add_argument(
        '--commit', action='store_true',
        help='Benar-benar menulis ke KPI_DOC_T. Tanpa flag ini script SELALU dry-run (default aman).',
    )
    ap.add_argument(
        '--allow-missing', action='store_true',
        help='Tetap lanjut walau ada file MISSING/INVALID_PDF (default: menolak & mencetak daftarnya, exit 2).',
    )
    ap.add_argument(
        '--target', default=None, metavar='TARGET_NAME',
        help="Batasi migrasi ke satu target_name saja, mis. --target 'IT Section'.",
    )
    ap.add_argument(
        '--force', action='store_true',
        help='Migrasi ulang slot yang SUDAH punya baris KPI_DOC_T aktif (default: dilewati -- idempotent).',
    )
    ap.add_argument(
        '--max-total-mb', type=float, default=2048.0,
        help='Batas total ukuran (MB) kandidat yang akan ditulis dalam satu --commit (default 2048).',
    )
    ap.add_argument(
        '--force-size', action='store_true',
        help='Lewati batas --max-total-mb.',
    )
    args = ap.parse_args(argv)

    kpi_root = Path(args.kpi_root) if args.kpi_root else Path(os.environ.get('KPI_ROOT', DEFAULT_KPI_ROOT))
    index_path = kpi_root / 'index.html'
    if not index_path.exists():
        print(f'[kpi_backfill] FATAL: {index_path} tidak ditemukan.', file=sys.stderr)
        return 2

    candidates, uj_warnings = build_candidates(kpi_root)
    # uj_items TANPA filter --target -- dibutuhkan utuh oleh scan_orphans()
    # supaya --target tidak membuat file lain "kelihatan" orphan secara keliru.
    uj_items_all, _ = load_uploads_json(kpi_root)
    orphans = scan_orphans(kpi_root, uj_items_all)

    if args.target:
        candidates = [c for c in candidates if c['target_name'] == args.target]
        if not candidates:
            print(f'[kpi_backfill] FATAL: tidak ada slot untuk target_name={args.target!r}.', file=sys.stderr)
            return 2

    rows = [check_candidate_file(kpi_root, c) for c in candidates]

    # ── Mode --check-paths: parser + cek file SAJA, nol DB, keluar di sini ──
    if args.check_paths:
        print_report(_strip_content(rows), orphans, uj_warnings, mode='CHECK-PATHS (tanpa DB)')
        n_ok = sum(1 for r in rows if r['status'] == STATUS_OK)
        n_bad = len(rows) - n_ok
        print(f'[kpi_backfill] --check-paths selesai: {len(rows)} anchor/kandidat total, '
              f'{n_ok} OK, {n_bad} MISSING/INVALID_PDF. Tidak ada interaksi DB dilakukan.')
        return 0

    # ── dry-run / commit: dari sini boleh menyentuh DB (baca dulu) ─────────
    existing = _fetch_existing_slots(KPI_YEAR)
    for r in rows:
        if r['status'] != STATUS_OK:
            continue
        key = (r['target_name'], r['period_index'])
        if key in existing and not args.force:
            r['status'] = STATUS_SKIPPED_EXISTS
            r['note'] = 'slot sudah punya baris KPI_DOC_T aktif (pakai --force utk menimpa)'

    missing_rows = [r for r in rows if r['status'] in (STATUS_MISSING, STATUS_INVALID_PDF)]
    if missing_rows and not args.allow_missing:
        mode = 'COMMIT (DITOLAK)' if args.commit else 'DRY-RUN (DITOLAK)'
        print_report(_strip_content(rows), orphans, uj_warnings, mode=mode)
        print(
            f'[kpi_backfill] DITOLAK: {len(missing_rows)} file MISSING/INVALID_PDF. '
            f'Pakai --allow-missing utk tetap lanjut dgn slot yang valid saja.',
            file=sys.stderr,
        )
        return 2

    to_write = [r for r in rows if r['status'] == STATUS_OK]
    total_bytes = sum(r['size'] for r in to_write)

    if args.commit:
        max_bytes = args.max_total_mb * 1024 * 1024
        if total_bytes > max_bytes and not args.force_size:
            print_report(_strip_content(rows), orphans, uj_warnings, mode='COMMIT (DITOLAK -- batas ukuran)')
            print(
                f'[kpi_backfill] DITOLAK: total kandidat {total_bytes / 1024 / 1024:.1f} MB '
                f'> batas --max-total-mb {args.max_total_mb} MB. Pakai --force-size utk melewati batas ini.',
                file=sys.stderr,
            )
            return 2

    # ── Orphan: catat DENIED, JANGAN PERNAH impor otomatis (persyaratan #5) ─
    for f in orphans:
        note = _log_orphan(f)
        print(f'[kpi_backfill] ORPHAN {f.name}: {note}')

    if not args.commit:
        print_report(_strip_content(rows), orphans, uj_warnings, mode='DRY-RUN')
        print(
            f'[kpi_backfill] DRY-RUN selesai: {len(to_write)} slot AKAN ditulis kalau --commit dipakai '
            f'({total_bytes / 1024 / 1024:.1f} MB total). TIDAK ADA perubahan ditulis ke KPI_DOC_T.'
        )
        return 0

    # ── --commit sungguhan: batch PER TARGET_NAME (persyaratan #8) ─────────
    # Tiap panggilan kpi_db.upsert_doc() sudah transaksi+commit sendiri
    # (lihat kpi_db.py) -- pengelompokan per target_name di sini murni
    # supaya urutan proses & laporan masuk akal per bagian organisasi, dan
    # supaya satu error pada satu slot tidak menghentikan slot lain
    # (di dalam target yang sama maupun target berikutnya): setiap slot
    # ditangani try/except SENDIRI-SENDIRI, bukan satu try/except besar
    # yang membungkus satu target penuh.
    by_target: dict[str, list[dict]] = {}
    for r in to_write:
        by_target.setdefault(r['target_name'], []).append(r)

    for target_name in sorted(by_target):
        for r in by_target[target_name]:
            actor = r.get('uploaded_by') or 'MIGRASI'
            doc_name = Path(r['rel_path']).name
            try:
                doc_id, action = kpi_db.upsert_doc(
                    KPI_YEAR, r['target_name'], r['period_index'], r['period_label'],
                    doc_name, 'application/pdf', r['_content'],
                    actor, 'backfill', 'kpi_backfill.py',
                )
                r['status'] = STATUS_OK
                r['note'] = f'{action} doc_id={doc_id}'
                # Best-effort: simpan metadata upload ASLI (uploadedBy/At)
                # yang tidak punya kolom tujuan di KPI_DOC_T -- lihat
                # batasan #1 di docstring modul. Kegagalan di sini TIDAK
                # boleh membuat migrasi yang sudah SUKSES di atas terlihat
                # gagal, jadi ditelan diam-diam.
                if r.get('uploaded_at') or r.get('uploaded_by'):
                    try:
                        kpi_db.log_attempt(
                            action='MIGRATE', result='OK', actor_user=actor,
                            kpi_year=KPI_YEAR, target_name=r['target_name'],
                            period_index=r['period_index'], doc_id=doc_id, doc_name=doc_name,
                            message=(
                                f"metadata asli dari uploads.json: uploadedBy={r.get('uploaded_by')!r} "
                                f"uploadedAt={r.get('uploaded_at')!r} (CREATED_DATE/UPDATED_DATE tetap "
                                f"SYSTIMESTAMP milik upsert_doc -- lihat batasan #1 di docstring modul ini)"
                            ),
                            user_agent='kpi_backfill.py', conn=None,
                        )
                    except Exception:
                        pass
            except kpi_db.KpiBusyError as e:
                r['status'] = STATUS_ERROR
                r['note'] = f'server sibuk (semaphore upload penuh): {e}'
            except kpi_db.KpiDbError as e:
                r['status'] = STATUS_ERROR
                r['note'] = f'gagal DB (sudah di-rollback + audit ERROR ditulis oleh kpi_db.py): {e}'
            except Exception as e:  # jaring pengaman terakhir -- satu slot gagal tak boleh menjatuhkan sisanya
                r['status'] = STATUS_ERROR
                r['note'] = f'gagal tak terduga: {e}'

    print_report(_strip_content(rows), orphans, uj_warnings, mode='COMMIT')
    n_ok = sum(1 for r in to_write if r['status'] == STATUS_OK)
    n_err = sum(1 for r in to_write if r['status'] == STATUS_ERROR)
    print(f'[kpi_backfill] COMMIT selesai: {n_ok} berhasil, {n_err} gagal (lihat kolom NOTE di atas).')
    return 1 if n_err else 0


if __name__ == '__main__':
    sys.exit(main())
