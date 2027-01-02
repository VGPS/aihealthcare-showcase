/**
 * Captures the public Patient Guide page for LinkedIn post illustration.
 * Output: linkedin-posts/shots/YYYY-MM-DD-patient-guide-raw.png (pre-crop)
 *
 * @author  Bill Blackmon
 * @since   2027-01-02
 */
const { chromium } = require('@playwright/test');
const path = require('path');
const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const TODAY = new Date().toLocaleDateString('en-CA');
const SHOTS_DIR = path.resolve('C:/workspaces/MiscFiles/linkedin-posts/shots');
(async () => {
    const browser = await chromium.launch({ headless: true });
    const page = await (await browser.newContext({ viewport: { width: 1440, height: 900 } })).newPage();
    await page.goto(`${BASE_URL}/patient-guide`, { waitUntil: 'networkidle', timeout: 30000 });
    await page.waitForTimeout(1500);
    await page.screenshot({ path: path.join(SHOTS_DIR, `${TODAY}-patient-guide-raw.png`), fullPage: true });
    await browser.close();
})();
