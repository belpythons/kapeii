"""Kit diagram: satu model -> berkas .drawio (XML draw.io) dan SVG (untuk PNG).

Dibuat karena draw.io CLI tidak tersedia di lingkungan ini. SVG digambar dari
model yang sama dengan XML, sehingga PNG yang diekspor setara dengan isi .drawio.
Hanya pustaka standar Python.
"""

import html
import pathlib
from xml.sax.saxutils import escape

FS = 1.4
FONT = "Liberation Sans, Arial, Helvetica, sans-serif"
LEBAR_HURUF = 0.54  # perkiraan lebar rata-rata karakter terhadap ukuran huruf

WARNA = {
    "biru": ("#dae8fc", "#6c8ebf"),
    "hijau": ("#d5e8d4", "#82b366"),
    "kuning": ("#fff2cc", "#d6b656"),
    "merah": ("#f8cecc", "#b85450"),
    "ungu": ("#e1d5e7", "#9673a6"),
    "abu": ("#f5f5f5", "#666666"),
    "putih": ("#ffffff", "#333333"),
    "oranye": ("#ffe6cc", "#d79b00"),
}


def bungkus(teks, lebar_px, ukuran):
    """Pecah teks menjadi baris sesuai lebar (perkiraan). Baris baru eksplisit dihormati."""
    maks = max(3, int(lebar_px / (ukuran * LEBAR_HURUF)))
    hasil = []
    for para in str(teks).split("\n"):
        kata, baris = para.split(" "), ""
        for k in kata:
            cobaan = (baris + " " + k).strip()
            if len(cobaan) <= maks or not baris:
                baris = cobaan
            else:
                hasil.append(baris)
                baris = k
        hasil.append(baris)
    return hasil


