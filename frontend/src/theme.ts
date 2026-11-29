import { createTheme, type CSSVariablesResolver, type MantineColorsTuple } from '@mantine/core';

// Roasted-bean browns instead of Mantine's default orange: white on orange-6 is 2.57:1, on roast-7 it is 7.23:1.
const roast: MantineColorsTuple = [
  '#fbf6f1',
  '#f3e7dc',
  '#e6cdb6',
  '#d8b08d',
  '#c9946a',
  '#b87a4f',
  '#9c5f36',
  '#80492a',
  '#64371f',
  '#4a2716',
];

export const theme = createTheme({
  colors: { roast },
  primaryColor: 'roast',
  primaryShade: 7,
  defaultRadius: 'md',
  // System fonts: nothing to download on a phone over the farm's mobile data.
  fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif',
  cursorType: 'pointer',
  respectReducedMotion: true,
  components: {
    // Light badges with near-black text: white on green, yellow or orange fails AA at every shade.
    Badge: { defaultProps: { variant: 'light' }, styles: { root: { color: 'var(--mantine-color-gray-9)' } } },
    // Mantine's toggle is labelled in English; screen readers would switch language mid-form.
    PasswordInput: { defaultProps: { visibilityToggleButtonProps: { 'aria-label': 'Tampilkan atau sembunyikan password' } } },
    // Mantine's close buttons are icon-only with no name (axe: button-name).
    Notification: { defaultProps: { closeButtonProps: { 'aria-label': 'Tutup notifikasi' } } },
    Modal: { defaultProps: { closeButtonProps: { 'aria-label': 'Tutup' } } },
    // Links inside running text must not rely on color alone (axe: link-in-text-block).
    Anchor: { defaultProps: { underline: 'always' } },
  },
});

// Mantine's dimmed grey (gray-6) is 3.32:1 on white; gray-7 is 8.18:1.
export const cssVariablesResolver: CSSVariablesResolver = () => ({
  variables: {},
  light: { '--mantine-color-dimmed': 'var(--mantine-color-gray-7)' },
  dark: {},
});
