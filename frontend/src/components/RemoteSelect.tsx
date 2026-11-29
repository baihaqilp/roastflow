import { Select } from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { useQuery, type QueryKey } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api/client';
import type { Page } from '../api/types';

interface Props {
  label: string;
  path: string;
  // Prefix shared with the list's own key, so adding a record also refreshes this search.
  queryKey: QueryKey;
  value: string | undefined;
  onChange: (id: string | undefined) => void;
  required?: boolean;
}

// Searches the server as the user types instead of offering one page of names, so the list never silently ends.
export function RemoteSelect({ label, path, queryKey, value, onChange, required }: Props) {
  const [search, setSearch] = useState('');
  const [debounced] = useDebouncedValue(search, 250);
  const [selected, setSelected] = useState<{ value: string; label: string } | null>(null);
  const results = useQuery({
    queryKey: [...queryKey, 'search', debounced],
    queryFn: () => api<Page<{ id?: string; name?: string }>>('GET', `${path}?q=${encodeURIComponent(debounced)}&page=0&size=20`),
  });

  const options = (results.data?.content ?? []).map((item) => ({ value: item.id ?? '', label: item.name ?? '' }));
  if (selected && !options.some((o) => o.value === selected.value)) options.unshift(selected);

  return (
    <Select
      label={label}
      searchable
      searchValue={search}
      onSearchChange={setSearch}
      // The server already matched the text; Mantine's own filter would hide nothing useful and could hide the selection.
      filter={({ options: all }) => all}
      data={options}
      value={value ?? null}
      onChange={(id, option) => {
        setSelected(id && option ? { value: option.value, label: option.label } : null);
        onChange(id ?? undefined);
      }}
      nothingFoundMessage={results.isFetching ? 'Mencari…' : 'Tidak ditemukan. Tambahkan dulu di Data master.'}
      required={required}
    />
  );
}
