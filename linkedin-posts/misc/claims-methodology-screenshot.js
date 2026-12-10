/**
 * Captures a live screenshot of the public Claims Methodology page for the
 * "AI hype vs. reality" LinkedIn post/newsletter (2026-12-09). No login
 * required — the page is permitAll().
 *
 * Usage: node linkedin-posts/misc/claims-methodology-screenshot.js
 *
 * Output: linkedin-posts/shots/2026-12-09-ai-hype-reality-full.png
 *
 * @author  Bill Blackmon
 * @since   2026-12-09
 */
const { chromium } = require('playwright');
const path = require('path');

const BASE_URL = 'https://app.bigskylabs.ai';
const OUT_DIR  = path.join(__dirname, '..', 'shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({
        viewport: { width: 1440, height: 1000 },
    });
    const page = await context.newPage();

    console.log('Navigating to /claims/methodology...');
    await page.goto(`${BASE_URL}/claims/methodology`, { waitUntil: 'networkidle' });
    await page.waitForTimeout(1000);

    const outPath = path.join(OUT_DIR, '2026-12-09-ai-hype-reality-full.png');
    await page.screenshot({ path: outPath, fullPage: false });
    console.log(`Saved: ${outPath}`);

    await browser.close();
    console.log('Done.');
})();
