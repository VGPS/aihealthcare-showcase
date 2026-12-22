const { chromium } = require('playwright');
const path = require('path');

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1200, height: 628 }, deviceScaleFactor: 2 });
  const filePath = 'file:///' + path.resolve(__dirname, 'stat-card-claims.html').replace(/\\/g, '/');
  await page.goto(filePath);
  await page.waitForTimeout(300);
  await page.screenshot({
    path: path.resolve(__dirname, '..', 'linkedin-posts', 'shots', '2026-12-19-claims-stat-card.png'),
    clip: { x: 0, y: 0, width: 1200, height: 628 },
  });
  await browser.close();
  console.log('done');
})();
