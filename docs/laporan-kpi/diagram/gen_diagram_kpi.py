"""Pembangkit diagram Laporan KP KPI Portal.

    python gen_diagram_kpi.py     ->  ../KPI.drawio, ../KPI-LENGKAP.drawio, svg/*.svg
    node render_png.js            ->  ../gambar/*.png (skala 2)

Isi diagram ditarik dari: sql/11_elldev_schema.sql, 13_elldev_fk.sql, 14/16 (ERD),
serta controller/service di boot/src/main/java/com/badaklng/kpi (alur).
Hal yang tidak terbukti di kode tidak digambar.
"""

import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from ddl import baca_dump, spek  # noqa: E402
from kit import Page, simpan_drawio, simpan_svg  # noqa: E402

HERE = pathlib.Path(__file__).parent
T = baca_dump()


def tb(p, x, y, nama, w=300, warna="biru", hanya=None, id=None):
    return p.tabel(x, y, nama, spek(T, nama, hanya), warna=warna, lebar=w, id=id)


# ============================ ERD ===========================================

def erd0():
    p = Page("ERD-0 Peta Kelompok Tabel", "ERD-0. Peta kelompok tabel skema KPI (28 tabel pada basis data lokal)", 1300, 640)
    p.box(30, 60, 380, 250, "KPI inti (diwarisi)\n\nKPI_YEAR_T\nKPI_TARGET_T\nKPI_DOC_T\nKPI_DOC_HISTORY_T\nKPI_AUDIT_LOG_T\nKPI_SCHEMA_HISTORY\nKPI_HR_EMPLOYEE_T", "rect", "biru", valign="top", rata="left", tebal=False)
    p.box(450, 60, 380, 120, "Hak akses PIC (diwarisi)\n\nKPI_ACL_USER_T\nKPI_ACL_TARGET_T\nKPI_POSITION_ACL_T (fitur nonaktif)", "rect", "hijau", valign="top", rata="left")
    p.box(450, 210, 380, 100, "Pengajuan PIC (baru, sql/03)\n\nKPI_PIC_REQUEST_T\nKPI_PIC_REQUEST_D_T", "rect", "kuning", valign="top", rata="left")
    p.box(870, 60, 380, 110, "Capaian triwulan (baru, sql/14 dan 16)\n\nKPI_CAPAIAN_T", "rect", "kuning", valign="top", rata="left")
    p.box(870, 200, 380, 250, "Platform APP_* (pustaka com.badaklng:platform)\n\nAPP_USER, APP_ROLE, APP_USER_ROLE\nAPP_PAGE, APP_ROLE_PAGE\nAPP_MENU, APP_ROLE_MENU\nAPP_FILE, APP_PARAMETER, APP_CAT\nAPP_LOG, APP_ERROR, APP_AUDIT\nAPP_JOB, APP_MAIL", "rect", "abu", valign="top", rata="left")
    p.label(30, 340, 800, 150,
            "Hitungan: 7 tabel KPI inti + 3 hak akses + 2 pengajuan PIC + 1 capaian = 13 tabel KPI_*; ditambah 15 tabel APP_* = 28 tabel "
            "(kueri INFORMATION_SCHEMA pada skema H2 lokal). Warna kuning menandai tabel yang ditambahkan selama Kerja Praktek.\n\n"
            "Nama tabel pada basis data lama (BADAK_UTIL@XE) dan baru (KPI@ELLDEV) identik; yang berganti hanya instance dan schema (sql/DATABASE.md). "
            "Karena itu ERD sebelum tidak digambar terpisah.", 12)
    return p


def erd1():
    p = Page("ERD-1 Target dan Dokumen", "ERD-1. Target unit kerja, dokumen KPI, dan riwayat dokumen", 1420, 900)
    yr = tb(p, 30, 60, "KPI_YEAR_T", 300, "abu")
    tg = tb(p, 30, 330, "KPI_TARGET_T", 320, "biru")
    dc = tb(p, 500, 60, "KPI_DOC_T", 340, "hijau")
    af = tb(p, 1010, 60, "APP_FILE", 330, "abu")
    hs = tb(p, 500, 470, "KPI_DOC_HISTORY_T", 340, "kuning")
    p.edge(dc, tg, "FK KPI_DOC_FK_TARGET", sa="l", ta="r", fa=0.35, fb=0.3, er=("N", "1"))
    p.edge(dc, af, "FK KPI_DOC_FK_APPFILE", sa="r", ta="l", fa=0.2, fb=0.2, er=("N", "1"), offset_label=(30, -45))
    p.edge(hs, dc, "logis: DOC_ID (tanpa FK)", sa="t", ta="b", putus=True, er=("N", "1"))
    p.label(30, 580, 400, 120,
            "KPI_YEAR_T tidak direferensikan FK dan tidak dibaca kode mana pun (sql/DATABASE.md). "
            "Slot dokumen dijaga UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX): satu dokumen aktif per unit kerja per periode.", 11, rata="left")
    p.label(1010, 330, 340, 130,
            "STATUS 'A' aktif, 'D' terhapus (soft delete). Penggantian atau penghapusan mengarsipkan versi lama ke KPI_DOC_HISTORY_T "
            "(HIST_ACTION 'U' diganti, 'D' dihapus).", 11, rata="left")
    return p


def erd2():
    p = Page("ERD-2 PIC dan Capaian", "ERD-2. Hak PIC per unit kerja, capaian triwulan, dan sumber data karyawan", 1500, 700)
    au = tb(p, 30, 60, "KPI_ACL_USER_T", 300, "hijau")
    at = tb(p, 480, 60, "KPI_ACL_TARGET_T", 340, "hijau")
    tg = tb(p, 480, 360, "KPI_TARGET_T", 320, "biru",
            hanya={"KPI_YEAR", "TARGET_NAME", "ROW_LEVEL", "PARENT_TARGET", "DIVISION", "DISPLAY_ORDER", "ACTIVE"})
    cp = tb(p, 1000, 60, "KPI_CAPAIAN_T", 330, "kuning")
    pa = tb(p, 1000, 400, "KPI_POSITION_ACL_T", 330, "abu")
    hr = tb(p, 30, 440, "KPI_HR_EMPLOYEE_T", 300, "abu")
    p.edge(at, au, "FK USER, ON DELETE CASCADE", sa="l", ta="r", fa=0.4, fb=0.3, er=("N", "1"))
    p.edge(at, tg, "FK TARGET", sa="b", ta="t", fa=0.5, fb=0.5, er=("N", "1"))
    p.edge(cp, tg, "FK TARGET", sa="l", ta="r", fa=0.8, fb=0.25, er=("01", "1"))
    p.edge(pa, tg, "FK TARGET", sa="l", ta="r", fa=0.4, fb=0.75, er=("N", "1"))
    p.label(30, 355, 300, 80, "Hak PIC = baris ACTIVE='Y' dengan CAN_UPLOAD/CAN_DELETE. Cabut PIC = ACTIVE diubah 'N', baris tidak dihapus.", 11, rata="left")
    p.label(30, 680 - 20, 300, 20, "", 10)
    p.label(480, 520, 330, 100, "Ringkas: hanya kolom utama KPI_TARGET_T yang ditampilkan (daftar lengkap pada ERD-1). "
            "ROW_LEVEL: MAIN, SUB, SECTION.", 11, rata="left")
    p.label(1000, 360 - 10, 330, 30, "", 10)
    p.label(1000, 600, 340, 60, "KPI_POSITION_ACL_T: hak baca berbasis jabatan, fitur nonaktif (0 baris pada data lokal).", 11, rata="left")
    return p


