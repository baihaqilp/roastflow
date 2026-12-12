import type { BulkLotType, GreenBeanGrade, PaymentMethod, SaleLineType, SaleStatus } from '../api/types';

export const PAYMENT_LABELS: Record<PaymentMethod, string> = { CASH: 'Tunai', QRIS: 'QRIS', TRANSFER: 'Transfer' };
export const SALE_STATUS_LABELS: Record<SaleStatus, string> = { RESERVED: 'Dipesan', PAID: 'Dibayar', COMPLETED: 'Selesai', CANCELED: 'Batal' };

// Same wording as the receipt line the server writes, so the cashier sees "reject" before it is printed.
export function bulkLotLabel(lotType: BulkLotType | undefined, code: string | undefined, grade?: GreenBeanGrade): string {
  if (lotType === 'ROASTED_COFFEE') return `Roasted ${code}`;
  return grade === 'DEFECT' ? `Green bean reject ${code}` : `Green bean ${code}`;
}

export interface CartLine {
  key: string;
  lineType: SaleLineType;
  sourceId: string;
  label: string;
  unitPrice: number;
  quantity: number;
  // Pieces left for a product, kg left for a loose lot.
  max: number;
}

// Whole cents and grams, rounded half up like the server (ADR-013); the server's total is the one that counts.
export function lineAmountCents(line: Pick<CartLine, 'unitPrice' | 'quantity'>): number {
  return Math.round((Math.round(line.unitPrice * 100) * Math.round(line.quantity * 1000)) / 1000);
}

export function subtotalCents(lines: CartLine[]): number {
  return lines.reduce((sum, line) => sum + lineAmountCents(line), 0);
}

export function addPiece(lines: CartLine[], product: { productId: string; name: string; price: number; availablePcs: number }): CartLine[] {
  const key = `PACKAGED:${product.productId}`;
  const existing = lines.find((line) => line.key === key);
  if (existing) {
    return lines.map((line) => (line.key === key ? { ...line, quantity: Math.min(line.quantity + 1, line.max) } : line));
  }
  return [...lines, { key, lineType: 'PACKAGED', sourceId: product.productId, label: product.name, unitPrice: product.price, quantity: 1, max: product.availablePcs }];
}

export function setPieces(lines: CartLine[], key: string, quantity: number): CartLine[] {
  if (quantity <= 0) return lines.filter((line) => line.key !== key);
  return lines.map((line) => (line.key === key ? { ...line, quantity: Math.min(quantity, line.max) } : line));
}

export function rupiahFromCents(cents: number): string {
  return new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', maximumFractionDigits: 2 }).format(cents / 100);
}
