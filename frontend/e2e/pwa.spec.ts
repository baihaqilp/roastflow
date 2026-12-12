import { expect, test } from '@playwright/test';

// Installable from the home screen: the manifest and every icon it names must come back as themselves, not as the
// index.html that Caddy serves for any unknown path.
test('the app can be added to a phone home screen as RoastFlow', async ({ page, request }) => {
  await page.goto('/login');
  await expect(page.locator('link[rel="manifest"]')).toHaveAttribute('href', '/manifest.json');
  const appleIcon = await page.locator('link[rel="apple-touch-icon"]').getAttribute('href');

  const manifest = await request.get('/manifest.json');
  expect(manifest.ok()).toBe(true);
  const body = await manifest.json();
  expect(body).toMatchObject({ name: 'RoastFlow', start_url: '/', display: 'standalone' });
  expect(body.icons.map((icon: { sizes: string }) => icon.sizes)).toEqual(expect.arrayContaining(['192x192', '512x512']));

  for (const src of [...body.icons.map((icon: { src: string }) => icon.src), appleIcon]) {
    const icon = await request.get(src);
    expect(icon.ok(), src).toBe(true);
    expect(icon.headers()['content-type'], src).toBe('image/png');
  }
});
