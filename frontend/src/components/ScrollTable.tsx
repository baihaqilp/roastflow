import { Table } from '@mantine/core';
import type { ReactNode } from 'react';

// On a phone the table scrolls sideways; a focusable, named region lets keyboard users scroll it too (axe: scrollable-region-focusable).
export function ScrollTable({ label, minWidth, children }: { label: string; minWidth: number; children: ReactNode }) {
  return (
    <Table.ScrollContainer type="native" minWidth={minWidth} tabIndex={0} role="region" aria-label={label} className="scroll-table">
      {children}
    </Table.ScrollContainer>
  );
}