def erd3():
    p = Page("ERD-3 Pengajuan PIC", "ERD-3. Pengajuan penanggungan unit kerja (Request PIC)", 1300, 560)
    rq = tb(p, 40, 70, "KPI_PIC_REQUEST_T", 340, "kuning")
    rd = tb(p, 520, 70, "KPI_PIC_REQUEST_D_T", 340, "kuning")
    at = tb(p, 520, 280, "KPI_ACL_TARGET_T", 340, "hijau", hanya={"USERNAME", "KPI_YEAR", "TARGET_NAME", "CAN_UPLOAD", "CAN_DELETE", "ACTIVE"})
    p.edge(rd, rq, "FK KPI_PIC_REQ_D_FK", sa="l", ta="r", fa=0.4, fb=0.3, er=("N", "1"))
    p.edge(rd, at, "disetujui: ditulis ke ACL (UPDATE lalu INSERT)", sa="b", ta="t", putus=True, panah="end")
    p.label(900, 70, 360, 330,
            "Aturan yang tertulis di skrip dan kode:\n\n"
            "1. STATUS: PENDING, APPROVED, REJECTED (CHECK).\n"
            "2. SELECTED 'Y'/'N': jejak yang diminta pengguna versus yang akhirnya disetujui admin.\n"
            "3. NOTIFIED 'N' pada penolakan memicu pop-up setelah login; 'Y' setelah dikonfirmasi.\n"
            "4. Sengaja tanpa FK ke KPI_TARGET_T: pengajuan berlaku lintas tahun (PK target memuat tahun); validasi di service.\n"
            "5. Hak hasil persetujuan ditulis pada setiap tahun yang memiliki target tersebut.", 11, rata="left")
    return p


def erd4():
    p = Page("ERD-4 Audit dan Platform", "ERD-4. Audit KPI dan tabel platform (relasi logis, tanpa FK fisik)", 1700, 860)
    au = tb(p, 30, 60, "KPI_AUDIT_LOG_T", 330, "kuning")
    sh = tb(p, 30, 500, "KPI_SCHEMA_HISTORY", 330, "abu")
    us = tb(p, 440, 60, "APP_USER", 280, "ungu")
    ur = tb(p, 800, 60, "APP_USER_ROLE", 240, "ungu")
    ro = tb(p, 1110, 60, "APP_ROLE", 260, "ungu")
    rp = tb(p, 1110, 330, "APP_ROLE_PAGE", 260, "ungu")
    pg = tb(p, 1440, 330, "APP_PAGE", 240, "ungu")
    rm = tb(p, 800, 330, "APP_ROLE_MENU", 240, "ungu")
    mn = tb(p, 800, 520, "APP_MENU", 270, "ungu")
    p.edge(ur, us, "USER_ID", sa="l", ta="r", fa=0.4, fb=0.3, putus=True, er=("N", "1"))
    p.edge(ur, ro, "ROLE_ID", sa="r", ta="l", fa=0.4, fb=0.3, putus=True, er=("N", "1"))
    p.edge(rp, ro, "ROLE_ID", sa="t", ta="b", fa=0.5, fb=0.5, putus=True, er=("N", "1"))
    p.edge(rp, pg, "PAGE_ID", sa="r", ta="l", putus=True, er=("N", "1"))
    p.edge(rm, ro, "ROLE_ID", sa="t", ta="r", via=[(920, 300), (1080, 300), (1080, 230)], putus=True, er=("N", "1"))
    p.edge(rm, mn, "MENU_ID", sa="b", ta="t", fa=0.5, fb=0.5, putus=True, er=("N", "1"))
    p.label(30, 392, 330, 60, "KPI_AUDIT_LOG_T mencatat unggah, hapus, dan perubahan capaian, termasuk yang ditolak (RESULT: OK, DENIED, ERROR). Tanpa FK.", 11, rata="left")
    p.label(440, 340, 330, 130, "Dump ELLDEV (sql/11, sql/13) tidak memuat satu pun FK pada tabel APP_*. "
            "Garis putus-putus adalah relasi logis berdasarkan nama kolom, bukan constraint basis data.", 11, rata="left")
    return p


# ============================ DFD / UC / ARSITEKTUR ==========================

def arsitektur():
    p = Page("ARSITEKTUR", "Arsitektur KPI Portal: sebelum (menurut dokumen dan keterangan pengguna) dan sesudah", 1500, 860)
    # sebelum
    p.lajur(20, 50, 420, 760, "Sebelum", "merah")
    p.box(60, 110, 340, 70, "Pengguna di jaringan WiFi kantor\n(unggah dan lihat dokumen)", "round", "putih")
    p.box(60, 230, 340, 90, "Portal KPI 8117 (WAR)\nidentitas: nomor badge dari field form\n(keterangan pengguna: terikat portal, tanpa batas unggah)", "rect", "merah", putus=True)
    p.box(60, 380, 340, 90, "Oracle 11g XE 10.10.1.187\nschema bersama BADAK_UTIL\n(MG_*, SPARK_*, SHEQ_*, KPI_*)", "datastore", "putih")
    p.edge("Sebelum-2", "Sebelum-3", "", panah="end") if False else None
    # sesudah
    p.lajur(480, 50, 1000, 760, "Sesudah: KPI Portal mandiri", "hijau")
    pub = p.box(520, 110, 200, 60, "Publik\n(dashboard, katalog)", "round", "putih")
    kar = p.box(740, 110, 200, 60, "Karyawan / PIC\n(login LDAP)", "round", "putih")
    adm = p.box(960, 110, 200, 60, "Administrator", "round", "putih")
    app = p.box(520, 230, 640, 300, "", "rect", "biru")
    p.label(530, 234, 620, 24, "Aplikasi Spring Boot (parent skeleton, Java 25, Boot 3.5.16, Tomcat tertanam)", 12, True)
    c = p.box(540, 270, 190, 70, "Controller (9)\nThymeleaf, PDF.js,\nkpi-viewer.js", "rect", "putih")
    s = p.box(755, 270, 190, 70, "Service (13)\nakses, dokumen, PIC,\ncapaian, audit", "rect", "putih")
    d = p.box(970, 270, 170, 70, "DAO (JdbcTemplate)\nKpiDao,\nKpiPicRequestDao", "rect", "putih")
    pl = p.box(540, 370, 600, 60, "Pustaka platform 2.0.0 (com.badaklng:platform): autentikasi, menu, role, halaman, parameter, antrean surel, log galat", "rect", "kuning")
    qz = p.box(540, 450, 270, 60, "Quartz: KpiYearRolloverJob (harian)", "rect", "putih")
    sec = p.box(830, 450, 310, 60, "Spring Security: chain publik (GET) + chain login", "rect", "putih")
    p.edge(c, s, "", sa="r", ta="l")
    p.edge(s, d, "", sa="r", ta="l")
    db = p.box(520, 600, 380, 100, "Oracle 19c EE 10.10.214.48\nschema khusus KPI@ELLDEV\nKPI_* dan APP_*", "datastore", "putih")
    ld = p.box(1000, 600, 160, 100, "LDAP\nrldapbtg.badaklng.com", "ellipse", "ungu")
    p.edge(pub, app, "", sa="b", ta="t", fa=0.5, fb=0.2)
    p.edge(kar, app, "", sa="b", ta="t", fa=0.5, fb=0.55)
    p.edge(adm, app, "", sa="b", ta="t", fa=0.5, fb=0.9)
    p.edge(app, db, "SQL", sa="b", ta="t", fa=0.25, fb=0.5, panah="both")
    p.edge(app, ld, "bind", sa="b", ta="t", fa=0.85, fb=0.5, panah="both")
    p.label(60, 520, 340, 200,
            "Catatan: gambar sisi 'Sebelum' hanya memuat yang tertulis di dokumen penulis (sql/DATABASE.md, Javadoc KpiAccessService) "
            "dan keterangan pengguna. Bentuk teknologi portal lama tidak diverifikasi (lihat Batasan).", 11, rata="left")
    return p


