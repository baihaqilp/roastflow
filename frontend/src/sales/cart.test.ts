import { expect, it } from 'vitest';
import { addPiece, lineAmountCents, setPieces, subtotalCents, type CartLine } from './cart';

it('rounds each line half up to whole cents like the server', () => {
  // 0.333 kg x Rp320,000.55 = 106,560.18315
  expect(lineAmountCents({ unitPrice: 320000.55, quantity: 0.333 })).toBe(10656018);
  expect(lineAmountCents({ unitPrice: 0.05, quantity: 0.1 })).toBe(1);
});

it('adds pieces of the same product to one line, never past the stock', () => {
  const product = { productId: 'p1', name: 'Natural 250 g', price: 85000, availablePcs: 2 };
  let lines: CartLine[] = addPiece([], product);
  lines = addPiece(lines, product);
  lines = addPiece(lines, product);

  expect(lines).toHaveLength(1);
  expect(lines[0]?.quantity).toBe(2);
  expect(subtotalCents(lines)).toBe(17000000);
});

it('removes a line when its pieces drop to zero', () => {
  const lines = addPiece([], { productId: 'p1', name: 'Natural 250 g', price: 85000, availablePcs: 5 });

  expect(setPieces(lines, 'PACKAGED:p1', 0)).toEqual([]);
  expect(setPieces(lines, 'PACKAGED:p1', 9)[0]?.quantity).toBe(5);
});
