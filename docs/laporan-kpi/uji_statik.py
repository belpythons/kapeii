"""Pengujian statik: pemeriksaan penjaga akses pada setiap rute controller KPI.

Membaca controller di boot/src/main/java/com/badaklng/kpi/controller, memecah per metode berpemetaan,
lalu mencatat penjaga yang terlihat pada badan metode: guard.require (halaman platform),
access.canUpload/canDelete, audit.log, dan identitas dari sesi. Hasil dicetak sebagai tabel.
Ini pemeriksaan teks (grep terstruktur), bukan analisis alur kontrol penuh.
"""
import pathlib, re, sys
CT = pathlib.Path(__file__).resolve().parents[2] / "boot/src/main/java/com/badaklng/kpi/controller"
PUBLIK = {"/", "/dashboard", "/dashboard-public", "/dashboard/doc/{docId}", "/api/kpi/file"}
rows = []
for f in sorted(CT.glob("*.java")):
    s = f.read_text(encoding="utf-8")
    base = re.search(r'@RequestMapping\("([^"]*)"\)', s)
    base = base.group(1) if base else ""
    ms = list(re.finditer(r'@(Get|Post)Mapping(?:\(([^)]*)\))?\s*\n\s*public\s+[\w<>?, ]+\s+(\w+)\(', s))
    for i, m in enumerate(ms):
        fin = ms[i + 1].start() if i + 1 < len(ms) else len(s)
        body = s[m.end():fin]
        paths = re.findall(r'"([^"]*)"', m.group(2) or "") or [""]
        guard = []
        for k, pat in (("guard.require", r"guard\.require"), ("canUpload", r"canUpload"), ("canDelete", r"canDelete"),
                       ("audit", r"audit\.log|logService\.log"), ("sesi", r"currentUsername|getName\(\)|principal")):
            if re.search(pat, body):
                guard.append(k)
        for p in paths:
            rows.append((f.stem, m.group(1).upper(), (base + p) or "/", m.group(3), guard))
print("| Controller | Metode | Rute | Penjaga yang terlihat | Publik (GET) |")
print("|---|---|---|---|---|")
tulis_tanpa = []
for c, h, r, fn, g in rows:
    pub = "ya" if r in PUBLIK else "tidak"
    print(f"| {c} | {h} | `{r}` | {', '.join(g) or '-'} | {pub} |")
    if h == "POST" and not g:
        tulis_tanpa.append((c, r, fn))
print()
print("rute:", len(rows), "| POST:", sum(1 for x in rows if x[1] == "POST"), "| POST tanpa penjaga terlihat:", tulis_tanpa or "tidak ada")
