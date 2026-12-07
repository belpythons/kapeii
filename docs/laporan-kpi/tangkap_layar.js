const { chromium } = require("playwright");
const path = require("path");
const fs = require("fs");

const BASE = process.env.KPI_BASE_URL || "http://localhost:8119/kpi";
const OUT = path.join(__dirname, "gambar");

const DEMO_ADMIN = { u: "admin", p: "admin123" };
const DEMO_PIC = { u: "pic", p: "user123" };
const DEMO_USER = { u: "user", p: "user123" };

async function login(page, creds) {
  await page.goto(`${BASE}/login`, { waitUntil: "networkidle" });
  await page.fill('input[name="username"]', creds.u);
  await page.fill('input[name="password"]', creds.p);
  await Promise.all([
    page.waitForNavigation({ waitUntil: "networkidle" }),
    page.click('button[type="submit"]'),
  ]);
}

async function logout(page) {
  await page.goto(`${BASE}/logout`, { waitUntil: "networkidle" }).catch(() => {});
  await page.context().clearCookies();
}

(async () => {
  if (!fs.existsSync(OUT)) fs.mkdirSync(OUT, { recursive: true });
  const browser = await chromium.launch({ headless: true });

  try {
    const context = await browser.newContext({
      viewport: { width: 1366, height: 768 },
      deviceScaleFactor: 2,
      locale: "id-ID",
    });
    const page = await context.newPage();

    // 1. Login
    await page.goto(`${BASE}/login`, { waitUntil: "networkidle" });
    await page.screenshot({ path: path.join(OUT, "ss-login.png") });
    console.log("OK ss-login.png");

    // 2. Dashboard publik
    await page.goto(`${BASE}/dashboard`, { waitUntil: "networkidle" });
    await page.screenshot({ path: path.join(OUT, "ss-dashboard-publik.png") });
    console.log("OK ss-dashboard-publik.png");

    // 3. Dashboard pohon hierarki (buka beberapa baris)
    await page.evaluate(() => {
      const rows = document.querySelectorAll(".kpi-row[data-toggle]");
      for (let i = 0; i < Math.min(3, rows.length); i++) {
        if (!rows[i].classList.contains("is-open")) rows[i].click();
      }
    });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-dashboard-pohon.png") });
    console.log("OK ss-dashboard-pohon.png");

    // 4. Viewer modal (klik tautan dokumen pertama)
    const docLink = await page.$('a[href*="/doc/"], a[data-doc-id], .kpi-doc-link');
    if (docLink) {
      await docLink.click();
      await page.waitForTimeout(1200);
    }
    await page.screenshot({ path: path.join(OUT, "ss-viewer-modal.png") });
    console.log("OK ss-viewer-modal.png");

    // 5. Viewer sidebar / panel samping (set localStorage kpiViewerMode = 'drawer' dan buka ulang)
    await page.evaluate(() => localStorage.setItem("kpiViewerMode", "drawer"));
    await page.goto(`${BASE}/dashboard`, { waitUntil: "domcontentloaded" });
    await page.waitForTimeout(600);
    const docLink2 = await page.$('a[href*="/doc/"], a[data-doc-id], .kpi-doc-link');
    if (docLink2) {
      await docLink2.click();
      await page.waitForTimeout(1500);
    }
    await page.screenshot({ path: path.join(OUT, "ss-viewer-sidebar.png") });
    console.log("OK ss-viewer-sidebar.png");
    await page.evaluate(() => localStorage.removeItem("kpiViewerMode"));

    // 6. Tampilan sempit (390x844)
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(`${BASE}/dashboard`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-dashboard-sempit.png") });
    console.log("OK ss-dashboard-sempit.png");
    await page.setViewportSize({ width: 1366, height: 768 });

    // 7. Upload sebagai PIC & dialog konfirmasi hapus
    await login(page, DEMO_PIC);
    await page.goto(`${BASE}/upload`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-upload.png") });
    console.log("OK ss-upload.png");

    const delBtn = await page.$('button:has(i.bi-trash), a:has(i.bi-trash), [title*="Hapus"]');
    if (delBtn) {
      await delBtn.scrollIntoViewIfNeeded();
      await delBtn.click().catch(() => {});
      await page.waitForTimeout(500);
    }
    await page.screenshot({ path: path.join(OUT, "ss-hapus.png") });
    console.log("OK ss-hapus.png");
    // Tutup SweetAlert bila terbuka agar tidak mengganggu navigasi
    const cancelDel = await page.$(".swal2-cancel");
    if (cancelDel) await cancelDel.click().catch(() => {});

    // 8. Capaian (termasuk nilai > 100%)
    await page.goto(`${BASE}/capaian`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-capaian.png") });
    console.log("OK ss-capaian.png");

    // 9. Upload ditolak (login sebagai user non-PIC) & halaman galat 403
    await logout(page);
    await login(page, DEMO_USER);
    await page.goto(`${BASE}/upload`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-upload-ditolak.png") });
    console.log("OK ss-upload-ditolak.png");

    await page.goto(`${BASE}/admin/pic`, { waitUntil: "networkidle" });
    await page.waitForTimeout(300);
    await page.screenshot({ path: path.join(OUT, "ss-galat.png") });
    console.log("OK ss-galat.png");

    // 10. Request PIC sebagai user
    await page.goto(`${BASE}/pic-request`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    const cb = await page.$('input[type="checkbox"][name="targets"]');
    if (cb) await cb.check();
    await page.screenshot({ path: path.join(OUT, "ss-pic-request.png") });
    console.log("OK ss-pic-request.png");

    // Submit form pengajuan PIC
    await Promise.all([
      page.waitForNavigation({ waitUntil: "domcontentloaded" }).catch(() => {}),
      page.evaluate(() => {
        const f = document.getElementById("picForm");
        if (f) f.submit();
      }),
    ]);

    // 11. Admin Request & Admin PIC Management
    await logout(page);
    await login(page, DEMO_ADMIN);
    await page.goto(`${BASE}/admin/request`, { waitUntil: "networkidle" });
    await page.waitForTimeout(500);
    await page.screenshot({ path: path.join(OUT, "ss-admin-request.png") });
    console.log("OK ss-admin-request.png");

    // Tolak pengajuan user agar memicu pop-up penolakan saat user login lagi
    const rejectBtn = await page.$("button.btn-outline-danger");
    if (rejectBtn) {
      await rejectBtn.click();
      await page.waitForTimeout(400);
      const swalInput = await page.$(".swal2-textarea, .swal2-input, textarea[name='reason'], input[name='reason']");
      if (swalInput) {
        await swalInput.fill("Unit kerja yang diajukan berada di luar penugasan.");
      }
      const swalConfirm = await page.$(".swal2-confirm, form[action*='reject'] button[type='submit']");
      if (swalConfirm) {
        await Promise.all([
          page.waitForNavigation({ waitUntil: "networkidle" }).catch(() => {}),
          swalConfirm.click(),
        ]);
      }
    }

    // Admin PIC Management
    await page.goto(`${BASE}/admin/pic`, { waitUntil: "networkidle" });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, "ss-admin-pic.png") });
    console.log("OK ss-admin-pic.png");

    // 12. Pop-up penolakan saat user login kembali
    await logout(page);
    await login(page, DEMO_USER);
    await page.goto(`${BASE}/upload`, { waitUntil: "networkidle" });
    await page.waitForTimeout(700);
    await page.screenshot({ path: path.join(OUT, "ss-penolakan-popup.png") });
    console.log("OK ss-penolakan-popup.png");
  } finally {
    await browser.close();
  }
})();
