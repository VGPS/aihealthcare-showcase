/**
 * Renders the Patient Guide "five questions" card to a 1200x628 PNG for LinkedIn.
 * Source: e2e/patient-guide-questions-card.html (static text copied from /patient-guide).
 *
 * @author  Bill Blackmon
 * @since   2027-01-02
 */
const { chromium } = require('playwright');
const path = require('path');

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1200, height: 628 }, deviceScaleFactor: 1 });
  const filePath = 'file:///' + path.resolve(__dirname, 'patient-guide-questions-card.html').replace(/\\/g, '/');
  await page.goto(filePath);
  await page.waitForTimeout(300);
  await page.screenshot({
    path: 'C:/workspaces/MiscFiles/linkedin-posts/shots/2027-01-02-patient-guide-five-questions.png',
    clip: { x: 0, y: 0, width: 1200, height: 628 },
  });
  await browser.close();
  console.log('done');
})();
