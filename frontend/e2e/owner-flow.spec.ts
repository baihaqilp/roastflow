import { expect, test } from '@playwright/test';
import { OWNER, daysAgo, expectAccessible, field, goTo, login, pick, run, search } from './helpers';

// The whole business flow through the UI on a fresh database: from a cherry purchase to a roast,
// then the forward trace and a reconciliation that must find ledger and stock in agreement.
test('owner takes a cherry purchase all the way to a roast and the books still balance', async ({ page }) => {
  const supplier = `Pak Budi ${run}`;
  const farm = `Kebun Budi ${run}`;
  const variety = `Sigarar ${run}`;
  const greenLot = `GB-${run}`;
  const roast = `RB-${run}`;

  await login(page, OWNER.username, OWNER.password);
  await expectAccessible(page, 'processing list');

  await goTo(page, 'Data master');
  await field(page, 'Nama').fill(supplier);
  await page.getByRole('button', { name: 'Tambah' }).click();
  await expect(page.getByText(supplier, { exact: true })).toBeVisible();
  await page.getByRole('tab', { name: 'Farm' }).click();
  await field(page, 'Nama').fill(farm);
  await page.getByLabel('Asal (daerah)').fill('Banjarnegara');
  await page.getByRole('button', { name: 'Tambah' }).click();
  await expect(page.getByText(farm, { exact: true })).toBeVisible();
  await page.getByRole('tab', { name: 'Varietas' }).click();
  await page.getByLabel('Nama varietas').fill(variety);
  await page.getByRole('button', { name: 'Tambah' }).click();
  await expect(page.getByText(variety, { exact: true })).toBeVisible();

  await goTo(page, 'Format kode');
  await expect(page.getByLabel('Cherry lot', { exact: true })).toHaveValue('CH-{YYYY}-{SEQ:4}');
  await expectAccessible(page, 'code formats');

  await goTo(page, 'Purchase');
  await page.getByRole('button', { name: 'Purchase baru' }).click();
  await search(page, 'Supplier', supplier);
  await search(page, 'Farm', farm);
  await search(page, 'Varietas', variety);
  await page.getByLabel('Tanggal beli').fill(daysAgo(61));
  await page.getByLabel('Berat total (kg)').fill('30');
  await page.getByLabel('Harga per kg (Rp)').fill('35000');
  await page.getByRole('button', { name: 'Simpan' }).click();
  const purchaseCard = page.locator('.mantine-Card-root', { hasText: supplier });
  await expect(purchaseCard).toContainText('1.050.000');

  await purchaseCard.getByRole('button', { name: 'Buat cherry lot' }).click();
  // Code left empty: the server generates it from the owner's format (ADR-030).
  await page.getByLabel('Berat (kg)').fill('30');
  await page.getByRole('button', { name: 'Simpan' }).click();
  const created = page.getByText(/^Cherry lot CH-\d{4}-0001 dibuat$/);
  await expect(created).toBeVisible();
  const cherryLot = (await created.textContent())!.match(/CH-\d{4}-0001/)![0];

  await goTo(page, 'Processing batch');
  await page.getByRole('button', { name: 'Batch baru' }).click();
  await pick(page, 'Cherry lot', new RegExp(cherryLot));
  await pick(page, 'Metode', 'Natural');
  await page.getByLabel('Berat cherry masuk (kg)').fill('25');
  await page.getByLabel('Tanggal mulai').fill(daysAgo(60));
  await page.getByRole('button', { name: 'Simpan' }).click();
  const batchHeading = page.getByRole('heading', { level: 1, name: /^PB-\d{4}-0001$/ });
  await expect(batchHeading).toBeVisible();
  const batch = (await batchHeading.textContent())!;

  await page.getByRole('button', { name: 'Mulai proses' }).click();
  await page.getByRole('button', { name: 'Simpan' }).click();
  await page.getByRole('button', { name: 'Catat sortir / rambang' }).click();
  await page.getByLabel('Tanggal mulai').fill(daysAgo(60));
  await page.getByLabel(/Berat setelah tahap ini/).fill('23.5');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByRole('button', { name: 'Mulai jemur' })).toBeVisible();
  await expectAccessible(page, 'processing batch detail');
  await page.getByRole('button', { name: 'Mulai jemur' }).click();
  await page.getByLabel('Tanggal mulai jemur').fill(daysAgo(59));
  await page.getByRole('button', { name: 'Simpan' }).click();
  await page.getByRole('button', { name: 'Selesai (jadi green bean)' }).click();
  await page.getByLabel('Green bean hasil (kg)').fill('5');
  await page.getByLabel('Tanggal selesai jemur').fill(daysAgo(40));
  await page.getByLabel('Tanggal hulling').fill(daysAgo(38));
  await page.getByLabel('Kode lot green bean').fill(greenLot);
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText('Selesai', { exact: true })).toBeVisible();

  await goTo(page, 'Green bean');
  await page.getByRole('link', { name: new RegExp(greenLot) }).click();
  await page.getByRole('button', { name: 'Sortir' }).click();
  await page.getByLabel('Tanggal sortir').fill(daysAgo(10));
  await page.getByLabel(/yang disortir/).fill('5');
  await page.getByLabel('GOOD (kg)').fill('4.2');
  await page.getByLabel('Kode lot GOOD').fill(`${greenLot}-G`);
  await page.getByLabel('DEFECT (kg)').fill('0.6');
  await page.getByLabel('Kode lot DEFECT').fill(`${greenLot}-D`);
  await expect(page.getByText(/Tak terhitung .*: 0.2 kg/)).toBeVisible();
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText(/GOOD 4.2 kg/)).toBeVisible();
  await expectAccessible(page, 'green bean detail');

  await page.getByRole('link', { name: 'lihat lot DEFECT' }).click();
  await expect(page.getByRole('heading', { level: 1, name: `${greenLot}-D` })).toBeVisible();
  await page.getByRole('button', { name: 'Bagikan / jual' }).click();
  await pick(page, 'Jenis', 'Dijual');
  await field(page, 'Tanggal').fill(daysAgo(9));
  // 0.2 kg is kept back and sold as cheap reject at the cashier below.
  await page.getByLabel('Berat (kg)').fill('0.4');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText('Disposisi tersimpan')).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Dijual' })).toBeVisible();
  await expect(page.getByRole('cell', { name: '0.4 kg' })).toBeVisible();
  await expectAccessible(page, 'DEFECT lot with disposition history');

  await goTo(page, 'Siap roasting');
  const goodCard = page.locator('.mantine-Card-root', { hasText: `${greenLot}-G` });
  await expect(goodCard.getByText('Resting selesai')).toBeVisible();
  await expectAccessible(page, 'roastable lots');
  await goodCard.getByRole('button', { name: 'Roasting' }).click();
  await page.getByLabel('Kode roasting').fill(roast);
  await page.getByLabel('Tanggal roasting').fill(daysAgo(5));
  await page.getByLabel('Green bean masuk (kg)').fill('1.25');
  await page.getByLabel('Hasil roasting (kg)').fill('1.01');
  await expect(page.getByText(/Perkiraan susut 19.2%/)).toBeVisible();
  await pick(page, 'Roast level', 'Medium');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByRole('heading', { level: 1, name: roast })).toBeVisible();
  await expect(page.getByText('Asal-usul')).toBeVisible();
  await expect(page.getByText(new RegExp(`Processing ${batch}`))).toBeVisible();
  await page.getByLabel(/Jumlah \(Rp\)/).fill('15000');
  await page.getByRole('button', { name: 'Tambah biaya' }).click();
  await expect(page.getByText(/Total Rp\s?15\.000/)).toBeVisible();
  await expectAccessible(page, 'roasting batch detail');

  await goTo(page, 'Produk & harga');
  await page.getByRole('button', { name: 'Produk baru' }).click();
  await page.getByLabel(/Nama produk/).fill(`Natural ${run} 250 g`);
  await page.getByLabel(/Berat bersih/).fill('250');
  await page.getByLabel(/Harga per pcs/).fill('85000');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText(`Natural ${run} 250 g`, { exact: true })).toBeVisible();
  await expectAccessible(page, 'products');
  await page.getByRole('tab', { name: 'Harga curah per kg' }).click();
  await page.locator('.mantine-Card-root', { hasText: `Roasted ${roast}` }).getByRole('button', { name: 'Atur harga' }).click();
  await page.getByLabel(/Harga per kg/).fill('320000');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.locator('.mantine-Card-root', { hasText: `Roasted ${roast}` })).toContainText('320.000 per kg');
  await page.locator('.mantine-Card-root', { hasText: `Green bean reject ${greenLot}-D` }).getByRole('button', { name: 'Atur harga' }).click();
  await page.getByLabel(/Harga per kg/).fill('30000');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.locator('.mantine-Card-root', { hasText: `Green bean reject ${greenLot}-D` })).toContainText('30.000 per kg');
  await expectAccessible(page, 'bulk prices');

  await goTo(page, 'Pengemasan');
  await page.getByRole('button', { name: 'Kemas' }).click();
  await pick(page, 'Roasted coffee', new RegExp(roast));
  await pick(page, 'Produk', new RegExp(`Natural ${run} 250 g`));
  await page.getByLabel(/Jumlah/).fill('2');
  await page.getByLabel(/diambil dari lot/).fill('0.52');
  await expect(page.getByText('Perkiraan susut kemasan 0.02 kg')).toBeVisible();
  await expectAccessible(page, 'packaging form');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText(/^sisa 2 \/ 2 pcs$/)).toBeVisible();
  await expectAccessible(page, 'packaging list');

  await goTo(page, 'Kasir');
  await page.getByRole('button', { name: `Tambah 1 Natural ${run} 250 g` }).click();
  await page.locator('.mantine-Card-root', { hasText: `Roasted ${roast}` }).getByRole('button', { name: 'Timbang' }).click();
  await page.getByLabel(/Berat \(kg\)/).fill('0.1');
  await page.getByRole('button', { name: 'Tambah ke keranjang' }).click();
  await page.locator('.mantine-Card-root', { hasText: `Green bean reject ${greenLot}-D` }).getByRole('button', { name: 'Timbang' }).click();
  await page.getByLabel(/Berat \(kg\)/).fill('0.1');
  await page.getByRole('button', { name: 'Tambah ke keranjang' }).click();
  // 85,000 + 0.1 kg x 320,000 + 0.1 kg reject x 30,000
  await expect(page.getByText(/Total Rp\s?120\.000/)).toBeVisible();
  await page.getByLabel(/Uang diterima/).fill('125000');
  await expect(page.getByText(/Kembalian Rp\s?5\.000/)).toBeVisible();
  await expectAccessible(page, 'cashier');
  await page.getByRole('button', { name: 'Simpan & buat nota' }).click();
  await expect(page.getByRole('heading', { level: 1, name: /^Nota INV-\d{4}-\d{5}$/ })).toBeVisible();
  await expect(page.getByText('Modal & laba (hanya Pemilik)')).toBeVisible();
  await expect(page.getByText(`Green bean reject ${greenLot}-D`).first()).toBeVisible();
  await expectAccessible(page, 'receipt');
  await page.getByRole('button', { name: 'Batalkan' }).click();
  await page.getByLabel('Alasan').fill('Uji pembatalan');
  await page.getByRole('button', { name: 'Batalkan transaksi' }).click();
  await expect(page.getByText('Transaksi dibatalkan')).toBeVisible();
  await goTo(page, 'Penjualan');
  await expect(page.getByText('Batal', { exact: true })).toBeVisible();
  await expectAccessible(page, 'sales list');

  await goTo(page, 'Data usaha');
  await field(page, 'Nama usaha').fill(`Kopi ${run}`);
  await field(page, 'Nomor rekening').fill('0013 1646 0622');
  await field(page, 'Atas nama').fill('Pemilik');
  await field(page, 'Catatan transaksi').fill('Klaim timbangan maksimal 3 hari');
  await page.getByRole('button', { name: 'Simpan' }).click();
  await expect(page.getByText('Data usaha disimpan')).toBeVisible();
  await expectAccessible(page, 'business profile');

  await goTo(page, 'Kasir');
  await page.getByText('Pesanan WA').click();
  await page.getByRole('button', { name: `Tambah 1 Natural ${run} 250 g` }).click();
  await page.getByLabel(/Ongkir/).fill('10000');
  await field(page, 'Nama pemesan').fill('Bu Rina');
  await field(page, 'Nomor HP').fill('0812-3456-789');
  await page.getByLabel(/No. PO/).fill(`PO-${run}`);
  await expect(page.getByText(/Total Rp\s?95\.000/)).toBeVisible();
  await page.getByRole('button', { name: 'Simpan pesanan' }).click();
  await expect(page.getByText('Bu Rina · 0812-3456-789')).toBeVisible();
  // Some buyers want the invoice before they transfer; the due date defaults to a week after the order.
  await page.getByRole('link', { name: 'Invoice' }).click();
  await expect(page.getByRole('heading', { name: 'INVOICE', exact: true })).toBeVisible();
  await expect(page.getByText(`Kopi ${run}`)).toBeVisible();
  await expect(page.getByText(`PO-${run}`)).toBeVisible();
  await expect(page.getByText(daysAgo(-7).split('-').reverse().join('/'))).toBeVisible();
  await expect(page.getByText('No. rekening: 0013 1646 0622')).toBeVisible();
  await expect(page.getByText('Total tagihan')).toBeVisible();
  await expectAccessible(page, 'invoice');
  await page.getByRole('link', { name: 'Kembali ke nota' }).click();
  await page.getByRole('button', { name: 'Tandai dibayar' }).click();
  await page.getByText('QRIS', { exact: true }).click();
  await page.getByRole('button', { name: 'Simpan pembayaran' }).click();
  await page.getByRole('button', { name: 'Tandai selesai' }).click();
  await expect(page.locator('.mantine-Badge-root', { hasText: 'Selesai' })).toBeVisible();
  await goTo(page, 'Pesanan');
  await page.getByText('Selesai', { exact: true }).click();
  await expect(page.getByText('Bu Rina')).toBeVisible();
  await expectAccessible(page, 'orders');

  // The canceled receipt is left out; the completed WA order is this month's only sale of the product.
  await goTo(page, 'Laba');
  await expect(page.locator('.mantine-Card-root', { hasText: `Natural ${run} 250 g` })).toContainText('Terjual 1 pcs');
  await expectAccessible(page, 'profit by product');
  await page.getByRole('tab', { name: 'Per purchase' }).click();
  await page.getByRole('link', { name: new RegExp(supplier) }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Modal per tahap' })).toBeVisible();
  await expect(page.getByText(new RegExp(`^Roasting ${roast}`))).toBeVisible();
  await expectAccessible(page, 'profit by purchase');

  await goTo(page, 'Purchase');
  await page.locator('.mantine-Card-root', { hasText: supplier }).getByRole('link', { name: 'Lacak' }).click();
  await expect(page.getByRole('link', { name: `Roasting ${roast}` })).toBeVisible();
  await expect(page.getByText('Dijual')).toBeVisible();
  await expectAccessible(page, 'forward trace');

  await goTo(page, 'Rekonsiliasi');
  await expect(page.getByText('Semua cocok')).toBeVisible();
  await expectAccessible(page, 'reconciliation');
});