def dfd0():
    p = Page("DFD-0 Konteks", "DFD level 0: diagram konteks KPI Portal", 1300, 720)
    sis = p.box(480, 270, 340, 160, "0\nKPI Portal", "ellipse", "biru", tebal=True, ukuran=16)
    pub = p.box(60, 60, 200, 70, "Publik", "rect", "putih")
    pic = p.box(60, 280, 200, 70, "Karyawan / PIC", "rect", "putih")
    adm = p.box(60, 520, 200, 70, "Administrator", "rect", "putih")
    ld = p.box(1040, 90, 200, 70, "LDAP (rldapbtg)", "rect", "ungu")
    hr = p.box(1040, 310, 200, 70, "Data karyawan HR\n(snapshot)", "rect", "ungu")
    qz = p.box(1040, 520, 200, 70, "Penjadwal Quartz", "rect", "ungu")
    p.edge(pub, sis, "permintaan dashboard dan dokumen", sa="r", ta="l", fa=0.5, fb=0.0 + 0.5, via=[(300, 95), (300, 330)])
    p.edge(sis, pub, "", sa="t", ta="r", via=[(650, 95)], putus=True) if False else None
    p.edge(pic, sis, "kredensial, unggahan PDF, capaian, ajuan PIC", sa="r", ta="l", fa=0.35, fb=0.5, via=None)
    p.edge(sis, pic, "hasil, katalog, status ajuan", sa="l", ta="r", fa=0.7, fb=0.7, via=[(400, 340), (400, 331 + 18)]) if False else None
    p.edge(adm, sis, "keputusan ajuan, penambahan dan pelepasan PIC", sa="r", ta="b", via=[(650, 555)])
    p.edge(sis, ld, "bind kredensial", sa="r", ta="l", fa=0.3, fb=0.5, via=[(900, 330), (900, 125)], panah="both")
    p.edge(hr, sis, "data pegawai untuk pencarian PIC", sa="l", ta="r", fa=0.5, fb=0.5)
    p.edge(qz, sis, "pemicu rollover tahun harian", sa="l", ta="b", via=[(990, 555), (730, 555), (730, 428)])
    p.label(60, 660, 1100, 40, "Data store tidak ditampilkan pada level 0. Publik hanya membaca (GET); semua penulisan memerlukan sesi login.", 11)
    return p


def dfd1():
    p = Page("DFD-1 Sistem", "DFD level 1: proses utama KPI Portal", 1500, 1000)
    pub = p.box(30, 220, 160, 60, "Publik", "rect", "putih")
    pic = p.box(30, 380, 160, 60, "Karyawan / PIC", "rect", "putih")
    adm = p.box(30, 700, 160, 60, "Administrator", "rect", "putih")
    ld = p.box(1300, 80, 170, 60, "LDAP", "rect", "ungu")
    hr = p.box(1300, 700, 170, 60, "Data HR", "rect", "ungu")
    qz = p.box(1300, 900, 170, 60, "Quartz", "rect", "ungu")
    p1 = p.box(330, 60, 190, 100, "1.0\nAutentikasi dan\notorisasi", "ellipse", "biru")
    p2 = p.box(330, 200, 190, 100, "2.0\nTampilkan dashboard\ndan dokumen", "ellipse", "biru")
    p3 = p.box(330, 340, 190, 100, "3.0\nKelola dokumen\n(unggah, hapus)", "ellipse", "biru")
    p4 = p.box(330, 480, 190, 100, "4.0\nKelola capaian", "ellipse", "biru")
    p5 = p.box(330, 620, 190, 100, "5.0\nAjukan dan putuskan\nPIC", "ellipse", "biru")
    p6 = p.box(330, 760, 190, 100, "6.0\nKelola penanggungan\nPIC (admin)", "ellipse", "biru")
    p7 = p.box(330, 880, 190, 90, "7.0\nRollover tahun", "ellipse", "biru")
    d1 = p.box(760, 60, 250, 50, "D1  APP_USER, APP_ROLE", "datastore", "putih", rata="left")
    d2 = p.box(760, 190, 250, 50, "D2  KPI_TARGET_T", "datastore", "putih", rata="left")
    d3 = p.box(760, 320, 250, 50, "D3  KPI_DOC_T, KPI_DOC_HISTORY_T", "datastore", "putih", rata="left")
    d7 = p.box(760, 410, 250, 50, "D7  KPI_AUDIT_LOG_T", "datastore", "putih", rata="left")
    d5 = p.box(760, 500, 250, 50, "D5  KPI_CAPAIAN_T", "datastore", "putih", rata="left")
    d6 = p.box(760, 620, 250, 50, "D6  KPI_PIC_REQUEST_T/_D_T", "datastore", "putih", rata="left")
    d4 = p.box(760, 740, 250, 50, "D4  KPI_ACL_TARGET_T, KPI_ACL_USER_T", "datastore", "putih", rata="left")
    d8 = p.box(760, 850, 250, 50, "D8  KPI_HR_EMPLOYEE_T", "datastore", "putih", rata="left")
    # entitas -> proses
    p.edge(pic, p1, "kredensial", sa="r", ta="l", fa=0.1, via=[(250, 386), (250, 110)])
    p.edge(p1, ld, "bind", sa="r", ta="l", via=None, panah="both")
    p.edge(pub, p2, "buka dashboard", sa="r", ta="l")
    p.edge(pic, p3, "PDF, hapus", sa="r", ta="l", fa=0.4, fb=0.5)
    p.edge(pic, p4, "capaian TW", sa="r", ta="l", fa=0.8, fb=0.5, via=[(260, 420), (260, 530)])
    p.edge(pic, p5, "ajuan PIC", sa="b", ta="l", via=[(110, 670)])
    p.edge(adm, p5, "setujui / tolak", sa="r", ta="l", fa=0.2, fb=0.8, via=[(260, 712), (260, 700)])
    p.edge(adm, p6, "assign / cabut", sa="r", ta="l", fa=0.7, fb=0.5, via=[(260, 742), (260, 810)])
    p.edge(qz, p7, "jadwal harian", sa="l", ta="r", fa=0.5, fb=0.5, via=[(1100, 890), (1100, 925)]) if False else None
    p.edge(qz, p7, "jadwal harian", sa="l", ta="r", via=[(1150, 930), (1150, 925)])
    p.edge(hr, d8, "data pegawai", sa="l", ta="r", via=[(1100, 730), (1100, 875)]) if False else None
    p.edge(hr, d8, "snapshot", sa="l", ta="r", via=[(1100, 730), (1100, 875)])
    # proses <-> store
    p.edge(p1, d1, "", sa="r", ta="l", fa=0.5, fb=0.5, panah="both")
    p.edge(d2, p2, "", sa="l", ta="r", panah="end")
    p.edge(d3, p2, "", sa="l", ta="r", fa=0.3, fb=0.8, via=[(600, 335), (600, 278)])
    p.edge(p3, d3, "simpan", sa="r", ta="l", fa=0.35, fb=0.5)
    p.edge(p3, d7, "audit", sa="r", ta="l", fa=0.75, fb=0.5)
    p.edge(d4, p3, "cek ACL", sa="l", ta="b", via=[(600, 790), (600, 400), (520, 400)]) if False else None
    p.edge(p4, d5, "simpan", sa="r", ta="l")
    p.edge(d5, p2, "rollup capaian", sa="t", ta="r", via=[(885, 270)]) if False else None
    p.edge(p5, d6, "simpan ajuan", sa="r", ta="l")
    p.edge(p5, d4, "tulis hak (setuju)", sa="r", ta="l", fa=0.85, fb=0.25, via=[(580, 700), (580, 752)]) if False else None
    p.edge(p6, d4, "tulis hak", sa="r", ta="l", fa=0.4, fb=0.5)
    p.edge(p6, d8, "cari karyawan", sa="r", ta="l", fa=0.85, fb=0.5, via=[(640, 845), (640, 875)])
    p.edge(p7, d2, "salin target", sa="t", ta="l", via=None) if False else None
    p.label(1040, 220, 240, 330,
            "Aliran tambahan (tidak digambar agar terbaca):\n"
            "- 3.0 dan 4.0 membaca D4 (ACL) sebelum menyimpan\n"
            "- 5.0 menulis D4 saat ajuan disetujui\n"
            "- 4.0 mengisi D5, dibaca 2.0 sebagai rollup\n"
            "- 7.0 menyalin D2 dan D4 ke tahun berjalan\n"
            "- 2.0 membaca D5", 11, rata="left")
    return p


