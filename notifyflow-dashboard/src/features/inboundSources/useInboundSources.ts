import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import apiClient from '@shared/api/client';
import type { InboundSource, InboundSourceFormData } from '@entities/inboundSource/types';

export function useInboundSources() {
  return useQuery<InboundSource[]>({
    queryKey: ['inboundSources'],
    queryFn: async () => {
      const { data } = await apiClient.get('/inbound-sources');
      return data;
    },
  });
}

export function useCreateInboundSource() {
  const qc = useQueryClient();
  return useMutation<InboundSource, Error, InboundSourceFormData>({
    mutationFn: async (fd) => {
      const { data } = await apiClient.post('/inbound-sources', fd);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['inboundSources'] }),
  });
}

export function useDeleteInboundSource() {
  const qc = useQueryClient();
  return useMutation<void, Error, string>({
    mutationFn: async (id) => {
      await apiClient.delete(`/inbound-sources/${id}`);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['inboundSources'] }),
  });
}

export function useRotateSecret() {
  const qc = useQueryClient();
  return useMutation<{ newSecret: string }, Error, string>({
    mutationFn: async (id) => {
      const { data } = await apiClient.post(`/inbound-sources/${id}/rotate-secret`);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['inboundSources'] }),
  });
}
