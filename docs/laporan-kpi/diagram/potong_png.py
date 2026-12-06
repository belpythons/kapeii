"""Pangkas tepi putih gambar PNG diagram (sisakan 14 px logis)."""
import pathlib
from PIL import Image, ImageChops
for f in sorted((pathlib.Path(__file__).resolve().parent.parent / "gambar").glob("*.png")):
    if not f.name.startswith(("erd", "fod", "dfd", "bpmn", "arsitektur", "status", "uc")):
        continue
    im = Image.open(f).convert("RGB")
    bb = ImageChops.difference(im, Image.new("RGB", im.size, "white")).getbbox()
    m = 16
    box = (max(bb[0] - m, 0), max(bb[1] - m, 0), min(bb[2] + m, im.width), min(bb[3] + m, im.height))
    im.crop(box).save(f)
