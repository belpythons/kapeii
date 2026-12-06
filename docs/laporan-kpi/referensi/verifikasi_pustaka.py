"""Verifikasi tiap DOI terpilih lalu hasilkan terverifikasi.json, referensi.bib, referensi.ris.

Metadata TIDAK diketik tangan: semuanya ditarik dari API Crossref (agen registrasi DOI)
dan dicocokkan dengan OpenAlex. Entri yang gagal diresolusi dibuang dan tidak boleh
masuk laporan. Pengenal klien generik, tanpa data pribadi.

Pakai:  python3 verifikasi_pustaka.py
"""
import html, json, pathlib, re, sys, time, unicodedata, urllib.error, urllib.request

HERE = pathlib.Path(__file__).parent
UA = {"User-Agent": "LaporanKP-Pustaka/1.0"}

# DOI terpilih -> (kunci sitasi di naskah, topik). Nomor IEEE ditetapkan saat build
# (urutan kemunculan pertama di naskah), bukan di sini.
TERPILIH = {
    "10.1016/j.fcij.2016.04.001": ("badawy2016", "kpi"),
    "10.22441/ijiem.v2i3.12067": ("atikno2021", "kpi"),
    "10.33365/jdmsi.v3i1.1940": ("anars2022", "kpi-sistem-informasi"),
    "10.55041/ijsrem38588": ("gandhi2024", "dms"),
    "10.13052/jicts2245-800x.1132": ("rostami2023", "rbac"),
    "10.22178/pos.40-1": ("iamsys2018", "ldap"),
    "10.31598/jurnalresistor.v1i1.265": ("resistor2018", "ldap"),
    "10.35957/jatisi.v8i3.1052": ("jatisi2021", "springboot"),
    "10.35784/jcsi.2724": ("jcsi2021", "springboot"),
    "10.1109/ms.2018.227105428": ("vial2019", "orm"),
    "10.22399/ijcesen.5382": ("gollapudi2022", "migrasi-oracle"),
    "10.35784/jcsi.3000": ("choina2022", "oracle-orm"),
    "10.11591/ijece.v6i1.pp292-297": ("srinivas2016", "sistem-lama"),
    "10.54691/r3n8m337": ("pdfjs2025", "pdf-viewer"),
    "10.37339/e-komtek.v6i1.860": ("setiyani2022", "dfd"),
    "10.54895/intech.v3i1.1261": ("afiifah2022", "erd"),
    "10.33480/techno.v21i2.5776": ("maspupah2024", "pengujian"),
    "10.1145/3232520": ("gupta2018", "pengujian-regresi"),
}

BULAN = ["Jan.", "Feb.", "Mar.", "Apr.", "May", "Jun.", "Jul.", "Aug.", "Sep.", "Oct.", "Nov.", "Dec."]


def get(url):
    for k in range(4):  # API publik kadang gagal sesaat
        try:
            return json.loads(urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=45).read())
        except Exception:
            if k == 3:
                raise
            time.sleep(2 * (k + 1))


def bersih(s):
    s = html.unescape(re.sub(r"<[^>]+>", "", s or ""))
    return re.sub(r"\s+", " ", s).strip()


def inisial(given):
    bag = [p for p in re.split(r"[\s]+", given.strip()) if p]
    out = []
    for p in bag:
        for q in p.split("-"):
            if q:
                out.append(q[0].upper() + ".")
    return " ".join(out)


def ieee_nama(a):
    utuh = (a.get("family") or a.get("name") or "").strip()
    if not a.get("given") and " " in utuh:
        *dep, fam = utuh.split()  # penulis tercatat sebagai satu nama utuh
        return f"{inisial(' '.join(dep))} {bersih(fam)}".strip()
    fam = bersih(a.get("family", "")) or bersih(a.get("name", ""))
    giv = inisial(a.get("given", "")) if a.get("given") else ""
    return f"{giv} {fam}".strip()


def tanggal(m):
    for k in ("issued", "published-print", "published-online"):
        dp = (m.get(k, {}).get("date-parts") or [[None]])[0]
        if dp and dp[0]:
            return (dp + [None, None])[:3]
    return [None, None, None]


