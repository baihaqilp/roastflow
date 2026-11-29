import { NumberInput, SegmentedControl, Stack, Text } from '@mantine/core';
import { useId } from 'react';
import type { PaymentMethod } from '../api/types';
import { PAYMENT_LABELS, rupiahFromCents } from './cart';

// Shared by the cashier screen and "mark paid" on an order, so cash and change follow one rule.
export function PaymentFields({
  payment,
  onPayment,
  onCash,
  changeCents,
}: {
  payment: PaymentMethod;
  onPayment: (payment: PaymentMethod) => void;
  onCash: (cash: number | undefined) => void;
  changeCents: number | null;
}) {
  const labelId = useId();
  return (
    <>
      <Stack gap={4}>
        <Text size="sm" fw={500} id={labelId}>
          Cara bayar
        </Text>
        <SegmentedControl
          aria-labelledby={labelId}
          value={payment}
          onChange={(value) => onPayment(value as PaymentMethod)}
          data={Object.entries(PAYMENT_LABELS).map(([value, label]) => ({ value, label }))}
        />
      </Stack>
      {payment === 'CASH' && (
        <NumberInput
          label="Uang diterima (Rp)"
          min={0}
          decimalScale={2}
          thousandSeparator="."
          decimalSeparator=","
          onChange={(value) => onCash(typeof value === 'number' ? value : undefined)}
          description={changeCents !== null && changeCents >= 0 ? `Kembalian ${rupiahFromCents(changeCents)}` : undefined}
        />
      )}
    </>
  );
}

export function changeCentsOf(cash: number | undefined, totalCents: number): number | null {
  return cash === undefined ? null : Math.round(cash * 100) - totalCents;
}