def uc():
    p = Page("UC-0 Ikhtisar", "Use case diagram KPI Portal", 1300, 1060)
    p.lajur(380, 50, 420, 980, "Sistem KPI Portal", "biru")
    daftar = [
        ("dash", "Lihat dashboard dan katalog dokumen"), ("buka", "Pratinjau dokumen (modal / sidebar)"),
        ("cap", "Lihat rollup capaian"), ("login", "Login (LDAP)"),
        ("ajuan", "Ajukan penanggungan PIC"), ("status", "Lihat status ajuan dan konfirmasi penolakan"),
        ("up", "Unggah / ganti dokumen KPI"), ("del", "Hapus dokumen KPI"), ("isi", "Isi capaian triwulan"),
        ("putus", "Setujui / tolak ajuan PIC"), ("kelola", "Tambah / cabut PIC"), ("cari", "Cari karyawan (HR)"),
        ("roll", "Rollover struktur tahun")]
    c = {}
    for i, (k, t) in enumerate(daftar):
        c[k] = p.box(450, 100 + i * 70, 280, 56, t, "ellipse", "putih", ukuran=11)
    pub = p.aktor(120, 100 + 1 * 70, "Publik")
    kar = p.aktor(120, 100 + 4 * 70, "Karyawan")
    pic = p.aktor(120, 100 + 7 * 70, "PIC")
    adm = p.aktor(120, 100 + 10 * 70, "Administrator")
    ld = p.aktor(1000, 100 + 3 * 70, "LDAP")
    qz = p.aktor(1000, 100 + 12 * 70, "Quartz")
    for a_, ks in ((pub, ["dash", "buka", "cap"]), (kar, ["login", "ajuan", "status"]),
                   (pic, ["up", "del", "isi"]), (adm, ["putus", "kelola", "cari"])):
        for k in ks:
            p.edge(a_, c[k], "", sa="r", ta="l", panah="none")
    p.edge(c["login"], ld, "bind", sa="r", ta="l", panah="none")
    p.edge(c["roll"], qz, "", sa="r", ta="l", panah="none")
    p.label(20, 880, 340, 120, "Karyawan yang memiliki penanggungan menjadi PIC. Administrator (ROLE_ADMIN/SYSADM) melewati pembatasan per unit kerja. "
            "Publik hanya membaca (GET); PIC dan Administrator juga memiliki use case Karyawan.", 11, rata="left")
    return p


# ============================ FLOW OF DOCUMENT ===============================

def _lanes(p, judul_list, x0=20, y0=50, h=900, lebar=None, jarak=10):
    xs = []
    x = x0
    for i, (jd, w, wr) in enumerate(judul_list):
        p.lajur(x, y0, w, h, jd, wr)
        xs.append((x, w))
        x += w + jarak
    return xs


def fod_unggah():
    p = Page("FOD-1 Unggah Dokumen", "Flow of document: unggah dokumen KPI oleh PIC", 1500, 1000)
    L = _lanes(p, [("PIC", 330, "kuning"), ("Aplikasi KPI Portal", 700, "biru"), ("Basis data Oracle", 400, "abu")], h=920)
    s0 = p.box(110, 90, 160, 44, "Mulai", "ellipse", "putih")
    s1 = p.box(70, 160, 240, 50, "Login, buka halaman Upload File", "round", "putih")
    s2 = p.box(70, 240, 240, 64, "Pilih tahun, unit kerja, periode, dan berkas PDF; kirim", "round", "putih")
    a1 = p.box(390, 240, 300, 64, "POST /doc/upload. Identitas diambil dari sesi, bukan dari form", "round", "biru")
    d1 = p.box(390, 340, 300, 90, "canUpload(unit, tahun)?\nADMIN atau ACL aktif", "diamond", "kuning")
    a2 = p.box(740, 350, 260, 72, "Audit DENIED / NO_ACL; pesan 'tidak punya akses'", "round", "merah")
    a3 = p.box(390, 470, 300, 64, "Validasi: slot valid, unit dikenal, berkas PDF (magic bytes), maks 30 MB", "round", "biru")
    d2 = p.box(390, 570, 300, 80, "Valid?", "diamond", "kuning")
    a4 = p.box(740, 578, 260, 64, "Pesan galat; tidak ada yang disimpan", "round", "merah")
    a5 = p.box(390, 690, 300, 64, "upsertDoc: simpan dokumen, arsipkan versi lama bila mengganti", "round", "hijau")
    b1 = p.box(1090, 680, 320, 84, "KPI_DOC_T (STATUS A)\nKPI_DOC_HISTORY_T (HIST_ACTION U)", "datastore", "putih")
    a6 = p.box(390, 800, 300, 64, "Audit OK, bersihkan cache dokumen, siapkan notifikasi sukses", "round", "hijau")
    b2 = p.box(1090, 790, 320, 64, "KPI_AUDIT_LOG_T", "datastore", "putih")
    s9 = p.box(70, 800, 240, 64, "Terima notifikasi: dokumen diunggah atau diganti", "round", "putih")
    p.edge(s0, s1, "", sa="b", ta="t")
    p.edge(s1, s2, "", sa="b", ta="t")
    p.edge(s2, a1, "", sa="r", ta="l")
    p.edge(a1, d1, "", sa="b", ta="t")
    p.edge(d1, a2, "tidak", sa="r", ta="l")
    p.edge(d1, a3, "ya", sa="b", ta="t")
    p.edge(a3, d2, "", sa="b", ta="t")
    p.edge(d2, a4, "tidak", sa="r", ta="l")
    p.edge(d2, a5, "ya", sa="b", ta="t")
    p.edge(a5, b1, "", sa="r", ta="l", fa=0.5, fb=0.5, via=[(720, 722), (720, 722)]) if False else None
    p.edge(a5, b1, "", sa="r", ta="l", panah="both")
    p.edge(a5, a6, "", sa="b", ta="t")
    p.edge(a6, b2, "", sa="r", ta="l")
    p.edge(a6, s9, "", sa="l", ta="r")
    p.edge(a2, s9, "", sa="b", ta="r", via=[(870, 470), (870, 900), (330, 900), (330, 850)], putus=True) if False else None
    p.label(740, 430, 260, 40, "pesan ditampilkan ke PIC", 10, rata="center")
    p.label(740, 646, 260, 40, "pesan ditampilkan ke PIC", 10, rata="center")
    return p


