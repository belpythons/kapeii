// Ekspor svg/*.svg -> ../gambar/*.png (skala 2) dengan Chromium Playwright.
const SLUG = {'ARSITEKTUR':'arsitektur-sebelum-sesudah','DFD-0':'dfd-0-konteks','DFD-1':'dfd-1-sistem','ERD-0':'erd-0-peta','ERD-1':'erd-1-target-dokumen','ERD-2':'erd-2-pic-capaian','ERD-3':'erd-3-pengajuan-pic','ERD-4':'erd-4-audit-platform','FOD-1':'fod-1-unggah','FOD-2':'fod-2-hapus','FOD-3':'fod-3-request-pic','FOD-4':'fod-4-kelola-pic','FOD-5':'fod-5-capaian','FOD-6':'fod-6-rollover','FOD-7':'fod-7-lihat','BPMN':'bpmn-proses','DFD-2 Proses 3':'dfd-2-p3','DFD-2 Proses 5':'dfd-2-p5-6','STATUS':'status-diagram','UC-0':'uc-ikhtisar'};
const slug = f => { for (const k of Object.keys(SLUG)) if (f.startsWith(k)) return SLUG[k]; return f.replace(/\.svg$/, ''); };
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
(async () => {
  const dir = path.join(__dirname, 'svg'), out = path.join(__dirname, '..', 'gambar');
  fs.mkdirSync(out, { recursive: true });
  const b = await chromium.launch();
  for (const f of fs.readdirSync(dir).filter(x => x.endsWith('.svg'))) {
    const svg = fs.readFileSync(path.join(dir, f), 'utf8');
    const m = svg.match(/width="(\d+(?:\.\d+)?)"[^>]*height="(\d+(?:\.\d+)?)"/) || svg.match(/viewBox="0 0 (\d+(?:\.\d+)?) (\d+(?:\.\d+)?)"/);
    const w = Math.ceil(+m[1]), h = Math.ceil(+m[2]);
    const pg = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 2 });
    await pg.setContent(`<html><body style="margin:0;background:#fff">${svg}</body></html>`);
    await pg.screenshot({ path: path.join(out, slug(f) + '.png'), clip: { x: 0, y: 0, width: w, height: h } });
    await pg.close();
  }
  await b.close();
})();
