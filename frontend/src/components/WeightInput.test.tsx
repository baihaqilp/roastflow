import { MantineProvider } from '@mantine/core';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, it, vi } from 'vitest';
import { WeightInput, toKg } from './WeightInput';

it('keeps a decimal point while the weight is still being typed', async () => {
  const onChange = vi.fn();
  render(
    <MantineProvider env="test">
      <WeightInput label="Berat" onChange={onChange} />
    </MantineProvider>,
  );

  await userEvent.type(screen.getByLabelText('Berat'), '1.25');

  expect(screen.getByLabelText('Berat')).toHaveValue('1.25');
  expect(onChange).toHaveBeenLastCalledWith(1.25);
});

it('reports only complete numbers', () => {
  expect(toKg('1.')).toBe(1);
  expect(toKg('')).toBeUndefined();
  expect(toKg('-')).toBeUndefined();
  expect(toKg(2.5)).toBe(2.5);
});
