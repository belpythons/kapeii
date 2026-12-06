"""Pencarian pustaka untuk Laporan KP KPI Portal.

Menembak langsung ke sumber publik yang dipakai Publish or Perish -- Crossref,
OpenAlex, dan DOAJ -- tanpa kunci API dan tanpa data pribadi: pengenal klien
generik, tanpa alamat surel. Hasil mentah disimpan ke mentah/ agar dapat diaudit.

Pakai:  python3 cari_pustaka.py [topik ...]
"""
import json, pathlib, sys, time, urllib.parse, urllib.request

TAHUN_MIN = 2016
MENTAH = pathlib.Path(__file__).parent / "mentah"
UA = "LaporanKP-Pustaka/1.0"
TOPIK = {
    "kpi": "key performance indicator performance measurement information system",
    "kpi-id": "sistem informasi key performance indicator kinerja",
    "rbac": "role-based access control web application authorization",
    "dms-akses": "document management system access control",
    "ldap": "LDAP authentication directory service web application",
    "springboot": "Spring Boot web application architecture implementation",
    "orm": "object-relational mapping versus JDBC performance",
    "migrasi-db": "legacy database migration to Oracle data migration",
    "pdf-viewer": "PDF document viewer web browser rendering",
    "quartz": "job scheduler Quartz scheduled task web application",
    "dfd-uml": "data flow diagram use case diagram system design",
    "erd": "entity relationship diagram database design",
    "uji-perangkat-lunak": "software testing static dynamic black box white box",
    "uji-regresi": "regression testing automated web application",
    "prototyping": "prototyping model software development methodology",
    "audit-log": "audit trail logging information system security",
    "legacy-php": "migration legacy PHP application to Java framework",
    "design-system": "design system user interface consistency web",
    "modal-sidebar": "modal dialog usability web interface document preview",
}


def ambil(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    return json.loads(urllib.request.urlopen(req, timeout=45).read())


def crossref(q):
    url = "https://api.crossref.org/works?" + urllib.parse.urlencode({
        "query.bibliographic": q, "rows": 12, "sort": "relevance",
        "filter": f"from-pub-date:{TAHUN_MIN}-01-01,type:journal-article",
        "select": "DOI,title,author,issued,container-title,publisher,URL,is-referenced-by-count"})
    out = []
    for it in ambil(url)["message"]["items"]:
        out.append({"sumber": "crossref", "doi": it.get("DOI", ""), "judul": (it.get("title") or [""])[0],
                    "penulis": [f"{a.get('given','')} {a.get('family','')}".strip() for a in it.get("author", [])][:6],
                    "tahun": (it.get("issued", {}).get("date-parts") or [[None]])[0][0],
                    "jurnal": (it.get("container-title") or [""])[0], "penerbit": it.get("publisher", ""),
                    "sitasi": it.get("is-referenced-by-count", 0)})
    return out


def openalex(q):
    url = "https://api.openalex.org/works?" + urllib.parse.urlencode({
        "search": q, "per-page": 12, "filter": f"from_publication_date:{TAHUN_MIN}-01-01,type:article"})
    out = []
    for it in ambil(url)["results"]:
        src = (it.get("primary_location") or {}).get("source") or {}
        out.append({"sumber": "openalex", "doi": (it.get("doi") or "").replace("https://doi.org/", ""),
                    "judul": it.get("title") or "",
                    "penulis": [a["author"]["display_name"] for a in it.get("authorships", [])][:6],
                    "tahun": it.get("publication_year"), "jurnal": src.get("display_name", ""),
                    "penerbit": src.get("host_organization_name", "") or "", "sitasi": it.get("cited_by_count", 0),
                    "oa": (it.get("open_access") or {}).get("is_oa", False)})
    return out


def doaj(q):
    url = f"https://doaj.org/api/search/articles/{urllib.parse.quote(q)}?pageSize=12"
    out = []
    for it in ambil(url).get("results", []):
        b = it.get("bibjson", {})
        doi = next((i["id"] for i in b.get("identifier", []) if i.get("type") == "doi"), "")
        t = b.get("year")
        out.append({"sumber": "doaj", "doi": doi, "judul": b.get("title", ""),
                    "penulis": [a.get("name", "") for a in b.get("author", [])][:6],
                    "tahun": int(t) if str(t).isdigit() else None,
                    "jurnal": (b.get("journal") or {}).get("title", ""),
                    "penerbit": (b.get("journal") or {}).get("publisher", ""), "sitasi": 0})
    return out


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    MENTAH.mkdir(exist_ok=True)
    for topik in sys.argv[1:] or list(TOPIK):
        q = TOPIK[topik]
        print(f"\n## {topik} :: {q}")
        for nama, fn in (("crossref", crossref), ("openalex", openalex), ("doaj", doaj)):
            try:
                hasil = fn(q)
            except Exception as e:
                print(f"  [{nama}] GAGAL: {type(e).__name__}: {e}")
                continue
            (MENTAH / f"{topik}.{nama}.json").write_text(json.dumps(hasil, indent=1, ensure_ascii=False), encoding="utf-8")
            for r in hasil:
                if not r["tahun"] or r["tahun"] < TAHUN_MIN:
                    continue
                pen = r["penulis"][0] if r["penulis"] else "?"
                print(f"  [{nama[:2]}] {r['tahun']} c={r['sitasi']:<4} {r['doi'] or '-':<36} {pen[:18]:<18}| {r['judul'][:70]} || {r['jurnal'][:40]}")
            time.sleep(1)


if __name__ == "__main__":
    main()
