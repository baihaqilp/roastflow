import { NumberInput, type NumberInputProps } from '@mantine/core';
import { useState } from 'react';

// Keeps the raw text while typing: "1." is not a number yet, and treating it as empty would wipe the field.
export function toKg(value: string | number): number | undefined {
  if (typeof value === 'number') return value;
  const parsed = Number(value);
  return value.trim() !== '' && Number.isFinite(parsed) ? parsed : undefined;
}

type Props = Omit<NumberInputProps, 'value' | 'onChange' | 'decimalScale'> & { onChange: (kg: number | undefined) => void };

export function WeightInput({ onChange, ...props }: Props) {
  const [raw, setRaw] = useState<string | number>('');
  return (
    <NumberInput
      {...props}
      decimalScale={3}
      value={raw}
      onChange={(value) => {
        setRaw(value);
        onChange(toKg(value));
      }}
    />
  );
}
