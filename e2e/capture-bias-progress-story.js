/**
 * Captures the public Payer Litigation registry and Liability Registry pages
 * for the "2022 fairness-in-healthcare-ML paper vs. 2026 real litigation"
 * LinkedIn post + newsletter story. Both pages are permitAll (no login needed).
 *
 * Outputs:
 *   1. linkedin-posts/shots/YYYY-MM-DD-payer-litigation-public.png
 *   2. linkedin-posts/shots/YYYY-MM-DD-liability-public.png
 *
 * Usage:
 *   node e2e/capture-bias-progress-story.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-20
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
    const page    = await context.newPage();

    console.log('[Step 1] Payer Litigation registry (/payer-litigation)');
    await page.goto(`${BASE_URL}/payer-litigation`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1000);
    const payerShot = path.join(SHOTS_DIR, `${TODAY}-payer-litigation-public.png`);
    await page.screenshot({ path: payerShot, fullPage: true });
    console.log(`  Screenshot -> ${path.basename(payerShot)}\n`);

    console.log('[Step 2] Liability Registry (/liability)');
    await page.goto(`${BASE_URL}/liability`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1000);
    const liabilityShot = path.join(SHOTS_DIR, `${TODAY}-liability-public.png`);
    await page.screenshot({ path: liabilityShot, fullPage: true });
    console.log(`  Screenshot -> ${path.basename(liabilityShot)}\n`);

    await browser.close();
    console.log('=== Done ===');
})();
