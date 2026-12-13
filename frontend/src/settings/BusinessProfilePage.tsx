import { Alert, Button, Card, SimpleGrid, Stack, Text, TextInput, Textarea } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { api, errorMessage } from '../api/client';
import type { BusinessProfile, UpdateBusinessProfileRequest } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';

export const businessProfileKey = ['business-profile'];

export function BusinessProfilePage() {
  const profile = useQuery({ queryKey: businessProfileKey, queryFn: () => api<BusinessProfile>('GET', '/api/v1/business-profile') });

  return (
    <Stack>
      <PageTitle>Data usaha</PageTitle>
      <Text size="sm" c="dimmed">
        Dicetak di kop dan bagian pembayaran setiap invoice pesanan.
      </Text>
      {profile.isPending && <LoadingState label="Memuat data usaha…" />}
      {profile.error && <QueryError error={profile.error} onRetry={() => void profile.refetch()} />}
      {profile.data && <ProfileForm profile={profile.data} />}
    </Stack>
  );
}

function ProfileForm({ profile }: { profile: BusinessProfile }) {
  const [form, setForm] = useState<Required<UpdateBusinessProfileRequest>>({
    businessName: profile.businessName ?? '',
    address: profile.address ?? '',
    phone: profile.phone ?? '',
    email: profile.email ?? '',
    bankName: profile.bankName ?? '',
    bankAccountNumber: profile.bankAccountNumber ?? '',
    bankAccountHolder: profile.bankAccountHolder ?? '',
    invoiceNotes: profile.invoiceNotes ?? '',
  });
  const save = useApiMutation((request: UpdateBusinessProfileRequest) => api<BusinessProfile>('PUT', '/api/v1/business-profile', request), {
    invalidate: [businessProfileKey],
    success: () => 'Data usaha disimpan',
  });
  const field = (key: keyof typeof form) => ({
    value: form[key],
    onChange: (event: { currentTarget: { value: string } }) => setForm({ ...form, [key]: event.currentTarget.value }),
  });

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate(form);
      }}
    >
      <Stack>
        {save.error && <Alert color="red">{errorMessage(save.error)}</Alert>}
        <Card withBorder>
          <Stack gap="sm">
            <TextInput label="Nama usaha" maxLength={100} required {...field('businessName')} />
            <Textarea label="Alamat" maxLength={500} rows={2} {...field('address')} />
            <SimpleGrid cols={{ base: 1, sm: 2 }}>
              <TextInput label="Telp / WA" type="tel" maxLength={30} {...field('phone')} />
              <TextInput label="Email" type="email" maxLength={100} {...field('email')} />
            </SimpleGrid>
          </Stack>
        </Card>
        <Card withBorder>
          <Stack gap="sm">
            <Text fw={600}>Instruksi pembayaran</Text>
            <TextInput label="Bank" maxLength={100} {...field('bankName')} />
            <SimpleGrid cols={{ base: 1, sm: 2 }}>
              <TextInput label="Nomor rekening" maxLength={50} inputMode="numeric" {...field('bankAccountNumber')} />
              <TextInput label="Atas nama" maxLength={100} {...field('bankAccountHolder')} />
            </SimpleGrid>
            <Textarea
              label="Catatan transaksi"
              description="Satu catatan per baris, misalnya batas klaim selisih timbangan."
              maxLength={1000}
              rows={3}
              {...field('invoiceNotes')}
            />
          </Stack>
        </Card>
        <Button type="submit" loading={save.isPending} style={{ alignSelf: 'flex-start' }}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
