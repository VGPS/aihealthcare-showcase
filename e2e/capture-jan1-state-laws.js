/**
 * Captures the public upcoming-laws view (/legislation/upcoming) live for the 2026-12-26
 * "eight state AI-in-healthcare laws take effect January 1" post/newsletter. Outputs a raw
 * full-page PNG; crop with e2e/crop_linkedin.py. No login required (permitAll page).
 *
 * Usage: node e2e/capture-jan1-state-laws.js
 *        python -I e2e/crop_linkedin.py <raw.png> <out.png>
 *
 * @author  Bill Blackmon
 * @since   2026-12-26
 */
const { chromium } = require('@playwright/test');
(async () => {
  const b = await chromium.launch({ headless: true });
  const p = await (await b.newContext({ viewport: { width: 1440, height: 900 } })).newPage();
  await p.goto('https://app.bigskylabs.ai/legislation/upcoming', { waitUntil: 'networkidle', timeout: 30000 });
  await p.waitForTimeout(1500);
  await p.screenshot({ path: 'C:/workspaces/MiscFiles/linkedin-posts/shots/2026-12-26-jan1-state-laws-raw.png', fullPage: true });
  await b.close();
})();
