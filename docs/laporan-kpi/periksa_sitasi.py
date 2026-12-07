"""Pemeriksaan otomatis sitasi dan Daftar Pustaka IEEE (Tugas E.6)."""
import json
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REFS_PATH = HERE / "referensi" / "terverifikasi.json"
WEB_PATH = HERE / "referensi" / "referensi_web.json"
NASKAH = HERE / "naskah"


def main():
    refs = json.loads(REFS_PATH.read_text(encoding="utf-8"))
    web_refs = json.loads(WEB_PATH.read_text(encoding="utf-8")) if WEB_PATH.exists() else []
    jurnal_keys = {r["key"] for r in refs}
    web_keys = {r["key"] for r in web_refs}

    # (a) Jumlah entri jurnal <= 20
    ok_count = len(refs) <= 20
    print(f"[a] Jumlah entri jurnal: {len(refs)} (batas <= 20) -> {'LULUS' if ok_count else 'GAGAL'}")

    # Kumpulkan semua sitasi [@kunci] dari bab1..bab5 (dan lampiran)
    cited = set()
    for md in sorted(NASKAH.glob("*.md")):
        txt = md.read_text(encoding="utf-8")
        for m in re.finditer(r"\[@([A-Za-z0-9_-]+)\]", txt):
            cited.add(m.group(1))

    cited_jurnal = {k for k in cited if not k.startswith("web-")}

    # (b) Tiap entri jurnal disitasi sedikitnya sekali
    uncited = sorted(jurnal_keys - cited_jurnal)
    ok_b = len(uncited) == 0
    print(f"[b] Entri jurnal tidak disitasi: {uncited if uncited else 'tidak ada'} -> {'LULUS' if ok_b else 'GAGAL'}")

    # (c) Tiap sitasi punya entri, dan tiap entri berformat IEEE lengkap
    orphan_cites = sorted(cited_jurnal - jurnal_keys)
    orphan_web = sorted({k for k in cited if k.startswith("web-")} - web_keys)
    ieee_errors = []
    for r in refs:
        k = r["key"]
        ieee = r.get("ieee", "")
        if not r.get("penulis"):
            ieee_errors.append(f"{k}: penulis kosong")
        if len(r.get("penulis", [])) > 6 and "et al." not in ieee:
            ieee_errors.append(f"{k}: >6 penulis tanpa et al.")
        if f"*{r.get('jurnal', '')}*" not in ieee:
            ieee_errors.append(f"{k}: nama jurnal tidak dicetak miring")
        if "vol." not in ieee:
            print(f"  [catatan] {k}: metadata sumber tidak mencantumkan vol.")
        if str(r.get("tahun", "")) not in ieee:
            ieee_errors.append(f"{k}: tahun tidak ada")
        if f"doi: {r.get('doi', '')}" not in ieee:
            ieee_errors.append(f"{k}: doi tidak ada")

    ok_c = not orphan_cites and not orphan_web and not ieee_errors
    print(f"[c] Sitasi jurnal yatim: {orphan_cites if orphan_cites else 'tidak ada'}")
    print(f"[c] Sitasi web yatim: {orphan_web if orphan_web else 'tidak ada'}")
    print(f"[c] Galat format IEEE: {ieee_errors if ieee_errors else 'tidak ada'} -> {'LULUS' if ok_c else 'GAGAL'}")

    return 0 if (ok_count and ok_b and ok_c) else 1


if __name__ == "__main__":
    sys.exit(main())
