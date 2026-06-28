import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import apiClient from '@shared/api/client';
import type { Channel, ChannelFormData } from '@entities/channel/types';

export function useChannels() {
  return useQuery<Channel[]>({
    queryKey: ['channels'],
    queryFn: async () => {
      const { data } = await apiClient.get('/channels');
      return data;
    },
  });
}

export function useCreateChannel() {
  const qc = useQueryClient();
  return useMutation<Channel, Error, ChannelFormData>({
    mutationFn: async (fd) => {
      const { data } = await apiClient.post('/channels', fd);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['channels'] }),
  });
}

export function useDeleteChannel() {
  const qc = useQueryClient();
  return useMutation<void, Error, string>({
    mutationFn: async (id) => {
      await apiClient.delete(`/channels/${id}`);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['channels'] }),
  });
}

export function useTestChannel() {
  return useMutation<{ success: boolean; message: string }, Error, string>({
    mutationFn: async (id) => {
      const { data } = await apiClient.post(`/channels/${id}/test`);
      return data;
    },
  });
}
