/**
 * Captures the public AI Liability Registry (/liability, WRONGFUL_DEATH filter) live for the 2026-12-25
 * chatbot-sycophancy post/newsletter. Outputs raw full-page PNG; crop with crop_linkedin.py.
 *
 * @author  Bill Blackmon
 * @since   2026-12-25
 */
const { chromium } = require('@playwright/test');
(async () => {
  const b = await chromium.launch({ headless: true });
  const p = await (await b.newContext({ viewport: { width: 1440, height: 900 } })).newPage();
  await p.goto('https://app.bigskylabs.ai/liability?type=WRONGFUL_DEATH&harmType=&status=&defendantType=&sort=dateDesc', { waitUntil: 'networkidle', timeout: 30000 });
  await p.waitForTimeout(1500);
  await p.screenshot({ path: 'C:/workspaces/MiscFiles/linkedin-posts/shots/2026-12-25-chatbot-pushback-raw.png', fullPage: true });
  await b.close();
})();
