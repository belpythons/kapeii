"""Cetak metadata Crossref dan abstrak OpenAlex untuk daftar DOI (verifikasi relevansi).
Pakai: python3 abstrak.py DOI [DOI ...]   |   python3 abstrak.py -q "kueri" """
import json, sys, urllib.parse, urllib.request
UA = {"User-Agent": "LaporanKP-Pustaka/1.0"}
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=45).read())
def abstrak(w):
    ix = w.get("abstract_inverted_index") or {}
    pos = {}
    for k, v in ix.items():
        for p in v: pos[p] = k
    return " ".join(pos[i] for i in sorted(pos))
if sys.argv[1] == "-q":
    q = " ".join(sys.argv[2:])
    r = get("https://api.openalex.org/works?" + urllib.parse.urlencode({"search": q, "per-page": 10, "filter": "from_publication_date:2016-01-01,type:article"}))
    for w in r["results"]:
        s = (w.get("primary_location") or {}).get("source") or {}
        print(w["publication_year"], (w.get("doi") or "-").replace("https://doi.org/", ""), "|", (w["title"] or "")[:90], "||", s.get("display_name", "")[:40], "c=", w["cited_by_count"])
else:
    for d in sys.argv[1:]:
        try:
            r = get("https://api.openalex.org/works/doi:" + d)
            print("=" * 80); print(d, r["publication_year"], r["title"]); print(abstrak(r)[:900])
        except Exception as e:
            print(d, "GAGAL", e)