def fod_hapus():
    p = Page("FOD-2 Hapus Dokumen", "Flow of document: hapus dokumen KPI (soft delete)", 1400, 820)
    _lanes(p, [("PIC", 330, "kuning"), ("Aplikasi KPI Portal", 680, "biru"), ("Basis data Oracle", 360, "abu")], h=730)
    s0 = p.box(110, 90, 160, 44, "Mulai", "ellipse", "putih")
    s1 = p.box(70, 170, 240, 56, "Klik hapus pada dokumen di Dashboard atau Upload", "round", "putih")
    a1 = p.box(390, 170, 300, 56, "POST /doc/delete: baca metadata dokumen", "round", "biru")
    d0 = p.box(390, 260, 300, 80, "Ada dan STATUS bukan D?", "diamond", "kuning")
    a0 = p.box(730, 268, 250, 64, "Pesan 'dokumen tidak ditemukan'", "round", "merah")
    d1 = p.box(390, 380, 300, 90, "canDelete(unit, tahun)?\nADMIN atau ACL aktif", "diamond", "kuning")
    a2 = p.box(730, 390, 250, 70, "Audit DENIED / NO_ACL; pesan tidak punya akses", "round", "merah")
    a3 = p.box(390, 520, 300, 64, "softDeleteDoc: tandai terhapus, arsipkan isi ke riwayat", "round", "hijau")
    b1 = p.box(1060, 500, 310, 100, "KPI_DOC_T: STATUS = D\nKPI_DOC_HISTORY_T: HIST_ACTION = D", "datastore", "putih")
    a4 = p.box(390, 630, 300, 64, "Audit OK, bersihkan cache, notifikasi 'dokumen dihapus'", "round", "hijau")
    b2 = p.box(1060, 630, 310, 60, "KPI_AUDIT_LOG_T", "datastore", "putih")
    s9 = p.box(70, 630, 240, 64, "Terima notifikasi hasil", "round", "putih")
    p.edge(s0, s1, "", sa="b", ta="t")
    p.edge(s1, a1, "", sa="r", ta="l")
    p.edge(a1, d0, "", sa="b", ta="t")
    p.edge(d0, a0, "tidak", sa="r", ta="l")
    p.edge(d0, d1, "ya", sa="b", ta="t")
    p.edge(d1, a2, "tidak", sa="r", ta="l")
    p.edge(d1, a3, "ya", sa="b", ta="t")
    p.edge(a3, b1, "", sa="r", ta="l", panah="both")
    p.edge(a3, a4, "", sa="b", ta="t")
    p.edge(a4, b2, "", sa="r", ta="l")
    p.edge(a4, s9, "", sa="l", ta="r")
    return p


def fod_ajuan():
    p = Page("FOD-3 Request PIC", "Flow of document: Request PIC sampai persetujuan atau penolakan", 1600, 1100)
    _lanes(p, [("Karyawan", 360, "kuning"), ("Aplikasi KPI Portal", 740, "biru"), ("Administrator", 460, "hijau")], h=1020)
    k0 = p.box(110, 90, 160, 44, "Mulai", "ellipse", "putih")
    k1 = p.box(70, 160, 280, 64, "Buka /pic-request (belum memiliki unit kerja)", "round", "putih")
    k2 = p.box(70, 250, 280, 64, "Centang Direktorat / Department / Section; kirim", "round", "putih")
    a1 = p.box(420, 250, 340, 70, "submit: daftar tidak kosong, tidak ada ajuan PENDING, unit dikenal", "round", "biru")
    dv = p.box(420, 350, 340, 80, "Valid?", "diamond", "kuning")
    ae = p.box(800, 360, 260, 60, "Tolak: pesan galat ke karyawan", "round", "merah")
    a2 = p.box(420, 470, 340, 70, "Simpan KPI_PIC_REQUEST_T (PENDING) dan KPI_PIC_REQUEST_D_T", "round", "biru")
    m1 = p.box(1130, 470, 400, 64, "Buka /admin/request: tinjau ajuan PENDING", "round", "putih")
    md = p.box(1170, 570, 320, 90, "Setujui?", "diamond", "kuning")
    m2 = p.box(1130, 700, 400, 64, "Boleh mengurangi centang, tidak menambah; klik Setujui", "round", "putih")
    a3 = p.box(420, 700, 340, 90, "approve: tulis KPI_ACL_TARGET_T pada setiap tahun yang memuat unit; status APPROVED", "round", "hijau")
    m3 = p.box(1130, 810, 400, 64, "Isi alasan; klik Tolak", "round", "putih")
    a4 = p.box(420, 840, 340, 80, "reject: status REJECTED, alasan disimpan, NOTIFIED = N", "round", "merah")
    k3 = p.box(70, 700, 280, 64, "Dapat mengunggah dokumen dan mengisi capaian pada unit yang disetujui", "round", "hijau")
    k4 = p.box(70, 840, 280, 80, "Login berikutnya: pop-up penolakan beserta alasan; konfirmasi", "round", "merah")
    a5 = p.box(420, 960, 340, 56, "acknowledge: NOTIFIED = Y", "round", "putih")
    p.edge(k0, k1, "", sa="b", ta="t")
    p.edge(k1, k2, "", sa="b", ta="t")
    p.edge(k2, a1, "", sa="r", ta="l")
    p.edge(a1, dv, "", sa="b", ta="t")
    p.edge(dv, ae, "tidak", sa="r", ta="l")
    p.edge(dv, a2, "ya", sa="b", ta="t")
    p.edge(a2, m1, "", sa="r", ta="l")
    p.edge(m1, md, "", sa="b", ta="t")
    p.edge(md, m2, "ya", sa="b", ta="t")
    p.edge(md, m3, "tidak", sa="r", ta="r", via=[(1560, 615), (1560, 842)])
    p.edge(m2, a3, "", sa="l", ta="r", fa=0.5, fb=0.5)
    p.edge(m3, a4, "", sa="l", ta="r", fa=0.5, fb=0.5)
    p.edge(a3, k3, "", sa="l", ta="r")
    p.edge(a4, k4, "", sa="l", ta="r")
    p.edge(k4, a5, "", sa="b", ta="l", via=[(210, 988)])
    return p


def fod_pic_admin():
    p = Page("FOD-4 Kelola dan Lepas PIC", "Flow of document: penambahan dan pelepasan PIC oleh administrator", 1500, 1000)
    _lanes(p, [("Administrator", 360, "hijau"), ("Aplikasi KPI Portal", 700, "biru"), ("Basis data Oracle", 380, "abu")], h=920)
    s0 = p.box(110, 90, 160, 44, "Mulai", "ellipse", "putih")
    s1 = p.box(70, 160, 280, 60, "Buka /admin/pic: daftar PIC aktif", "round", "putih")
    a1 = p.box(430, 160, 320, 60, "roster: PIC aktif per username, tahun terbaru", "round", "biru")
    sd = p.box(70, 260, 280, 90, "Aksi?", "diamond", "kuning")
    s2 = p.box(70, 400, 280, 64, "Cari karyawan; pilih unit kerja; klik Assign", "round", "putih")
    a2 = p.box(430, 400, 320, 80, "search: HR (APP_PERSON) + akun terdaftar; hasil dibatasi di SQL", "round", "biru")
    a3 = p.box(430, 520, 320, 80, "assign: validasi unit terhadap taksonomi tahun terbaru; tulis hak ke semua tahun", "round", "hijau")
    b1 = p.box(1100, 500, 340, 70, "KPI_ACL_TARGET_T (UPDATE, lalu INSERT bila belum ada)", "datastore", "putih")
    s3 = p.box(70, 680, 280, 64, "Centang pasangan PIC dan unit; klik Cabut", "round", "putih")
    a4 = p.box(430, 680, 320, 90, "revoke / revoke-bulk: satu transaksi; ACTIVE diubah N pada semua tahun (bukan DELETE)", "round", "merah")
    b2 = p.box(1100, 690, 340, 70, "KPI_ACL_TARGET_T: ACTIVE = N", "datastore", "putih")
    s9 = p.box(70, 840, 280, 70, "PIC tidak lagi dapat unggah, hapus, atau isi capaian pada unit tersebut", "round", "merah")
    b3 = p.box(1100, 410, 340, 56, "KPI_HR_EMPLOYEE_T / APP_PERSON", "datastore", "putih")
    p.edge(s0, s1, "", sa="b", ta="t")
    p.edge(s1, a1, "", sa="r", ta="l")
    p.edge(s1, sd, "", sa="b", ta="t")
    p.edge(sd, s2, "tambah", sa="b", ta="t")
    p.edge(sd, s3, "cabut", sa="l", ta="l", via=[(40, 305), (40, 712)])
    p.edge(s2, a2, "", sa="r", ta="l")
    p.edge(a2, b3, "", sa="r", ta="l", fa=0.5, fb=0.5)
    p.edge(a2, a3, "", sa="b", ta="t")
    p.edge(a3, b1, "", sa="r", ta="l", panah="both")
    p.edge(s3, a4, "", sa="r", ta="l")
    p.edge(a4, b2, "", sa="r", ta="l", panah="both")
    p.edge(a4, s9, "", sa="b", ta="r", via=[(590, 875)]) if False else None
    p.edge(a4, s9, "", sa="l", ta="r", fa=0.9, fb=0.2, via=[(400, 760), (400, 855)]) if False else None
    p.edge(s3, s9, "", sa="b", ta="t")
    return p


