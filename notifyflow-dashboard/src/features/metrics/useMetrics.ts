import { useQuery } from '@tanstack/react-query';
import apiClient from '@shared/api/client';
import type { DashboardMetrics } from '@entities/metrics/types';

export function useMetrics() {
  return useQuery<DashboardMetrics>({
    queryKey: ['metrics'],
    queryFn: async () => {
      const { data } = await apiClient.get('/metrics');
      return data;
    },
    refetchInterval: 30_000,
  });
}
