import { Title } from '@mantine/core';
import { useDocumentTitle } from '@mantine/hooks';

// One h1 per screen, styled like the old h3; the tab title names the screen so history and screen readers can tell them apart.
export function PageTitle({ children }: { children: string }) {
  useDocumentTitle(`${children} · RoastFlow`);
  return (
    <Title order={1} size="h3">
      {children}
    </Title>
  );
}