def fod_capaian():
    p = Page("FOD-5 Capaian", "Flow of document: pengisian capaian triwulan dan rollup publik", 1500, 960)
    _lanes(p, [("PIC / Administrator", 330, "kuning"), ("Aplikasi KPI Portal", 700, "biru"), ("Basis data Oracle", 340, "abu"), ("Publik", 100, "putih")], h=880)
    s0 = p.box(100, 90, 160, 44, "Mulai", "ellipse", "putih")
    s1 = p.box(60, 160, 250, 56, "Buka /capaian, pilih tahun", "round", "putih")
    a1 = p.box(380, 160, 330, 70, "myRows: admin melihat semua unit aktif; PIC hanya unit miliknya", "round", "biru")
    s2 = p.box(60, 270, 250, 90, "Isi capaian TW1 sampai TW4 (85, 85%, 85,5; boleh di atas 100) dan tanggal Performance Dialogue", "round", "putih")
    a2 = p.box(380, 270, 330, 64, "POST /capaian/save", "round", "biru")
    d1 = p.box(380, 370, 330, 90, "canUpload(unit, tahun)?", "diamond", "kuning")
    a3 = p.box(750, 380, 240, 64, "Audit DENIED; pesan tidak punya akses", "round", "merah")
    a4 = p.box(380, 500, 330, 70, "Validasi persen: angka, tidak negatif; kosong disimpan sebagai kosong", "round", "biru")
    d2 = p.box(380, 610, 330, 80, "Valid?", "diamond", "kuning")
    a5 = p.box(750, 620, 240, 60, "Pesan galat validasi", "round", "merah")
    a6 = p.box(380, 730, 330, 64, "upsertCapaian; audit OK; notifikasi tersimpan", "round", "hijau")
    b1 = p.box(1085, 720, 310, 70, "KPI_CAPAIAN_T (satu baris per tahun dan unit)", "datastore", "putih")
    p.edge(s0, s1, "", sa="b", ta="t")
    p.edge(s1, a1, "", sa="r", ta="l")
    p.edge(s1, s2, "", sa="b", ta="t")
    p.edge(s2, a2, "", sa="r", ta="l")
    p.edge(a2, d1, "", sa="b", ta="t")
    p.edge(d1, a3, "tidak", sa="r", ta="l")
    p.edge(d1, a4, "ya", sa="b", ta="t")
    p.edge(a4, d2, "", sa="b", ta="t")
    p.edge(d2, a5, "tidak", sa="r", ta="l")
    p.edge(d2, a6, "ya", sa="b", ta="t")
    p.edge(a6, b1, "", sa="r", ta="l", panah="both")
    pb = p.box(1405, 400, 80, 120, "Tab Capaian di Dashboard", "round", "hijau", ukuran=10)
    p.edge(b1, pb, "rollup", sa="r", ta="b", via=[(1440, 755)]) if False else None
    p.edge(b1, pb, "", sa="t", ta="b", fa=0.9, fb=0.5, via=[(1355, 600), (1445, 600)]) if False else None
    p.label(1080, 520, 300, 120, "Dashboard menampilkan seluruh unit aktif tahun berjalan; kolom yang belum diisi tampil '-'.", 11, rata="left")
    return p


def fod_rollover():
    p = Page("FOD-6 Rollover Tahun", "Flow of document: rollover struktur tahun oleh penjadwal Quartz", 1400, 860)
    _lanes(p, [("Quartz", 300, "ungu"), ("KpiYearRolloverJob", 640, "biru"), ("Basis data Oracle", 380, "abu"), ("Administrator", 60, "hijau")], h=780)
    s0 = p.box(90, 90, 160, 44, "Jadwal harian\nKPI_YEAR_ROLLOVER", "ellipse", "putih", ukuran=10)
    j1 = p.box(350, 80, 300, 64, "Ambil tahun kalender berjalan", "round", "biru")
    d1 = p.box(350, 190, 300, 90, "KPI_TARGET_T tahun itu sudah ada?", "diamond", "kuning")
    j0 = p.box(700, 205, 240, 60, "Tidak melakukan apa-apa (idempoten)", "round", "putih")
    j2 = p.box(350, 330, 300, 70, "Cari tahun sumber: MAX(KPI_YEAR) lebih kecil dari tahun berjalan", "round", "biru")
    d2 = p.box(350, 450, 300, 80, "Ada tahun sumber?", "diamond", "kuning")
    j3 = p.box(700, 462, 240, 60, "Catat peringatan; selesai", "round", "merah")
    j4 = p.box(350, 580, 300, 80, "Salin KPI_TARGET_T dan KPI_ACL_TARGET_T (ACTIVE = Y); KPI_DOC_T tidak disalin", "round", "hijau")
    b1 = p.box(1000, 560, 360, 110, "INSERT ... SELECT\nKPI_TARGET_T (CREATED_BY SCHEDULER)\nKPI_ACL_TARGET_T (CREATED_BY SCHEDULER)", "datastore", "putih", ukuran=11)
    j5 = p.box(350, 710, 300, 50, "Catat jumlah baris ke log", "round", "putih")
    p.edge(s0, j1, "", sa="r", ta="l")
    p.edge(j1, d1, "", sa="b", ta="t")
    p.edge(d1, j0, "ya", sa="r", ta="l")
    p.edge(d1, j2, "tidak", sa="b", ta="t")
    p.edge(j2, d2, "", sa="b", ta="t")
    p.edge(d2, j3, "tidak", sa="r", ta="l")
    p.edge(d2, j4, "ya", sa="b", ta="t")
    p.edge(j4, b1, "", sa="r", ta="l", panah="both")
    p.edge(j4, j5, "", sa="b", ta="t")
    p.label(990, 120, 300, 150, "Dokumen tidak disalin: dokumen adalah bukti per tahun. PIC yang perlu diganti pada tahun baru diubah administrator lewat PIC Management.", 11, rata="left")
    return p


