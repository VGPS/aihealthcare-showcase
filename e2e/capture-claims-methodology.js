/**
 * Captures the public Claims Methodology page (/claims/methodology) for LinkedIn
 * post + newsletter illustration use. No login required (permitAll page).
 *
 * Outputs:
 *   linkedin-posts/shots/YYYY-MM-DD-claims-methodology-raw.png (full page, pre-crop)
 *
 * Usage:
 *   node e2e/capture-claims-methodology.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-19
 */

const { chromium } = require('@playwright/test');
const path = require('path');

try { require('dotenv').config(); } catch (_) {}

const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const TODAY = new Date().toLocaleDateString('en-CA');
const SHOTS_DIR = path.resolve(__dirname, '../linkedin-posts/shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const page = await context.newPage();

    console.log('[Step 1] Claims Methodology (/claims/methodology)');
    await page.goto(`${BASE_URL}/claims/methodology`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1500);

    const rawFile = path.join(SHOTS_DIR, `${TODAY}-claims-methodology-raw.png`);
    await page.screenshot({ path: rawFile, fullPage: true });
    console.log(`  Full-page screenshot -> ${path.basename(rawFile)}`);

    await browser.close();
    console.log('\n=== Done ===');
})();
