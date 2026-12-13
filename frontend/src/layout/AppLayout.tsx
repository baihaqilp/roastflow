import { AppShell, Burger, Button, Group, NavLink, ScrollArea, Stack, Text } from '@mantine/core';
import { useDisclosure } from '@mantine/hooks';
import { NavLink as RouterLink, Outlet, useLocation, useNavigate } from 'react-router';
import { logout } from '../api/client';
import type { Role } from '../auth/session';
import { hasAnyRole, useSession } from '../auth/useSession';

const ROLE_LABELS = {
  OWNER: 'Pemilik',
  PROCESSING_OPERATOR: 'Operator processing',
  ROASTING_OPERATOR: 'Operator roasting',
  CASHIER: 'Kasir',
} as const;

interface NavItem {
  to: string;
  label: string;
  roles: Role[];
}

// Grouped by who uses them; a group with no item for the signed-in role is not shown at all.
const NAV_GROUPS: { label: string; items: NavItem[] }[] = [
  {
    label: 'Produksi',
    items: [
      { to: '/processing-batches', label: 'Processing batch', roles: ['OWNER', 'PROCESSING_OPERATOR'] },
      { to: '/roastable-lots', label: 'Siap roasting', roles: ['OWNER', 'ROASTING_OPERATOR'] },
      { to: '/roasting-batches', label: 'Roasting batch', roles: ['OWNER', 'ROASTING_OPERATOR'] },
      { to: '/packaging-runs', label: 'Pengemasan', roles: ['OWNER', 'ROASTING_OPERATOR'] },
    ],
  },
  {
    label: 'Penjualan',
    items: [
      { to: '/pos', label: 'Kasir', roles: ['OWNER', 'CASHIER'] },
      { to: '/orders', label: 'Pesanan', roles: ['OWNER', 'CASHIER'] },
      { to: '/sales', label: 'Penjualan', roles: ['OWNER', 'CASHIER'] },
    ],
  },
  {
    label: 'Pemilik',
    items: [
      { to: '/purchases', label: 'Purchase', roles: ['OWNER'] },
      { to: '/green-bean-lots', label: 'Green bean', roles: ['OWNER'] },
      { to: '/profit', label: 'Laba', roles: ['OWNER'] },
      { to: '/reconciliation', label: 'Rekonsiliasi', roles: ['OWNER'] },
      { to: '/master-data', label: 'Data master', roles: ['OWNER'] },
      { to: '/products', label: 'Produk & harga', roles: ['OWNER'] },
      { to: '/business-profile', label: 'Data usaha', roles: ['OWNER'] },
      { to: '/code-formats', label: 'Format kode', roles: ['OWNER'] },
      { to: '/users', label: 'Pengguna', roles: ['OWNER'] },
    ],
  },
  { label: 'Akun', items: [{ to: '/change-password', label: 'Ganti password', roles: ['OWNER', 'PROCESSING_OPERATOR', 'ROASTING_OPERATOR', 'CASHIER'] }] },
];

export function AppLayout() {
  const session = useSession();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [opened, { toggle, close }] = useDisclosure();

  async function handleLogout() {
    await logout().catch(() => undefined);
    navigate('/login', { replace: true });
  }

  return (
    <>
      <a className="skip-link" href="#main">
        Lewati ke konten
      </a>
      <AppShell header={{ height: 56 }} navbar={{ width: 240, breakpoint: 'sm', collapsed: { mobile: !opened } }} padding="md">
        <AppShell.Header>
          <Group h="100%" px="md" justify="space-between">
            <Group>
              <Burger opened={opened} onClick={toggle} hiddenFrom="sm" size="sm" aria-label="Menu" aria-expanded={opened} aria-controls="app-nav" />
              <Text fw={700}>RoastFlow</Text>
            </Group>
            <Text size="sm" c="dimmed">
              {session?.username}
            </Text>
          </Group>
        </AppShell.Header>
        <AppShell.Navbar p="sm" id="app-nav" aria-label="Navigasi utama">
          {/* The owner's menu is taller than a phone screen: the links scroll, sign-out stays in view. */}
          <AppShell.Section grow component={ScrollArea} type="auto">
            <Stack gap="md">
              {NAV_GROUPS.map((group) => {
                const items = group.items.filter((item) => hasAnyRole(session, ...item.roles));
                if (items.length === 0) return null;
                return (
                  <Stack key={group.label} gap={2}>
                    <Text size="xs" fw={700} c="dimmed" px="sm">
                      {group.label}
                    </Text>
                    {items.map((item) => {
                      // Detail pages count as their list, so /processing-batches/{id} keeps "Processing batch" marked.
                      const active = pathname === item.to || pathname.startsWith(`${item.to}/`);
                      return (
                        <NavLink
                          key={item.to}
                          component={RouterLink}
                          to={item.to}
                          label={item.label}
                          active={active}
                          fw={active ? 700 : undefined}
                          onClick={close}
                        />
                      );
                    })}
                  </Stack>
                );
              })}
            </Stack>
          </AppShell.Section>
          <AppShell.Section pt="sm">
            <Stack gap="xs">
              <Text size="xs" c="dimmed">
                {session?.roles.map((role) => ROLE_LABELS[role]).join(', ')}
              </Text>
              <Button variant="light" color="gray" onClick={handleLogout}>
                Keluar
              </Button>
            </Stack>
          </AppShell.Section>
        </AppShell.Navbar>
        <AppShell.Main id="main" tabIndex={-1}>
          <Outlet />
        </AppShell.Main>
      </AppShell>
    </>
  );
}
