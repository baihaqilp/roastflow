import { expect, test } from '@playwright/test';
import { OWNER, expectAccessible, goTo, login, pick, run } from './helpers';

// The menu hides what a role cannot use, and the server still refuses it when the URL is typed directly.
test('a processing operator sees only production screens and the server refuses the rest', async ({ page }) => {
  const operator = `ops${run.toLowerCase()}`;
  const password = 'operator-pass-123';

  await page.goto('/login');
  await expectAccessible(page, 'login');
  await login(page, OWNER.username, OWNER.password);
  await goTo(page, 'Pengguna');
  await page.getByRole('button', { name: 'Tambah operator' }).click();
  await page.getByLabel('Username').fill(operator);
  await pick(page, 'Peran', 'Operator processing');
  await page.getByLabel('Password awal').fill(password);
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.locator('.mantine-Card-root', { hasText: operator })).toContainText('Operator processing');
  await expectAccessible(page, 'users');

  const menu = page.getByRole('button', { name: 'Menu' });
  if (await menu.isVisible()) await menu.click();
  await page.getByRole('button', { name: 'Keluar' }).click();
  await login(page, operator, password);

  await expect(page.getByRole('heading', { level: 1, name: 'Processing batch' })).toBeVisible();
  if (await menu.isVisible()) await menu.click();
  const nav = page.getByRole('navigation', { name: 'Navigasi utama' });
  await expect(nav.getByRole('link', { name: 'Processing batch' })).toBeVisible();
  await expect(nav.getByRole('link', { name: 'Purchase' })).toHaveCount(0);
  await expect(nav.getByRole('link', { name: 'Siap roasting' })).toHaveCount(0);

  await page.goto('/purchases');
  await expect(page.getByText('Access denied')).toBeVisible();
});
