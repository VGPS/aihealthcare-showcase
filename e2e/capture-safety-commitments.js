/**
 * Captures the public Safety Commitment Tracker (/safety-commitments) for LinkedIn post +
 * newsletter illustration use. No login required (permitAll page).
 *
 * Outputs:
 *   linkedin-posts/shots/YYYY-MM-DD-safety-commitments-raw.png (full page, pre-crop)
 *
 * Usage:
 *   node e2e/capture-liability.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-13
 */

const { chromium } = require('@playwright/test');
const path = require('path');

try { require('dotenv').config(); } catch (_) {}

const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const TODAY = new Date().toLocaleDateString('en-CA');
const SHOTS_DIR = path.resolve('C:/workspaces/MiscFiles/linkedin-posts/shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const page = await context.newPage();

    console.log('[Step 1] Safety Commitment Tracker (/safety-commitments)');
    await page.goto(`${BASE_URL}/safety-commitments`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1500);

    const rawFile = path.join(SHOTS_DIR, `${TODAY}-safety-commitments-raw.png`);
    await page.screenshot({ path: rawFile, fullPage: true });
    console.log(`  Full-page screenshot -> ${path.basename(rawFile)}`);

    await browser.close();
    console.log('\n=== Done ===');
})();
