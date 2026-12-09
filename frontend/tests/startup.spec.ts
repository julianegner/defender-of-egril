import { test, expect } from '@playwright/test';

/**
 * Startup timing for the WASM build.
 *
 * Each Playwright test runs in a fresh browser context, so OPFS and caches are empty.
 * The measurement therefore represents a first launch, which is the slowest case
 * because the repository files are copied into OPFS.
 *
 * The app replaces the page body with its own `compose-component` element once it has
 * started, so that element is used as the readiness signal.
 *
 * The test fails if the game takes longer than 5 minutes to become ready.
 * Optional environment variable STARTUP_MAX_MS overrides this limit (in milliseconds).
 */

const STARTUP_TIMEOUT = 40 * 60 * 1000; // Allow measuring very slow cold starts before failing
const DEFAULT_STARTUP_MAX_MS = 5 * 60 * 1000;
const STARTUP_MAX_MS = process.env.STARTUP_MAX_MS ? Number(process.env.STARTUP_MAX_MS) : DEFAULT_STARTUP_MAX_MS;

test.describe('Defender of Egril - Startup time', () => {
  test.setTimeout(STARTUP_TIMEOUT);

  test('should measure WASM startup time until the game is ready', async ({ page }) => {
    const navigationStart = Date.now();
    await page.goto('/', { waitUntil: 'commit' });

    await page.waitForSelector('compose-component', { state: 'attached', timeout: STARTUP_TIMEOUT });
    const appReadyMs = Date.now() - navigationStart;

    const result = {
      appReadyMs,
      limitMs: STARTUP_MAX_MS,
    };

    console.log(`⏱️ Startup timing: ${JSON.stringify(result)}`);
    test.info().annotations.push({ type: 'startup-timing', description: JSON.stringify(result) });

    expect(appReadyMs, 'WASM startup exceeded the allowed limit').toBeLessThanOrEqual(STARTUP_MAX_MS);
  });
});
