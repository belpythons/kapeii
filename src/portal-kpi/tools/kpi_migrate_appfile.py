#!/usr/bin/env python3
"""
tools/kpi_migrate_appfile.py — Stage 8: copy legacy DOC_FILE BLOBs into the
platform APP_FILE table and point KPI_DOC_T.APP_FILE_ID at them.

WHAT IT DOES
------------
Every KPI_DOC_T row whose current PDF bytes still sit in the legacy DOC_FILE
column (APP_FILE_ID IS NULL) is copied into APP_FILE and linked:

    - file_id   = uuid4()            (36-char lowercase UUID, same shape the
                                      java.util.UUID the app generates)
    - ref_id    = 'KPI_DOC:<DOC_ID>' (stable human-readable back-reference)
    - file_name = DOC_NAME
    - file_type = CONTENT_TYPE (COALESCE'd application/pdf)
    - file_data = DOC_FILE bytes
    - file_size = DOC_SIZE

Then KPI_DOC_T.APP_FILE_ID is set to the new file_id. This is the DB-side
equivalent of sql/07_kpi_migrate_appfile.sql, exposed as a runnable tool so the
operator gets a dry-run/commit flow and can log what changed. sql/07 is the
canonical PL/SQL; this tool is the interactive alternative. Pick ONE for the
run — do not run both (they are independent; the WHERE APP_FILE_ID IS NULL
guard makes the second a no-op anyway).

SCOPE (single responsibility)
-----------------------------
This tool ONLY moves bytes that are ALREADY in KPI_DOC_T.DOC_FILE. Legacy PDFs
still sitting in the static mirror folders are NOT walked here — migrate them to
KPI_DOC_T first with tools/kpi_backfill.py (which writes DOC_FILE), then run this
to move them into APP_FILE. That keeps the fragile index.html slot-parser in one
place instead of duplicating it.

REQUIREMENTS / CONTEXT
----------------------
Only meaningful on the production DB host (like kpi_backfill.py): your local copy
has zero real PDFs. BLOB reads/writes here need the `python-oracledb` thin driver
(no Oracle Instant Client required). Connection comes from env, mirroring
kpi_db.py: KPI_DB_HOST/PORT/SID/USER/PASS (PASS has NO default — fail-loud; set it
in prod before --commit).

SAFE BY DEFAULT
---------------
No --commit  => dry-run: report every candidate + counts, write NOTHING.
--commit     => actually write, batched, idempotent (guarded UPDATE ... AND
               APP_FILE_ID IS NULL). A failed batch rolls back; --batch-size
               limits how much work one transaction / one in-memory BLOB holds.

VERIFICATION (8.4 of KPI-STAGE8-PLAN.md)
----------------------------------------
After --commit the invariant must hold:
    SELECT COUNT(*) FROM kpi_doc_t WHERE status='A'
        == SELECT COUNT(*) FROM app_file
    SELECT COUNT(*) FROM kpi_doc_t WHERE status='A' AND app_file_id IS NULL  == 0
This tool prints both counts at the end so the operator can compare on the spot.
Rollback (manual, sqlplus): UPDATE kpi_doc_t SET app_file_id=NULL WHERE app_file_id
IS NOT NULL; then DELETE FROM app_file WHERE ref_id LIKE 'KPI_DOC:%'.
"""
from __future__ import annotations

import argparse
import os
import sys
import uuid

try:
    import oracledb
except ImportError as e:  # pragma: no cover - environment check
    print(f'[kpi_migrate_appfile] FATAL: python-oracledb tidak terpasang: {e}', file=sys.stderr)
    sys.exit(4)

# ── Produksi / fail-loud (sama seperti kpi_db.py) ─────────────────────────────
KPI_DB_HOST = os.environ.get('KPI_DB_HOST', os.environ.get('BI_DB_HOST', '10.10.1.187'))
KPI_DB_PORT = os.environ.get('KPI_DB_PORT', os.environ.get('BI_DB_PORT', '1521'))
KPI_DB_SID = os.environ.get('KPI_DB_SID', os.environ.get('BI_DB_SID', 'XE'))
KPI_DB_USER = os.environ.get('KPI_DB_USER', 'BADAK_UTIL')
KPI_DB_PASS = os.environ.get('KPI_DB_PASS')  # no default -> fail-loud

DSN = f'{KPI_DB_HOST}:{KPI_DB_PORT}/{KPI_DB_SID}'
UPDATER = 'MIGRATE_APPFILE'


