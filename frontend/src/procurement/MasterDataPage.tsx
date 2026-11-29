import { Alert, Button, Card, Group, Loader, Pagination, Stack, Tabs, Text, TextInput, Textarea } from '@mantine/core';
import { useState, type FormEvent, type ReactNode } from 'react';
import { Link } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { CreateCoffeeVarietyRequest, CreateFarmRequest, CreateSupplierRequest, Page } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { procurementKeys, useFarms, useSuppliers, useVarieties } from './queries';
import { PageTitle } from '../components/PageTitle';
import { EmptyState } from '../components/States';

export function MasterDataPage() {
  return (
    <Stack>
      <PageTitle>Data master</PageTitle>
      <Tabs defaultValue="suppliers" keepMounted={false}>
        <Tabs.List>
          <Tabs.Tab value="suppliers">Supplier</Tabs.Tab>
          <Tabs.Tab value="farms">Farm</Tabs.Tab>
          <Tabs.Tab value="varieties">Varietas</Tabs.Tab>
        </Tabs.List>
        <Tabs.Panel value="suppliers" pt="md">
          <SupplierSection />
        </Tabs.Panel>
        <Tabs.Panel value="farms" pt="md">
          <FarmSection />
        </Tabs.Panel>
        <Tabs.Panel value="varieties" pt="md">
          <VarietySection />
        </Tabs.Panel>
      </Tabs>
    </Stack>
  );
}

function PagedList<T extends { id?: string }>(props: {
  query: { data?: Page<T>; isPending: boolean; error: Error | null };
  page: number;
  onPage: (page: number) => void;
  render: (item: T) => ReactNode;
}) {
  const { data, isPending, error } = props.query;
  return (
    <Stack gap="xs">
      {isPending && <Loader size="sm" />}
      {error && <Alert color="red">{error.message}</Alert>}
      {data?.content.length === 0 && <EmptyState>Belum ada data. Tambahkan dengan form di atas.</EmptyState>}
      {data?.content.map((item) => (
        <Card key={item.id} withBorder padding="sm">
          {props.render(item)}
        </Card>
      ))}
      {data && data.totalPages > 1 && <Pagination size="sm" total={data.totalPages} value={props.page + 1} onChange={(v) => props.onPage(v - 1)} />}
    </Stack>
  );
}

function CreateForm(props: { onSubmit: () => void; pending: boolean; error: unknown; children: ReactNode }) {
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    props.onSubmit();
  }
  return (
    <Card withBorder>
      <form onSubmit={handleSubmit}>
        <Stack gap="xs">
          {props.error != null && <Alert color="red">{errorMessage(props.error)}</Alert>}
          {props.children}
          <Group justify="flex-end">
            <Button type="submit" loading={props.pending}>
              Tambah
            </Button>
          </Group>
        </Stack>
      </form>
    </Card>
  );
}

function SupplierSection() {
  const [page, setPage] = useState(0);
  const [form, setForm] = useState<CreateSupplierRequest>({ name: '' });
  const create = useApiMutation((request: CreateSupplierRequest) => api('POST', '/api/v1/suppliers', request), {
    invalidate: [procurementKeys.suppliers],
    success: () => `Supplier ${form.name} ditambahkan`,
    onSuccess: () => setForm({ name: '' }),
  });
  return (
    <Stack>
      <CreateForm onSubmit={() => create.mutate(form)} pending={create.isPending} error={create.error}>
        <TextInput label="Nama" maxLength={150} value={form.name} onChange={(e) => setForm({ ...form, name: e.currentTarget.value })} required />
        <TextInput label="Telepon" maxLength={30} value={form.phone ?? ''} onChange={(e) => setForm({ ...form, phone: e.currentTarget.value || undefined })} />
        <Textarea label="Alamat" maxLength={500} value={form.address ?? ''} onChange={(e) => setForm({ ...form, address: e.currentTarget.value || undefined })} />
      </CreateForm>
      <PagedList
        query={useSuppliers(page)}
        page={page}
        onPage={setPage}
        render={(s) => (
          <>
            <Text fw={600}>{s.name}</Text>
            <Text size="sm" c="dimmed">
              {[s.phone, s.address].filter(Boolean).join(' · ') || '—'}
            </Text>
          </>
        )}
      />
    </Stack>
  );
}

function FarmSection() {
  const [page, setPage] = useState(0);
  const [form, setForm] = useState<CreateFarmRequest>({ name: '', origin: '' });
  const create = useApiMutation((request: CreateFarmRequest) => api('POST', '/api/v1/farms', request), {
    invalidate: [procurementKeys.farms],
    success: () => `Farm ${form.name} ditambahkan`,
    onSuccess: () => setForm({ name: '', origin: '' }),
  });
  return (
    <Stack>
      <CreateForm onSubmit={() => create.mutate(form)} pending={create.isPending} error={create.error}>
        <TextInput label="Nama" maxLength={150} value={form.name} onChange={(e) => setForm({ ...form, name: e.currentTarget.value })} required />
        <TextInput label="Asal (daerah)" maxLength={200} value={form.origin} onChange={(e) => setForm({ ...form, origin: e.currentTarget.value })} required />
      </CreateForm>
      <PagedList
        query={useFarms(page)}
        page={page}
        onPage={setPage}
        render={(f) => (
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={0}>
              <Text fw={600}>{f.name}</Text>
              <Text size="sm" c="dimmed">
                {f.origin}
              </Text>
            </Stack>
            <Button size="xs" variant="subtle" component={Link} to={`/traceability/farms/${f.id}`}>
              Lacak
            </Button>
          </Group>
        )}
      />
    </Stack>
  );
}

function VarietySection() {
  const [page, setPage] = useState(0);
  const [form, setForm] = useState<CreateCoffeeVarietyRequest>({ name: '' });
  const create = useApiMutation((request: CreateCoffeeVarietyRequest) => api('POST', '/api/v1/coffee-varieties', request), {
    invalidate: [procurementKeys.varieties],
    success: () => `Varietas ${form.name} ditambahkan`,
    onSuccess: () => setForm({ name: '' }),
  });
  return (
    <Stack>
      <CreateForm onSubmit={() => create.mutate(form)} pending={create.isPending} error={create.error}>
        <TextInput label="Nama varietas" maxLength={100} value={form.name} onChange={(e) => setForm({ name: e.currentTarget.value })} required />
      </CreateForm>
      <PagedList query={useVarieties(page)} page={page} onPage={setPage} render={(v) => <Text fw={600}>{v.name}</Text>} />
    </Stack>
  );
}
