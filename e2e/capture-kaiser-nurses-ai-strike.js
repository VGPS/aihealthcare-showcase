/**
 * Captures the public Kaiser nurses AI-strike insight article
 * (/insights/2026-12-22-kaiser-nurses-ai-strike.html) for LinkedIn post +
 * newsletter illustration use. No login required (static page).
 *
 * Outputs:
 *   linkedin-posts/shots/2026-12-22-kaiser-nurses-ai-strike-raw.png (full page, pre-crop)
 *
 * Usage:
 *   node e2e/capture-kaiser-nurses-ai-strike.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-22
 */

const { chromium } = require('@playwright/test');
const path = require('path');

try { require('dotenv').config(); } catch (_) {}

const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const TODAY = new Date().toLocaleDateString('en-CA');
const OUT_DIR = path.resolve(__dirname, '../linkedin-posts/shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const page = await context.newPage();

    console.log('[Step 1] Kaiser nurses AI-strike insight (/insights/2026-12-22-kaiser-nurses-ai-strike.html)');
    await page.goto(`${BASE_URL}/insights/2026-12-22-kaiser-nurses-ai-strike.html`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1500);

    const rawFile = path.join(OUT_DIR, `${TODAY}-kaiser-nurses-ai-strike-raw.png`);
    await page.screenshot({ path: rawFile, fullPage: true });
    console.log(`  Full-page screenshot -> ${path.basename(rawFile)}`);

    await browser.close();
    console.log('\n=== Done ===');
})();