def connect() -> oracledb.Connection:
    if not KPI_DB_PASS:
        raise RuntimeError(
            'KPI_DB_PASS belum diset. Set env ini di produksi sebelum --commit '
            '(fail-loud, mirip kpi_db.py).'
        )
    return oracledb.connect(user=KPI_DB_USER, password=KPI_DB_PASS, dsn=DSN)


def _blob_bytes(val) -> bytes | None:
    """BLOB dari oracledb thin bisa berupa bytes (kecil) atau objek LOB (besar)."""
    if val is None:
        return None
    if isinstance(val, bytes):
        return val
    if hasattr(val, 'read'):
        return val.read()
    return None


def fetch_candidates(conn, target=None, limit=None):
    """List kandidat: (doc_id, target_name, period_index, doc_name, content_type,
    doc_size, blob). Tidak pernah melempar pada data rusak; blob None dibiarkan
    (INSERT dengan bytes kosong akan signall kegagalan saat commit)."""
    sql = (
        'SELECT DOC_ID, TARGET_NAME, PERIOD_INDEX, DOC_NAME, CONTENT_TYPE, '
        '       DOC_SIZE, DOC_FILE '
        '  FROM KPI_DOC_T '
        ' WHERE APP_FILE_ID IS NULL AND DOC_FILE IS NOT NULL'
    )
    params = {}
    if target:
        sql += ' AND TARGET_NAME = :target'
        params['target'] = target
    sql += ' ORDER BY DOC_ID'
    if limit:
        # limit sudah int dari argparse — interpolasi aman; ROWNUM di lapis luar
        # setelah ORDER BY di subquery.
        sql = f'SELECT * FROM ({sql}) WHERE ROWNUM <= {int(limit)}'
    cur = conn.cursor()
    cur.execute(sql, params)
    out = []
    for doc_id, tn, pidx, name, ctype, size, blob in cur.fetchall():
        out.append({
            'doc_id': doc_id,
            'target_name': tn,
            'period_index': pidx,
            'doc_name': name,
            'content_type': ctype or 'application/pdf',
            'doc_size': size or 0,
            'data': _blob_bytes(blob),
        })
    cur.close()
    return out


def count_queries(conn):
    def one(sql):
        with conn.cursor() as c:
            c.execute(sql)
            return c.fetchone()[0]
    active = one("SELECT COUNT(*) FROM KPI_DOC_T WHERE STATUS = 'A'")
    active_no_file = one(
        "SELECT COUNT(*) FROM KPI_DOC_T WHERE STATUS = 'A' AND APP_FILE_ID IS NULL")
    appfile = one("SELECT COUNT(*) FROM APP_FILE WHERE REF_ID LIKE 'KPI_DOC:%'")
    return active, active_no_file, appfile


def print_report(candidates, conn):
    print()
    print('=== kpi_migrate_appfile.py — laporan ===')
    if candidates:
        header = f'{"DOC_ID":>8} {"TARGET_NAME":<42} {"PER":>3} {"SIZE":>12} CONTENT_TYPE'
        print(header)
        print('-' * len(header))
        total = 0
        for c in candidates:
            total += c['doc_size']
            print(f"{c['doc_id']:>8} {c['target_name'][:42]:<42} {c['period_index']:>3} "
                  f"{c['doc_size']:>12,} {c['content_type']}")
        print('-' * len(header))
        print(f'Total kandidat: {len(candidates)}  '
              f'Total ukuran: {total / 1024 / 1024:.1f} MB')
    else:
        print('Total kandidat: 0 (tidak ada baris DOC_FILE yang belum dimigrasi)')
    try:
        active, active_no_file, appfile = count_queries(conn)
        print(f'Invariant (8.4): KPI_DOC_T active={active}, '
              f'active tanpa APP_FILE_ID={active_no_file}, '
              f'APP_FILE(ref KPI_DOC:)={appfile}')
    except Exception as e:
        print(f'[kpi_migrate_appfile] PERINGATAN: gagal menghitung invariant: {e}',
              file=sys.stderr)
    print()


