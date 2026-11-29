import { AppShell, Burger, Button, Group, NavLink, Stack, Text } from '@mantine/core';
import { useDisclosure } from '@mantine/hooks';
import { NavLink as RouterLink, Outlet, useNavigate } from 'react-router';
import { logout } from '../api/client';
import { hasAnyRole, useSession } from '../auth/useSession';

const ROLE_LABELS = {
  OWNER: 'Pemilik',
  PROCESSING_OPERATOR: 'Operator processing',
  ROASTING_OPERATOR: 'Operator roasting',
} as const;

export function AppLayout() {
  const session = useSession();
  const navigate = useNavigate();
  const [opened, { toggle, close }] = useDisclosure();

  async function handleLogout() {
    await logout().catch(() => undefined);
    navigate('/login', { replace: true });
  }

  return (
    <AppShell header={{ height: 56 }} navbar={{ width: 240, breakpoint: 'sm', collapsed: { mobile: !opened } }} padding="md">
      <AppShell.Header>
        <Group h="100%" px="md" justify="space-between">
          <Group>
            <Burger opened={opened} onClick={toggle} hiddenFrom="sm" size="sm" aria-label="Menu" />
            <Text fw={700}>RoastFlow</Text>
          </Group>
          <Text size="sm" c="dimmed">
            {session?.username}
          </Text>
        </Group>
      </AppShell.Header>
      <AppShell.Navbar p="sm">
        <Stack justify="space-between" h="100%">
          <Stack gap={4}>
            {hasAnyRole(session, 'OWNER') && (
              <>
                <NavLink component={RouterLink} to="/purchases" label="Purchase" onClick={close} />
                <NavLink component={RouterLink} to="/master-data" label="Data master" onClick={close} />
                <NavLink component={RouterLink} to="/green-bean-lots" label="Green bean" onClick={close} />
                <NavLink component={RouterLink} to="/reconciliation" label="Rekonsiliasi" onClick={close} />
                <NavLink component={RouterLink} to="/users" label="Pengguna" onClick={close} />
              </>
            )}
            {hasAnyRole(session, 'OWNER', 'PROCESSING_OPERATOR') && (
              <NavLink component={RouterLink} to="/processing-batches" label="Processing batch" onClick={close} />
            )}
            {hasAnyRole(session, 'OWNER', 'ROASTING_OPERATOR') && (
              <>
                <NavLink component={RouterLink} to="/roastable-lots" label="Siap roasting" onClick={close} />
                <NavLink component={RouterLink} to="/roasting-batches" label="Roasting batch" onClick={close} />
              </>
            )}
            <NavLink component={RouterLink} to="/change-password" label="Ganti password" onClick={close} />
          </Stack>
          <Stack gap="xs">
            <Text size="xs" c="dimmed">
              {session?.roles.map((role) => ROLE_LABELS[role]).join(', ')}
            </Text>
            <Button variant="light" color="gray" onClick={handleLogout}>
              Keluar
            </Button>
          </Stack>
        </Stack>
      </AppShell.Navbar>
      <AppShell.Main>
        <Outlet />
      </AppShell.Main>
    </AppShell>
  );
}