def ke_ieee(m, doi, bib=None):
    bib = bib or {}
    aut = m.get("author", [])
    # entri institusi tanpa nama depan (tercatat ganda di Crossref) dibuang bila ada penulis bernama lengkap
    if any(a.get("given") for a in aut):
        aut = [a for a in aut if a.get("given")]
    pen = [ieee_nama(a) for a in aut]
    if not pen:
        raise ValueError("tanpa penulis")
    if len(pen) > 6:
        ps = pen[0] + " et al."
    elif len(pen) == 1:
        ps = pen[0]
    elif len(pen) == 2:
        ps = f"{pen[0]} and {pen[1]}"
    else:
        ps = ", ".join(pen[:-1]) + f", and {pen[-1]}"
    judul = bersih((m.get("title") or [""])[0])
    jur = bersih((m.get("container-title") or [""])[0])
    y, mo, _ = tanggal(m)
    bag = [f'{ps}, "{judul},"', f"*{jur}*,"]
    if m.get("volume"):
        bag.append(f"vol. {m['volume']},")
    if m.get("issue"):
        bag.append(f"no. {m['issue']},")
    hal = m.get("page") or ""
    if "-" not in hal and bib.get("first_page") and bib.get("last_page") and bib["first_page"] != bib["last_page"]:
        hal = f"{bib['first_page']}-{bib['last_page']}"  # rentang dari OpenAlex bila Crossref hanya memberi halaman awal
    if hal:
        bag.append((f"pp. {hal}" if "-" in hal else f"p. {hal}").replace("-", "\u2013") + ",")
    elif m.get("article-number"):
        bag.append(f"Art. no. {m['article-number']},")
    bag.append(f"{BULAN[mo - 1] + ' ' if mo else ''}{y},")
    bag.append(f"doi: {doi}.")
    return " ".join(bag), pen


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    hasil, gagal = [], []
    for doi, (kunci, topik) in TERPILIH.items():
        try:
            m = get(f"https://api.crossref.org/works/{doi}")["message"]
            oa = get(f"https://api.openalex.org/works/doi:{doi}")
            ieee, pen = ke_ieee(m, doi, oa.get("biblio"))
            y = tanggal(m)[0]
            assert oa.get("publication_year") in (y, y - 1, y + 1), "tahun beda Crossref/OpenAlex"
            hasil.append({"key": kunci, "doi": doi, "topik": topik,
                          "judul": bersih((m.get("title") or [""])[0]), "penulis": pen, "tahun": y,
                          "jurnal": bersih((m.get("container-title") or [""])[0]),
                          "penerbit": bersih(m.get("publisher", "")), "ieee": ieee,
                          "sumber_metadata": "Crossref (dicocokkan OpenAlex)"})
            print("OK   ", kunci, doi)
        except Exception as e:
            gagal.append((doi, repr(e)))
            print("GAGAL", doi, repr(e))
        time.sleep(0.5)
    (HERE / "terverifikasi.json").write_text(json.dumps(hasil, indent=1, ensure_ascii=False), encoding="utf-8")
    bib, ris = [], []
    for r in hasil:
        a = " and ".join(r["penulis"])
        bib.append(f"@article{{{r['key']},\n  author = {{{a}}},\n  title = {{{r['judul']}}},\n  journal = {{{r['jurnal']}}},\n  year = {{{r['tahun']}}},\n  doi = {{{r['doi']}}}\n}}\n")
        ris.append("TY  - JOUR\n" + "".join(f"AU  - {p}\n" for p in r["penulis"]) +
                   f"TI  - {r['judul']}\nJO  - {r['jurnal']}\nPY  - {r['tahun']}\nDO  - {r['doi']}\nER  - \n")
    (HERE / "referensi.bib").write_text("\n".join(bib), encoding="utf-8")
    (HERE / "referensi.ris").write_text("\n".join(ris), encoding="utf-8")
    print(f"\n{len(hasil)} OK, {len(gagal)} gagal")
    if gagal:
        sys.exit(1)


if __name__ == "__main__":
    main()