class Page:
    def __init__(self, nama, judul="", lebar=1200, tinggi=800):
        self.nama, self.judul = nama, judul
        self.w, self.h = lebar, tinggi
        self.items = []  # urutan gambar
        self.geo = {}
        self._n = 1

    def _id(self, id=None):
        if id:
            return id
        self._n += 1
        return f"{self.nama.replace(' ', '_')}-{self._n}"

    # ---- bentuk -----------------------------------------------------------
    def box(self, x, y, w, h, teks, bentuk="rect", warna="putih", tebal=False, ukuran=12,
            rata="center", putus=False, id=None, garis=None, valign="middle"):
        id = self._id(id)
        self.geo[id] = (x, y, w, h, bentuk)
        self.items.append(dict(t="box", id=id, x=x, y=y, w=w, h=h, teks=teks, bentuk=bentuk, warna=warna,
                               tebal=tebal, ukuran=ukuran, rata=rata, putus=putus, garis=garis, valign=valign))
        return id

    def label(self, x, y, w, h, teks, ukuran=12, tebal=False, rata="left", warna_teks="#333333", id=None):
        id = self._id(id)
        self.items.append(dict(t="label", id=id, x=x, y=y, w=w, h=h, teks=teks, ukuran=ukuran, tebal=tebal,
                               rata=rata, warna_teks=warna_teks))
        return id

    def lajur(self, x, y, w, h, judul, warna="abu", id=None, tinggi_judul=30, rata="center"):
        id = self._id(id)
        self.items.append(dict(t="lajur", id=id, x=x, y=y, w=w, h=h, judul=judul, warna=warna, th=tinggi_judul, rata=rata))
        return id

    def aktor(self, x, y, nama, id=None):
        id = self._id(id)
        self.geo[id] = (x, y, 40, 70, "aktor")
        self.items.append(dict(t="aktor", id=id, x=x, y=y, nama=nama))
        return id

    def tabel(self, x, y, nama, kolom, warna="biru", lebar=300, id=None, sorot=()):
        """kolom: [(nama, tipe, tanda)], tanda: 'PK', 'FK', 'PK,FK' atau ''."""
        id = self._id(id or nama)
        th, bh = 26, 18
        h = th + bh * len(kolom)
        self.geo[id] = (x, y, lebar, h, "tabel")
        self.items.append(dict(t="tabel", id=id, x=x, y=y, w=lebar, h=h, nama=nama, kolom=kolom, warna=warna,
                               th=th, bh=bh, sorot=set(sorot)))
        return id

    # ---- penghubung -------------------------------------------------------
    def jangkar(self, id, sisi, frac=0.5):
        x, y, w, h, b = self.geo[id]
        if b in ("ellipse", "diamond", "aktor"):
            frac = 0.5
        return {"t": (x + w * frac, y), "b": (x + w * frac, y + h),
                "l": (x, y + h * frac), "r": (x + w, y + h * frac)}[sisi]

    def edge(self, a, b, teks="", sa=None, ta=None, fa=0.5, fb=0.5, via=None, putus=False,
             panah="end", er=None, warna="#333333", ukuran=11, offset_label=(0, 0)):
        """panah: end|none|both. er=(ujung_a, ujung_b) dgn nilai '1','N','0N' untuk ERD."""
        xa, ya, wa, ha, _ = self.geo[a]
        xb, yb, wb, hb, _ = self.geo[b]
        ca, cb = (xa + wa / 2, ya + ha / 2), (xb + wb / 2, yb + hb / 2)
        dx, dy = cb[0] - ca[0], cb[1] - ca[1]
        if sa is None:
            sa = ("b" if dy > 0 else "t") if abs(dy) * (wa + wb) >= abs(dx) * (ha + hb) * 0.6 else ("r" if dx > 0 else "l")
        if ta is None:
            ta = {"t": "b", "b": "t", "l": "r", "r": "l"}[sa]
        p0, p1 = self.jangkar(a, sa, fa), self.jangkar(b, ta, fb)
        if via:
            pts = [p0] + list(via) + [p1]
        elif sa in "tb" and ta in "tb":
            if abs(p0[0] - p1[0]) < 1:
                pts = [p0, p1]
            else:
                my = (p0[1] + p1[1]) / 2
                pts = [p0, (p0[0], my), (p1[0], my), p1]
        elif sa in "lr" and ta in "lr":
            if abs(p0[1] - p1[1]) < 1:
                pts = [p0, p1]
            else:
                mx = (p0[0] + p1[0]) / 2
                pts = [p0, (mx, p0[1]), (mx, p1[1]), p1]
        elif sa in "tb":  # keluar vertikal, masuk horizontal
            pts = [p0, (p0[0], p1[1]), p1]
        else:
            pts = [p0, (p1[0], p0[1]), p1]
        self.items.append(dict(t="edge", id=self._id(), a=a, b=b, sa=sa, ta=ta, fa=fa, fb=fb, pts=pts, teks=teks,
                               putus=putus, panah=panah, er=er, warna=warna, ukuran=ukuran, off=offset_label))

    # ---- pemadatan ruang kosong ------------------------------------------
    def _ekor(self, ax):
        """Pangkas bagian kosong di ujung lajur sepanjang sumbu ax (0=x, 1=y); geser semua yang berada sesudahnya."""
        k, wk = ("x", "w") if ax == 0 else ("y", "h")
        lajur = [it for it in self.items if it["t"] == "lajur"]
        rentang = sorted({(it[k], it[k] + it[wk]) for it in lajur}, reverse=True)
        for s, e in rentang:
            ujung = []
            for it in self.items:
                if it["t"] in ("lajur", "edge"):
                    continue
                if it["t"] == "aktor":
                    a, b = it[k], it[k] + (40 if ax == 0 else 95)
                else:
                    a, b = it[k], it[k] + it[wk]
                if s <= (a + b) / 2 <= e:
                    ujung.append(b)
            if not ujung:
                continue
            baru = max(ujung) + 24
            d = e - baru
            if d < 2:
                continue
            for it in self.items:
                if it["t"] == "edge":
                    pts = []
                    for q in it["pts"]:
                        v = q[ax]
                        v = v - d if v >= e - 0.5 else (baru if v > baru else v)
                        pts.append((v, q[1]) if ax == 0 else (q[0], v))
                    it["pts"] = pts
                elif it["t"] == "lajur" and it[k] == s and it[k] + it[wk] == e:
                    it[wk] -= d
                elif it[k] >= e - 0.5:
                    it[k] -= d
            if ax == 0:
                self.w -= d
            else:
                self.h -= d

    def kompak(self, gap=21):
        self._ekor(0)
        self._ekor(1)
        self._kompak(gap)

    def _kompak(self, gap=21):
        """Kecilkan pita kosong (tanpa bentuk/teks) pada sumbu x dan y menjadi `gap`; ukuran huruf tetap."""
        rect = []
        for it in self.items:
            if it["t"] in ("box", "label", "tabel"):
                rect.append((it["x"], it["y"], it["x"] + it["w"], it["y"] + it["h"]))
            elif it["t"] == "aktor":
                rect.append((it["x"] - 30, it["y"], it["x"] + 70, it["y"] + 95))
            elif it["t"] == "lajur":
                rect.append((it["x"], it["y"], it["x"] + it["w"], it["y"] + it["th"], "lajur"))
            elif it["t"] == "edge" and it["teks"]:
                pts = it["pts"]
                best, bl = 0, 0
                for i in range(len(pts) - 1):
                    l = abs(pts[i + 1][0] - pts[i][0]) + abs(pts[i + 1][1] - pts[i][1])
                    if l > bl:
                        best, bl = i, l
                mx = (pts[best][0] + pts[best + 1][0]) / 2 + it["off"][0]
                my = (pts[best][1] + pts[best + 1][1]) / 2 + it["off"][1]
                baris = bungkus(it["teks"], 150, it["ukuran"] * FS)
                wl = max(len(b) for b in baris) * it["ukuran"] * FS * LEBAR_HURUF + 8
                hl = len(baris) * it["ukuran"] * FS * 1.25 + 4
                rect.append((mx - wl / 2, my - hl / 2, mx + wl / 2, my + hl / 2))

        def peta(ax):
            iv = sorted((r[ax], r[ax + 2]) for r in rect if not (ax == 0 and len(r) == 5))
            gaps, cur = [], None
            for a, b in iv:
                if cur is None:
                    cur = [a, b]
                elif a > cur[1]:
                    gaps.append((cur[1], a)); cur = [a, b]
                else:
                    cur[1] = max(cur[1], b)
            gaps = [(a, b) for a, b in gaps if b - a > gap]
            def f(v):
                s = 0.0
                for a, b in gaps:
                    if v >= b:
                        s += (b - a) - gap
                    elif v > a:
                        s += (v - a) * (1 - gap / (b - a))
                return v - s
            return f
        fx, fy = peta(0), peta(1)
        for it in self.items:
            if it["t"] == "edge":
                it["pts"] = [(fx(px), fy(py)) for px, py in it["pts"]]
                continue
            x0, y0 = it["x"], it["y"]
            if "w" in it:
                it["w"] = fx(x0 + it["w"]) - fx(x0)
            if "h" in it:
                it["h"] = fy(y0 + it["h"]) - fy(y0)
            it["x"], it["y"] = fx(x0), fy(y0)
        for k, (x, y, w, h, b) in list(self.geo.items()):
            self.geo[k] = (fx(x), fy(y), fx(x + w) - fx(x), fy(y + h) - fy(y), b)
        self.w, self.h = int(fx(self.w)) + 1, int(fy(self.h)) + 1

    # ---- keluaran ---------------------------------------------------------
    def ke_drawio(self, idx):
        c = [f'<mxCell id="0"/>', f'<mxCell id="1" parent="0"/>']
        z = 10

        def gaya_warna(w, garis=None):
            f, s = WARNA[w]
            return f"fillColor={f};strokeColor={garis or s};"

        for it in self.items:
            t = it["t"]
            if t == "box":
                b = it["bentuk"]
                base = {"rect": "rounded=0;", "round": "rounded=1;arcSize=18;", "ellipse": "ellipse;",
                        "diamond": "rhombus;", "datastore": "shape=partialRectangle;top=1;bottom=1;left=0;right=0;",
                        "lingkar": "ellipse;aspect=fixed;"}[b]
                st = (base + "whiteSpace=wrap;html=1;" + gaya_warna(it["warna"], it["garis"]) +
                      f"fontSize={(it['ukuran']*FS)};align={it['rata']};verticalAlign={it['valign']};" +
                      ("fontStyle=1;" if it["tebal"] else "") + ("dashed=1;" if it["putus"] else "") +
                      ("spacingLeft=6;" if it["rata"] == "left" else ""))
                teks = escape(it["teks"]).replace("\n", "<br>")
                c.append(f'<mxCell id="{it["id"]}" value="{teks}" style="{st}" vertex="1" parent="1">'
                         f'<mxGeometry x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["h"]}" as="geometry"/></mxCell>')
            elif t == "label":
                st = (f"text;html=1;whiteSpace=wrap;strokeColor=none;fillColor=none;align={it['rata']};verticalAlign=middle;"
                      f"fontSize={(it['ukuran']*FS)};fontColor={it['warna_teks']};" + ("fontStyle=1;" if it["tebal"] else ""))
                c.append(f'<mxCell id="{it["id"]}" value="{escape(it["teks"]).replace(chr(10), "<br>")}" style="{st}" vertex="1" parent="1">'
                         f'<mxGeometry x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["h"]}" as="geometry"/></mxCell>')
            elif t == "lajur":
                st = ("swimlane;html=1;horizontal=1;startSize=%d;" % it["th"]) + gaya_warna(it["warna"]) + "fontStyle=1;fontSize=17;swimlaneFillColor=#ffffff;"
                c.append(f'<mxCell id="{it["id"]}" value="{escape(it["judul"])}" style="{st}" vertex="1" parent="1">'
                         f'<mxGeometry x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["h"]}" as="geometry"/></mxCell>')
            elif t == "aktor":
                st = "shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;outlineConnect=0;fontSize=16;"
                c.append(f'<mxCell id="{it["id"]}" value="{escape(it["nama"]).replace(chr(10), "<br>")}" style="{st}" vertex="1" parent="1">'
                         f'<mxGeometry x="{it["x"]}" y="{it["y"]}" width="40" height="70" as="geometry"/></mxCell>')
            elif t == "tabel":
                f, s = WARNA[it["warna"]]
                st = (f"swimlane;fontStyle=1;childLayout=stackLayout;horizontal=1;startSize={it['th']};horizontalStack=0;"
                      f"resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginBottom=0;html=1;fillColor={f};strokeColor={s};fontSize=16;")
                c.append(f'<mxCell id="{it["id"]}" value="{escape(it["nama"])}" style="{st}" vertex="1" parent="1">'
                         f'<mxGeometry x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["h"]}" as="geometry"/></mxCell>')
                for i, (kn, kt, tanda) in enumerate(it["kolom"]):
                    pk = "PK" in tanda
                    teks = (tanda.replace(",", ",") + "  " if tanda else "") + kn
                    sty = ("text;html=1;strokeColor=none;fillColor=#ffffff;align=left;verticalAlign=middle;spacingLeft=4;"
                           "whiteSpace=wrap;overflow=hidden;fontSize=13;" + ("fontStyle=1;" if pk else ""))
                    sty2 = ("text;html=1;strokeColor=none;fillColor=#ffffff;align=right;verticalAlign=middle;spacingRight=4;"
                            "whiteSpace=wrap;overflow=hidden;fontSize=13;fontColor=#666666;")
                    lw = int(it["w"] * 0.62)
                    c.append(f'<mxCell id="{it["id"]}-k{i}" value="{escape(teks)}" style="{sty}" vertex="1" parent="{it["id"]}">'
                             f'<mxGeometry y="{it["th"] + i * it["bh"]}" width="{lw}" height="{it["bh"]}" as="geometry"/></mxCell>')
                    c.append(f'<mxCell id="{it["id"]}-t{i}" value="{escape(kt)}" style="{sty2}" vertex="1" parent="{it["id"]}">'
                             f'<mxGeometry x="{lw}" y="{it["th"] + i * it["bh"]}" width="{it["w"] - lw}" height="{it["bh"]}" as="geometry"/></mxCell>')
            elif t == "edge":
                ea, eb = "none", "none"
                if it["er"]:
                    m = {"1": "ERmandOne", "N": "ERmany", "0N": "ERzeroToMany", "01": "ERzeroToOne"}
                    ea, eb = m[it["er"][0]], m[it["er"][1]]
                else:
                    if it["panah"] in ("end", "both"):
                        eb = "block"
                    if it["panah"] == "both":
                        ea = "block"
                ex = {"t": (0, 0), "b": (0, 1), "l": (1, 0), "r": (1, 1)}  # tak dipakai
                sx = {"t": (it["fa"], 0), "b": (it["fa"], 1), "l": (0, it["fa"]), "r": (1, it["fa"])}[it["sa"]]
                tx = {"t": (it["fb"], 0), "b": (it["fb"], 1), "l": (0, it["fb"]), "r": (1, it["fb"])}[it["ta"]]
                st = (f"edgeStyle=none;html=1;rounded=0;endArrow={eb};startArrow={ea};endFill=1;startFill=1;"
                      f"exitX={sx[0]};exitY={sx[1]};entryX={tx[0]};entryY={tx[1]};exitPerimeter=0;entryPerimeter=0;"
                      f"strokeColor={it['warna']};fontSize={(it['ukuran']*FS)};labelBackgroundColor=#ffffff;" + ("dashed=1;" if it["putus"] else ""))
                mid = it["pts"][1:-1]
                pts = "".join(f'<mxPoint x="{p[0]:.0f}" y="{p[1]:.0f}"/>' for p in mid)
                arr = f'<Array as="points">{pts}</Array>' if mid else ""
                c.append(f'<mxCell id="{it["id"]}" value="{escape(it["teks"])}" style="{st}" edge="1" parent="1" source="{it["a"]}" target="{it["b"]}">'
                         f'<mxGeometry relative="1" as="geometry">{arr}</mxGeometry></mxCell>')
        body = "".join(c)
        return (f'<diagram id="p{idx}" name="{escape(self.nama)}"><mxGraphModel dx="1200" dy="800" grid="1" gridSize="10" guides="1" '
                f'tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="{self.w}" pageHeight="{self.h}" '
                f'math="0" shadow="0"><root>{body}</root></mxGraphModel></diagram>')

    def ke_svg(self):
        o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.w}" height="{self.h}" viewBox="0 0 {self.w} {self.h}" '
             f'font-family="{FONT}">',
             '<defs><marker id="pn" markerWidth="10" markerHeight="8" refX="9" refY="4" orient="auto" markerUnits="userSpaceOnUse">'
             '<path d="M0,0 L10,4 L0,8 z" fill="#333"/></marker>'
             '<marker id="pm" markerWidth="10" markerHeight="8" refX="1" refY="4" orient="auto-start-reverse" markerUnits="userSpaceOnUse">'
             '<path d="M0,0 L10,4 L0,8 z" fill="#333"/></marker></defs>',
             f'<rect width="{self.w}" height="{self.h}" fill="#ffffff"/>']
        if self.judul and False:
            o.append(f'<text x="20" y="26" font-size="{16*FS:.0f}" font-weight="bold" fill="#222">{escape(self.judul)}</text>')

        def teks_blok(x, y, w, h, teks, ukuran, tebal, rata, valign="middle", warna="#222"):
            baris = bungkus(teks, w - 10, ukuran)
            lh = ukuran * 1.25
            tot = lh * len(baris)
            y0 = y + (h - tot) / 2 if valign == "middle" else y + 4
            anchor = {"center": "middle", "left": "start", "right": "end"}[rata]
            tx = {"center": x + w / 2, "left": x + 6, "right": x + w - 6}[rata]
            s = ""
            for i, b in enumerate(baris):
                s += (f'<text x="{tx:.1f}" y="{y0 + lh * (i + 0.8):.1f}" font-size="{ukuran}" text-anchor="{anchor}" '
                      f'fill="{warna}"' + (' font-weight="bold"' if tebal else '') + f'>{escape(b)}</text>')
            return s

        for it in self.items:
            t = it["t"]
            if t == "lajur":
                f, s = WARNA[it["warna"]]
                o.append(f'<rect x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["h"]}" fill="#fff" stroke="{s}"/>')
                o.append(f'<rect x="{it["x"]}" y="{it["y"]}" width="{it["w"]}" height="{it["th"]}" fill="{f}" stroke="{s}"/>')
                o.append(teks_blok(it["x"], it["y"], it["w"], it["th"], it["judul"], 13*FS, True, it.get("rata", "center")))
        for it in self.items:
            t = it["t"]
            if t == "box":
                f, s = WARNA[it["warna"]]
                s = it["garis"] or s
                x, y, w, h = it["x"], it["y"], it["w"], it["h"]
                da = ' stroke-dasharray="6 4"' if it["putus"] else ""
                b = it["bentuk"]
                if b == "rect":
                    o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{f}" stroke="{s}"{da}/>')
                elif b == "round":
                    o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{min(w, h) * 0.18:.0f}" fill="{f}" stroke="{s}"{da}/>')
                elif b in ("ellipse", "lingkar"):
                    o.append(f'<ellipse cx="{x + w / 2}" cy="{y + h / 2}" rx="{w / 2}" ry="{h / 2}" fill="{f}" stroke="{s}"{da}/>')
                elif b == "diamond":
                    o.append(f'<polygon points="{x + w / 2},{y} {x + w},{y + h / 2} {x + w / 2},{y + h} {x},{y + h / 2}" fill="{f}" stroke="{s}"{da}/>')
                elif b == "datastore":
                    o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{f}" stroke="none"/>'
                             f'<line x1="{x}" y1="{y}" x2="{x + w}" y2="{y}" stroke="{s}"/><line x1="{x}" y1="{y + h}" x2="{x + w}" y2="{y + h}" stroke="{s}"/>')
                tw = w * (0.72 if b in ("diamond", "ellipse") else 1)
                tx = x + (w - tw) / 2
                o.append(teks_blok(tx, y, tw, h, it["teks"], (it["ukuran"]*FS), it["tebal"], it["rata"], it["valign"]))
            elif t == "label":
                o.append(teks_blok(it["x"], it["y"], it["w"], it["h"], it["teks"], (it["ukuran"]*FS), it["tebal"], it["rata"], warna=it["warna_teks"]))
            elif t == "aktor":
                x, y = it["x"], it["y"]
                cx = x + 20
                o.append(f'<circle cx="{cx}" cy="{y + 8}" r="8" fill="#fff" stroke="#333"/>'
                         f'<line x1="{cx}" y1="{y + 16}" x2="{cx}" y2="{y + 42}" stroke="#333"/>'
                         f'<line x1="{x}" y1="{y + 26}" x2="{x + 40}" y2="{y + 26}" stroke="#333"/>'
                         f'<line x1="{cx}" y1="{y + 42}" x2="{x + 4}" y2="{y + 62}" stroke="#333"/>'
                         f'<line x1="{cx}" y1="{y + 42}" x2="{x + 36}" y2="{y + 62}" stroke="#333"/>')
                o.append(teks_blok(x - 30, y + 62, 100, 28, it["nama"], 12*FS, False, "center", valign="top"))
            elif t == "tabel":
                f, s = WARNA[it["warna"]]
                x, y, w = it["x"], it["y"], it["w"]
                o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{it["h"]}" fill="#fff" stroke="{s}"/>')
                o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{it["th"]}" fill="{f}" stroke="{s}"/>')
                o.append(teks_blok(x, y, w, it["th"], it["nama"], 12*FS, True, "center"))
                lw = w * 0.62
                for i, (kn, kt, tanda) in enumerate(it["kolom"]):
                    yy = y + it["th"] + i * it["bh"]
                    if i % 2:
                        o.append(f'<rect x="{x}" y="{yy}" width="{w}" height="{it["bh"]}" fill="#f7f7f7"/>')
                    pk = "PK" in tanda
                    tt = (tanda + "  " if tanda else "") + kn
                    o.append(f'<text x="{x + 5}" y="{yy + 13}" font-size="{11*1.15:.0f}" fill="#222"' + (' font-weight="bold"' if pk else '') + f'>{escape(tt)}</text>')
                    o.append(f'<text x="{x + w - 5}" y="{yy + 13}" font-size="{10*1.15:.0f}" fill="#666" text-anchor="end">{escape(kt)}</text>')
                o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{it["h"]}" fill="none" stroke="{s}"/>')
        for it in self.items:
            if it["t"] != "edge":
                continue
            pts = it["pts"]
            da = ' stroke-dasharray="6 4"' if it["putus"] else ""
            mk = ""
            if not it["er"]:
                if it["panah"] in ("end", "both"):
                    mk += ' marker-end="url(#pn)"'
                if it["panah"] == "both":
                    mk += ' marker-start="url(#pm)"'
            d = "M" + " L".join(f"{p[0]:.1f},{p[1]:.1f}" for p in pts)
            o.append(f'<path d="{d}" fill="none" stroke="{it["warna"]}" stroke-width="1.3"{da}{mk}/>')
            if it["er"]:
                for (p, q, k) in ((pts[0], pts[1], it["er"][0]), (pts[-1], pts[-2], it["er"][1])):
                    o.append(_er_marker(p, q, k))
            if it["teks"]:
                # label di tengah segmen terpanjang
                best, bl = 0, 0
                for i in range(len(pts) - 1):
                    l = abs(pts[i + 1][0] - pts[i][0]) + abs(pts[i + 1][1] - pts[i][1])
                    if l > bl:
                        best, bl = i, l
                mx = (pts[best][0] + pts[best + 1][0]) / 2 + it["off"][0]
                my = (pts[best][1] + pts[best + 1][1]) / 2 + it["off"][1]
                baris = bungkus(it["teks"], 150, (it["ukuran"]*FS))
                wl = max(len(b) for b in baris) * (it["ukuran"]*FS) * LEBAR_HURUF + 8
                hl = len(baris) * (it["ukuran"]*FS) * 1.25 + 4
                o.append(f'<rect x="{mx - wl / 2:.1f}" y="{my - hl / 2:.1f}" width="{wl:.1f}" height="{hl:.1f}" fill="#fff" opacity="0.92"/>')
                for i, b in enumerate(baris):
                    o.append(f'<text x="{mx:.1f}" y="{my - hl / 2 + (i + 1) * (it["ukuran"]*FS) * 1.25:.1f}" font-size="{(it["ukuran"]*FS)}" '
                             f'text-anchor="middle" fill="#222">{escape(b)}</text>')
        o.append("</svg>")
        return "\n".join(o)


