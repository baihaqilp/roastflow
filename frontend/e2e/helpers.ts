import AxeBuilder from '@axe-core/playwright';
import { expect, type Locator, type Page } from '@playwright/test';

export const OWNER = { username: process.env.E2E_OWNER_USERNAME ?? 'owner', password: process.env.E2E_OWNER_PASSWORD ?? '' };

// Unique per run, so a re-run against the same database never collides with earlier names or codes.
export const run = Date.now().toString(36).slice(-5).toUpperCase();

// Local calendar date n days ago, as the date inputs expect.
export function daysAgo(n: number): string {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

// Exact label match; required fields show "Label *", and the asterisk is not part of the accessible name.
export function field(page: Page, label: string): Locator {
  const escaped = label.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  return page.getByLabel(new RegExp(`^${escaped}( \\*)?$`));
}

export async function login(page: Page, username: string, password: string): Promise<void> {
  await page.goto('/login');
  await field(page, 'Username').fill(username);
  await field(page, 'Password').fill(password);
  await page.getByRole('button', { name: 'Masuk' }).click();
  await expect(page.getByRole('navigation', { name: 'Navigasi utama' })).toBeAttached();
}

// On a phone the navigation sits behind the menu button.
export async function goTo(page: Page, label: string): Promise<void> {
  // Mantine pauses toast auto-close while the pointer hovers one, and a toast covers the menu button; a finger never hovers.
  await page.mouse.move(0, (page.viewportSize()?.height ?? 1) - 1);
  await expect(page.locator('.mantine-Notification-root')).toHaveCount(0, { timeout: 10_000 });
  const menu = page.getByRole('button', { name: 'Menu' });
  if (await menu.isVisible()) await menu.click();
  await page.getByRole('navigation', { name: 'Navigasi utama' }).getByRole('link', { name: label, exact: true }).click();
}

export async function pick(page: Page, label: string, option: string | RegExp): Promise<void> {
  await page.getByRole('combobox', { name: label, exact: true }).click();
  await page.getByRole('option', { name: option, exact: typeof option === 'string' }).click();
}

// Types into a server-searched picker, as a person would, then chooses the match.
export async function search(page: Page, label: string, text: string): Promise<void> {
  await page.getByRole('combobox', { name: label, exact: true }).fill(text);
  await page.getByRole('option', { name: text, exact: true }).click();
}

// Serious and critical WCAG 2.1 A/AA findings fail the test; the report lists each node so the fix is clear.
export async function expectAccessible(page: Page, screen: string): Promise<void> {
  const result = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const blocking = result.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  const report = blocking.map((v) => `${v.id}: ${v.help}\n${v.nodes.map((n) => `  ${n.target.join(' ')} ${n.failureSummary ?? ''}`).join('\n')}`);
  expect(report, `accessibility on ${screen}`).toEqual([]);
}
