"""Perbarui field Daftar Isi/Tabel/Gambar pada .docx lewat LibreOffice headless (UNO).
Pakai: python3 perbarui_toc_lo.py berkas.docx
"""
import os, subprocess, sys, time, pathlib
import uno
from com.sun.star.beans import PropertyValue

def pv(n, v):
    p = PropertyValue(); p.Name = n; p.Value = v; return p

def main(path):
    path = str(pathlib.Path(path).resolve())
    proc = subprocess.Popen(["soffice", "--headless", "--invisible", "--norestore",
                             "--accept=socket,host=localhost,port=2002;urp;"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        ctx = uno.getComponentContext()
        res = ctx.ServiceManager.createInstanceWithContext("com.sun.star.bridge.UnoUrlResolver", ctx)
        for _ in range(60):
            try:
                c = res.resolve("uno:socket,host=localhost,port=2002;urp;StarOffice.ComponentContext"); break
            except Exception:
                time.sleep(1)
        else:
            raise SystemExit("soffice tidak merespons")
        desk = c.ServiceManager.createInstanceWithContext("com.sun.star.frame.Desktop", c)
        doc = desk.loadComponentFromURL(uno.systemPathToFileUrl(path), "_blank", 0, (pv("Hidden", True),))
        idx = doc.getDocumentIndexes()
        for i in range(idx.getCount()):
            idx.getByIndex(i).update()
        doc.storeToURL(uno.systemPathToFileUrl(path), (pv("FilterName", "MS Word 2007 XML"),))
        print(f"  {idx.getCount()} indeks diperbarui lewat LibreOffice")
        doc.close(True)
    finally:
        proc.terminate()

if __name__ == "__main__":
    main(sys.argv[1])