def _er_marker(p, q, kind):
    """Notasi crow's foot pada ujung p, arah menuju q."""
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = (dx * dx + dy * dy) ** 0.5 or 1
    ux, uy = dx / n, dy / n
    px, py = -uy, ux
    s = ""

    def ln(a, b, c, d):
        return f'<line x1="{a:.1f}" y1="{b:.1f}" x2="{c:.1f}" y2="{d:.1f}" stroke="#333" stroke-width="1.3"/>'
    if kind in ("N", "0N"):
        bx, by = p[0] + ux * 12, p[1] + uy * 12
        s += ln(bx, by, p[0] + px * 7, p[1] + py * 7) + ln(bx, by, p[0] - px * 7, p[1] - py * 7) + ln(bx, by, p[0], p[1])
        if kind == "0N":
            s += f'<circle cx="{p[0] + ux * 17:.1f}" cy="{p[1] + uy * 17:.1f}" r="4" fill="#fff" stroke="#333"/>'
    else:
        for k in (8, 12):
            cx, cy = p[0] + ux * k, p[1] + uy * k
            s += ln(cx + px * 6, cy + py * 6, cx - px * 6, cy - py * 6)
    return s


def simpan_drawio(berkas, halaman):
    isi = "".join(p.ke_drawio(i + 1) for i, p in enumerate(halaman))
    pathlib.Path(berkas).write_text(
        '<?xml version="1.0" encoding="UTF-8"?>\n<mxfile host="app.diagrams.net" agent="gen_diagram_kpi.py" version="24.0.0">'
        + isi + "</mxfile>\n", encoding="utf-8")


def simpan_svg(folder, halaman):
    folder = pathlib.Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    for p in halaman:
        (folder / f"{p.nama}.svg").write_text(p.ke_svg(), encoding="utf-8")
