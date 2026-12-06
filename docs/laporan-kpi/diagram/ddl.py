"""Baca DDL Oracle di sql/ menjadi struktur tabel untuk ERD.

Sumber: sql/11_elldev_schema.sql (hasil dump), sql/13_elldev_fk.sql (FK),
sql/14_kpi_capaian.sql + 16_kpi_capaian_tw4.sql (tabel capaian).
"""

import pathlib
import re

SQL = pathlib.Path(__file__).resolve().parents[3] / "sql"


def _tipe(s):
    s = re.sub(r"\s+", " ", s.strip())
    s = s.replace(" CHAR)", ")").replace("TIMESTAMP (6)", "TIMESTAMP").replace("(4,0)", "(4)").replace("(12,0)", "(12)")
    return s


def baca_dump():
    teks = (SQL / "11_elldev_schema.sql").read_text(encoding="utf-8", errors="replace")
    tabel = {}
    for m in re.finditer(r'CREATE TABLE "(\w+)"\s*\((.*?)\n\s*\)\s*(?:SEGMENT|PCTFREE|TABLESPACE|;|\n)', teks, re.S):
        nama, badan = m.group(1), m.group(2)
        kolom, pk, uk = [], [], []
        for baris in badan.split("\n"):
            b = baris.strip().strip(",")
            if not b:
                continue
            cm = re.match(r'^\(?\s*"(\w+)"\s+([A-Z0-9]+(?:\s*\([^)]*\))?)(.*)$', b)
            if cm and not b.startswith("CONSTRAINT") and not b.startswith("PRIMARY"):
                kolom.append([cm.group(1), _tipe(cm.group(2)), "N" if "NOT NULL" in cm.group(3) else ""])
                continue
            pm = re.search(r'PRIMARY KEY \(([^)]*)\)', b)
            if pm:
                pk = re.findall(r'"(\w+)"', pm.group(1))
            um = re.search(r'UNIQUE \(([^)]*)\)', b)
            if um:
                uk.append(re.findall(r'"(\w+)"', um.group(1)))
        tabel[nama] = dict(kolom=kolom, pk=pk, uk=uk, fk=[])
    fk = (SQL / "13_elldev_fk.sql").read_text(encoding="utf-8", errors="replace")
    for m in re.finditer(r'ALTER TABLE "(\w+)" ADD CONSTRAINT "(\w+)" FOREIGN KEY \(([^)]*)\)\s*REFERENCES "(\w+)" \(([^)]*)\)', fk):
        dari, nm, kc, ke, kr = m.groups()
        tabel[dari]["fk"].append(dict(nama=nm, kolom=re.findall(r'"(\w+)"', kc), ke=ke, ref=re.findall(r'"(\w+)"', kr)))
    # tabel capaian (14 + 16): tidak ada di dump 11
    tabel["KPI_CAPAIAN_T"] = dict(
        kolom=[["KPI_YEAR", "NUMBER(4)", "N"], ["TARGET_NAME", "VARCHAR2(100)", "N"],
               ["CAPAIAN_TW1", "NUMBER(5,2)", ""], ["CAPAIAN_TW2", "NUMBER(5,2)", ""],
               ["CAPAIAN_TW3", "NUMBER(5,2)", ""], ["CAPAIAN_TW4", "NUMBER(5,2)", ""],
               ["DIALOG_TW1_DATE", "DATE", ""], ["DIALOG_TW2_DATE", "DATE", ""],
               ["DIALOG_TW3_DATE", "DATE", ""], ["DIALOG_TW4_DATE", "DATE", ""],
               ["CREATED_BY", "VARCHAR2(32)", "N"], ["CREATED_DATE", "DATE", "N"],
               ["UPDATED_BY", "VARCHAR2(32)", ""], ["UPDATED_DATE", "DATE", ""]],
        pk=["KPI_YEAR", "TARGET_NAME"], uk=[],
        fk=[dict(nama="KPI_CAPAIAN_FK_TARGET", kolom=["KPI_YEAR", "TARGET_NAME"], ke="KPI_TARGET_T", ref=["KPI_YEAR", "TARGET_NAME"])])
    return tabel


def spek(tabel, nama, hanya=None):
    """Daftar kolom siap pakai untuk Page.tabel: [(nama, tipe, tanda)]."""
    t = tabel[nama]
    fkkol = {k for f in t["fk"] for k in f["kolom"]}
    out = []
    for n, tp, _ in t["kolom"]:
        if hanya and n not in hanya:
            continue
        tanda = ",".join(x for x, ok in (("PK", n in t["pk"]), ("FK", n in fkkol)) if ok)
        out.append((n, tp, tanda))
    return out


if __name__ == "__main__":
    t = baca_dump()
    for k, v in sorted(t.items()):
        print(f"{k:24} kolom={len(v['kolom']):2} pk={v['pk']} fk={[f['ke'] for f in v['fk']]}")
