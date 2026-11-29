import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient, type QueryKey } from '@tanstack/react-query';

// Every write refreshes the lists it affects and confirms in one place; errors stay on the form that caused them.
export function useApiMutation<TRequest, TResponse>(
  mutationFn: (request: TRequest) => Promise<TResponse>,
  options: { invalidate: QueryKey[]; success: (response: TResponse) => string; onSuccess?: (response: TResponse) => void },
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: (response) => {
      options.invalidate.forEach((queryKey) => void queryClient.invalidateQueries({ queryKey }));
      notifications.show({ color: 'green', message: options.success(response) });
      options.onSuccess?.(response);
    },
  });
}