def _migrate_one(conn, c) -> None:
    """Migrasi SATU kandidat. Dipanggil dalam transaksi pemanggil."""
    file_id = str(uuid.uuid4())
    with conn.cursor() as cur:
        # ORA-01461 untuk PDF >32 KB tanpa setinputsizes pada bind BLOB
        # (padanan cur.setinputsizes(doc_file=DB_TYPE_BLOB) di kpi_db.py).
        cur.setinputsizes(file_data=oracledb.DB_TYPE_BLOB)
        cur.execute(
            'INSERT INTO APP_FILE (FILE_ID, REF_ID, FILE_NAME, FILE_TYPE, '
            '                      FILE_DATA, FILE_SIZE) '
            'VALUES (:file_id, :ref_id, :file_name, :file_type, '
            '        :file_data, :file_size)',
            file_id=file_id,
            ref_id=f'KPI_DOC:{c["doc_id"]}',
            file_name=c['doc_name'],
            file_type=c['content_type'],
            file_data=c['data'] or b'',
            file_size=c['doc_size'],
        )
        updated = cur.execute(
            'UPDATE KPI_DOC_T '
            '   SET APP_FILE_ID = :file_id, '
            '       UPDATED_BY  = :updater, '
            '       UPDATED_DATE = SYSTIMESTAMP '
            ' WHERE DOC_ID = :doc_id AND APP_FILE_ID IS NULL',
            file_id=file_id, updater=UPDATER, doc_id=c['doc_id'],
        ).rowcount
    if updated != 1:
        # Slot diklaim run lain setelah SELECT kita — batalkan transaksi (rollback
        # pemanggil) supaya file yang baru saja di-INSERT ikut terbuang.
        raise RuntimeError(
            f'doc_id={c["doc_id"]} sudah punya APP_FILE_ID (race) — dibatalkan')


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(
        prog='kpi_migrate_appfile.py',
        description='Stage 8: migrasi DOC_FILE -> APP_FILE untuk KPI_DOC_T (dry-run default).',
    )
    ap.add_argument('--commit', action='store_true',
                    help='Benar-benar menulis. Tanpa flag ini: dry-run (aman).')
    ap.add_argument('--target', default=None, metavar='TARGET_NAME',
                    help='Batasi ke satu target_name saja.')
    ap.add_argument('--limit', type=int, default=None,
                    help='Maksimum baris yang diproses (untuk uji kecil).')
    ap.add_argument('--batch-size', type=int, default=4,
                    help='Baris per transaksi pada --commit (default 4).')
    ap.add_argument('--max-total-mb', type=float, default=2048.0,
                    help='Tolak --commit bila total kandidat melebihi batas MB ini.')
    ap.add_argument('--force-size', action='store_true',
                    help='Lewati batas --max-total-mb.')
    args = ap.parse_args(argv)

    if args.batch_size < 1:
        print('[kpi_migrate_appfile] FATAL: --batch-size minimal 1.', file=sys.stderr)
        return 2

    try:
        conn = connect()
    except Exception as e:
        print(f'[kpi_migrate_appfile] FATAL: tidak bisa terhubung: {e}', file=sys.stderr)
        return 3

    try:
        candidates = fetch_candidates(conn, target=args.target, limit=args.limit)
        print_report(candidates, conn)
        if not args.commit:
            print('[kpi_migrate_appfile] DRY-RUN selesai. Tidak ada perubahan ditulis. '
                  '(pakai --commit untuk mengeksekusi)')
            return 0

        total_bytes = sum(c['doc_size'] for c in candidates)
        if total_bytes > args.max_total_mb * 1024 * 1024 and not args.force_size:
            print(f'[kpi_migrate_appfile] DITOLAK: total {total_bytes / 1024 / 1024:.1f} MB '
                  f'> --max-total-mb {args.max_total_mb}. Pakai --force-size untuk melewatinya.',
                  file=sys.stderr)
            return 2

        # Batch per transaksi. Satu batch gagal = rollback batch itu saja; run
        # lanjut ke batch berikutnya supaya satu slot rusak tidak menggagalkan
        # sisanya. Idempoten: ulang run aman.
        done = 0
        failed = 0
        for start in range(0, len(candidates), args.batch_size):
            batch = candidates[start:start + args.batch_size]
            try:
                for c in batch:
                    _migrate_one(conn, c)
                conn.commit()
                done += len(batch)
                for c in batch:
                    print(f'  migrated doc_id={c["doc_id"]} '
                          f'({c["target_name"]} p{c["period_index"]}) -> APP_FILE')
            except Exception as e:
                conn.rollback()
                failed += len(batch)
                print(f'  ERROR batch mulai doc_id={batch[0]["doc_id"]}: {e}',
                      file=sys.stderr)

        print()
        print(f'[kpi_migrate_appfile] COMMIT selesai: {done} dimigrasi, '
              f'{failed} gagal (lihat di atas).')
        n_left = len(fetch_candidates(conn, target=args.target, limit=args.limit))
        if n_left:
            print(f'[kpi_migrate_appfile] CATATAN: {n_left} kandidat tersisa — '
                  f'jalankan ulang (aman/idempoten).')
        print_report(fetch_candidates(conn, target=args.target, limit=args.limit), conn)
        return 1 if failed else 0
    finally:
        conn.close()


if __name__ == '__main__':
    sys.exit(main())