def fod_lihat():
    p = Page("FOD-7 Lihat Dokumen", "Flow of document: publik melihat dashboard dan mempratinjau dokumen", 1400, 860)
    _lanes(p, [("Publik / karyawan", 330, "kuning"), ("Aplikasi KPI Portal", 680, "biru"), ("Basis data Oracle", 360, "abu")], h=780)
    s0 = p.box(110, 90, 160, 44, "Mulai", "ellipse", "putih")
    s1 = p.box(70, 160, 240, 56, "Buka alamat aplikasi (/)", "round", "putih")
    a1 = p.box(390, 160, 300, 56, "KpiHomeFilter mengalihkan / ke /dashboard (tanpa login)", "round", "biru")
    s2 = p.box(70, 260, 240, 56, "Pilih tahun; buka tab dokumen atau capaian", "round", "putih")
    a2 = p.box(390, 260, 300, 70, "Dashboard menyusun pohon unit kerja (MAIN, SUB, SECTION) dengan slot dokumen per periode", "round", "biru")
    b1 = p.box(1065, 255, 310, 80, "KPI_TARGET_T, KPI_DOC_T, KPI_CAPAIAN_T", "datastore", "putih")
    s3 = p.box(70, 380, 240, 56, "Klik sebuah dokumen", "round", "putih")
    a3 = p.box(390, 380, 300, 70, "Viewer dibuka sebagai modal; PDF.js memuat berkas dari /api/kpi/file", "round", "biru")
    b2 = p.box(1065, 380, 310, 70, "KPI_DOC_T (isi dokumen, status A)", "datastore", "putih")
    s4 = p.box(70, 500, 240, 70, "Ubah ke sidebar atau atur lebar modal; tinjau dokumen lain", "round", "putih")
    a4 = p.box(390, 500, 300, 70, "kpi-viewer.js: mode modal atau drawer, pilihan tersimpan di peramban (localStorage)", "round", "hijau")
    s9 = p.box(70, 640, 240, 56, "Tutup viewer", "round", "putih")
    p.edge(s0, s1, "", sa="b", ta="t")
    p.edge(s1, a1, "", sa="r", ta="l")
    p.edge(a1, s2, "", sa="l", ta="t", via=[(190, 188)]) if False else None
    p.edge(s1, s2, "", sa="b", ta="t")
    p.edge(s2, a2, "", sa="r", ta="l")
    p.edge(a2, b1, "", sa="r", ta="l", panah="both")
    p.edge(s2, s3, "", sa="b", ta="t")
    p.edge(s3, a3, "", sa="r", ta="l")
    p.edge(a3, b2, "", sa="r", ta="l", panah="both")
    p.edge(s3, s4, "", sa="b", ta="t")
    p.edge(s4, a4, "", sa="r", ta="l")
    p.edge(s4, s9, "", sa="b", ta="t")
    return p


def status():
    p = Page("STATUS", "Diagram status: ajuan PIC, dokumen, dan penanggungan", 1400, 780)
    p.label(20, 50, 400, 24, "Ajuan PIC (KPI_PIC_REQUEST_T.STATUS)", 14, True)
    st = p.box(40, 120, 40, 40, "", "lingkar", "putih")
    pe = p.box(150, 110, 150, 60, "PENDING", "round", "kuning", tebal=True)
    ap = p.box(420, 60, 150, 60, "APPROVED", "round", "hijau", tebal=True)
    rj = p.box(420, 170, 150, 60, "REJECTED", "round", "merah", tebal=True)
    p.edge(st, pe, "submit", sa="r", ta="l")
    p.edge(pe, ap, "approve (admin)", sa="r", ta="l", fa=0.3, fb=0.5)
    p.edge(pe, rj, "reject (admin) + alasan", sa="r", ta="l", fa=0.7, fb=0.5)
    p.label(600, 160, 340, 80, "REJECTED dengan NOTIFIED = N memicu pop-up setelah login; konfirmasi mengubah NOTIFIED menjadi Y. Satu pengguna tidak dapat memiliki dua ajuan PENDING.", 11, rata="left")
    p.label(20, 300, 400, 24, "Dokumen (KPI_DOC_T.STATUS)", 14, True)
    st2 = p.box(40, 370, 40, 40, "", "lingkar", "putih")
    da = p.box(190, 360, 150, 60, "A (aktif)", "round", "hijau", tebal=True)
    dd = p.box(480, 360, 150, 60, "D (terhapus)", "round", "merah", tebal=True)
    p.edge(st2, da, "unggah", sa="r", ta="l")
    p.edge(da, dd, "hapus (soft delete)", sa="r", ta="l")
    p.edge(da, da, "ganti dokumen: versi lama ke riwayat", sa="t", ta="t", via=[(240, 320), (290, 320)]) if False else None
    p.label(190, 440, 520, 60, "Mengganti dokumen pada slot yang sama mengarsipkan versi lama ke KPI_DOC_HISTORY_T (U). Penghapusan mengarsipkan dengan D.", 11, rata="left")
    p.label(20, 540, 500, 24, "Penanggungan (KPI_ACL_TARGET_T.ACTIVE)", 14, True)
    st3 = p.box(40, 610, 40, 40, "", "lingkar", "putih")
    ay = p.box(190, 600, 150, 60, "ACTIVE = Y", "round", "hijau", tebal=True)
    an = p.box(480, 600, 150, 60, "ACTIVE = N", "round", "merah", tebal=True)
    p.edge(st3, ay, "approve / assign", sa="r", ta="l")
    p.edge(ay, an, "revoke (admin)", sa="r", ta="l", fa=0.3, fb=0.3)
    p.edge(an, ay, "assign ulang (UPDATE dulu)", sa="l", ta="r", fa=0.7, fb=0.7)
    return p



# ============================ BPMN & DFD-2 ===================================

def bpmn():
    p = Page("BPMN Proses KPI", "BPMN: proses pengelolaan dokumen dan capaian KPI pada KPI Portal", 1700, 860)
    p.lajur(20, 50, 1660, 240, "Karyawan / PIC", "kuning")
    p.lajur(20, 300, 1660, 240, "KPI Portal (sistem)", "biru")
    p.lajur(20, 550, 1660, 280, "Administrator", "hijau")
    s = p.box(50, 150, 50, 50, "", "lingkar", "putih")
    t1 = p.box(140, 140, 170, 70, "Login (LDAP)", "round", "putih")
    g1 = p.box(360, 130, 150, 90, "Sudah menjadi PIC?", "diamond", "kuning")
    t2 = p.box(570, 90, 190, 60, "Ajukan penanggungan unit kerja", "round", "putih")
    t3 = p.box(570, 200, 190, 60, "Unggah dokumen KPI", "round", "putih")
    t4 = p.box(820, 200, 190, 60, "Isi capaian TW1-TW4", "round", "putih")
    t5 = p.box(1060, 200, 190, 60, "Hapus / ganti dokumen", "round", "putih")
    e1 = p.box(1330, 205, 50, 50, "", "lingkar", "putih", tebal=True)
    st = p.box(570, 360, 190, 80, "Simpan ajuan (PENDING)", "round", "biru")
    sa = p.box(820, 360, 190, 80, "Periksa hak (canUpload / canDelete) dan catat audit", "round", "biru")
    sb = p.box(1060, 360, 190, 80, "Simpan dokumen, arsipkan versi lama", "round", "biru")
    sr = p.box(1330, 360, 280, 80, "Rollover tahun harian (Quartz): salin target dan PIC aktif", "round", "putih")
    a1 = p.box(570, 620, 190, 70, "Tinjau ajuan PENDING", "round", "putih")
    g2 = p.box(820, 610, 150, 90, "Setujui?", "diamond", "kuning")
    a2 = p.box(1030, 595, 190, 60, "Setujui: tulis hak PIC pada semua tahun", "round", "hijau")
    a3 = p.box(1030, 690, 190, 60, "Tolak dengan alasan", "round", "merah")
    a4 = p.box(1330, 630, 190, 70, "Cabut PIC (ACTIVE = N)", "round", "putih")
    p.edge(s, t1, "", sa="r", ta="l")
    p.edge(t1, g1, "", sa="r", ta="l")
    p.edge(g1, t2, "tidak", sa="t", ta="l", via=[(435, 120)])
    p.edge(g1, t3, "ya", sa="b", ta="l", via=[(435, 230)])
    p.edge(t3, t4, "", sa="r", ta="l")
    p.edge(t4, t5, "", sa="r", ta="l")
    p.edge(t5, e1, "", sa="r", ta="l")
    p.edge(t2, st, "", sa="l", ta="l", via=[(540, 120), (540, 400)])
    p.edge(t4, sa, "", sa="b", ta="t")
    p.edge(t5, sb, "", sa="b", ta="t")
    p.edge(st, a1, "", sa="b", ta="t")
    p.edge(a1, g2, "", sa="r", ta="l")
    p.edge(g2, a2, "ya", sa="r", ta="l", fa=0.3, fb=0.5)
    p.edge(g2, a3, "tidak", sa="r", ta="l", fa=0.8, fb=0.5)
    p.label(1030, 770, 420, 40, "Pencabutan oleh administrator berlaku pada semua tahun; baris tidak dihapus.", 11, rata="left")
    return p


def dfd2_dokumen():
    p = Page("DFD-2 Proses 3.0", "DFD level 2 proses 3.0: kelola dokumen", 1400, 780)
    pic = p.box(30, 300, 170, 70, "Karyawan / PIC", "rect", "putih")
    p31 = p.box(300, 80, 220, 100, "3.1\nPeriksa hak\n(canUpload / canDelete)", "ellipse", "biru")
    p32 = p.box(300, 250, 220, 100, "3.2\nValidasi berkas\n(PDF, 30 MB, slot)", "ellipse", "biru")
    p33 = p.box(300, 420, 220, 100, "3.3\nSimpan atau ganti\ndokumen", "ellipse", "biru")
    p34 = p.box(300, 590, 220, 100, "3.4\nHapus (soft delete)", "ellipse", "biru")
    d4 = p.box(760, 90, 280, 60, "D4  KPI_ACL_TARGET_T", "datastore", "putih", rata="left")
    d3 = p.box(760, 340, 280, 60, "D3  KPI_DOC_T, KPI_DOC_HISTORY_T", "datastore", "putih", rata="left")
    d7 = p.box(1100, 520, 260, 60, "D7  KPI_AUDIT_LOG_T", "datastore", "putih", rata="left")
    p.edge(pic, p31, "unit kerja, tahun", sa="t", ta="l", via=[(115, 130)])
    p.edge(p31, d4, "baca hak", sa="r", ta="l", panah="both")
    p.edge(p31, p32, "hak sah", sa="b", ta="t")
    p.edge(pic, p32, "berkas PDF", sa="r", ta="l", fa=0.4, fb=0.5, via=[(250, 328), (250, 300)])
    p.edge(p32, p33, "berkas sah", sa="b", ta="t")
    p.edge(p33, d3, "simpan / arsip", sa="r", ta="l", fa=0.3, fb=0.5, panah="both")
    p.edge(pic, p34, "perintah hapus", sa="b", ta="l", via=[(115, 640)])
    p.edge(p34, d3, "tandai D, arsip", sa="r", ta="b", via=[(900, 640)])
    p.edge(p33, d7, "audit OK", sa="r", ta="l", fa=0.85, fb=0.5, via=[(700, 505), (700, 550)])
    p.label(1080, 100, 280, 140, "Penolakan pada 3.1 dicatat ke D7 sebagai DENIED/NO_ACL dan tidak diteruskan ke 3.2 (tidak digambar agar terbaca).", 11, rata="left")
    return p


def dfd2_pic():
    p = Page("DFD-2 Proses 5.0 dan 6.0", "DFD level 2 proses 5.0 (ajuan PIC) dan 6.0 (penanggungan oleh administrator)", 1500, 860)
    kar = p.box(30, 90, 170, 70, "Karyawan", "rect", "putih")
    adm = p.box(30, 520, 170, 70, "Administrator", "rect", "putih")
    p51 = p.box(300, 60, 210, 100, "5.1\nAjukan penanggungan", "ellipse", "biru")
    p52 = p.box(300, 210, 210, 100, "5.2\nSetujui ajuan", "ellipse", "biru")
    p53 = p.box(300, 360, 210, 100, "5.3\nTolak ajuan", "ellipse", "biru")
    p54 = p.box(300, 510, 210, 100, "6.1\nCari karyawan", "ellipse", "biru")
    p55 = p.box(300, 660, 210, 100, "6.2\nTambah / cabut PIC", "ellipse", "biru")
    d6 = p.box(820, 90, 280, 60, "D6  KPI_PIC_REQUEST_T/_D_T", "datastore", "putih", rata="left")
    d4 = p.box(820, 360, 280, 60, "D4  KPI_ACL_TARGET_T", "datastore", "putih", rata="left")
    d8 = p.box(820, 540, 280, 60, "D8  KPI_HR_EMPLOYEE_T", "datastore", "putih", rata="left")
    p.edge(kar, p51, "pilihan unit kerja", sa="r", ta="l")
    p.edge(p51, d6, "simpan PENDING", sa="r", ta="l")
    p.edge(adm, p52, "setujui", sa="t", ta="l", via=[(115, 260)])
    p.edge(adm, p53, "tolak + alasan", sa="r", ta="l", fa=0.15, via=[(250, 534), (250, 410)])
    p.edge(p53, d6, "REJECTED + alasan", sa="r", ta="l", fb=0.15, via=[(760, 410), (760, 99)])
    p.edge(p52, d6, "status APPROVED", sa="r", ta="b", via=[(700, 260), (960, 260)])
    p.edge(p52, d4, "tulis hak semua tahun", sa="r", ta="t", fa=0.8, fb=0.2, via=[(600, 290), (900, 290)]) if False else p.edge(p52, d4, "tulis hak", sa="b", ta="l", fa=0.8, via=[(600, 290), (600, 390)])
    p.edge(p53, d6, "status REJECTED, alasan", sa="r", ta="b", fa=0.2, fb=0.8, via=[(740, 385), (1040, 385)]) if False else None
    p.edge(adm, p54, "kata kunci", sa="r", ta="l")
    p.edge(p54, d8, "baca", sa="r", ta="l")
    p.edge(adm, p55, "assign / revoke", sa="b", ta="l", via=[(115, 710)])
    p.edge(p55, d4, "tulis / nonaktifkan", sa="r", ta="b", via=[(960, 710)])
    p.label(1140, 80, 340, 130, "Penolakan (5.3) menulis status REJECTED dan alasan ke D6 serta NOTIFIED = N; pengaju mengonfirmasi lewat /pic-request/ack (NOTIFIED = Y), hanya bila ia pemilik ajuan.", 11, rata="left")
    return p


# ============================ DAFTAR HALAMAN ================================

def semua():
    return [erd0(), erd1(), erd2(), erd3(), erd4(), arsitektur(), dfd0(), dfd1(), uc(),
            bpmn(), dfd2_dokumen(), dfd2_pic(), fod_lihat(), fod_unggah(), fod_hapus(), fod_ajuan(), fod_pic_admin(), fod_capaian(), fod_rollover(), status()]


BADAN = {"ERD-1 Target dan Dokumen", "ERD-2 PIC dan Capaian", "ERD-3 Pengajuan PIC", "ARSITEKTUR", "DFD-0 Konteks",
         "DFD-1 Sistem", "DFD-2 Proses 3.0", "DFD-2 Proses 5.0 dan 6.0", "BPMN Proses KPI", "UC-0 Ikhtisar", "FOD-1 Unggah Dokumen", "FOD-3 Request PIC", "STATUS"}


def main():
    hal = semua()
    indeks = Page("00 Indeks", "Indeks halaman KPI-LENGKAP.drawio", 900, 80 + 24 * len(hal))
    for i, p in enumerate(hal):
        indeks.label(30, 50 + i * 24, 800, 22, f"{i + 1:02d}  {p.nama}   -   {p.judul}", 12)
    semua_hal = [indeks] + hal
    base = HERE.parent
    simpan_drawio(base / "KPI-LENGKAP.drawio", semua_hal)
    simpan_drawio(base / "KPI.drawio", [p for p in hal if p.nama in BADAN])
    simpan_svg(HERE / "svg", hal)
    print(len(hal), "halaman")


if __name__ == "__main__":
    main()
