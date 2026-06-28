import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import apiClient from '@shared/api/client';
import type { Rule, RuleFormData } from '@entities/rule/types';

export function useRules() {
  return useQuery<Rule[]>({
    queryKey: ['rules'],
    queryFn: async () => {
      const { data } = await apiClient.get('/rules');
      return data;
    },
  });
}

export function useCreateRule() {
  const qc = useQueryClient();
  return useMutation<Rule, Error, RuleFormData>({
    mutationFn: async (formData) => {
      const { data } = await apiClient.post('/rules', formData);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['rules'] }),
  });
}

export function useUpdateRule() {
  const qc = useQueryClient();
  return useMutation<Rule, Error, { id: string; data: Partial<RuleFormData> }>({
    mutationFn: async ({ id, data: payload }) => {
      const { data } = await apiClient.put(`/rules/${id}`, payload);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['rules'] }),
  });
}

export function useToggleRule() {
  const qc = useQueryClient();
  return useMutation<Rule, Error, string>({
    mutationFn: async (id) => {
      const { data } = await apiClient.patch(`/rules/${id}/toggle`);
      return data;
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['rules'] }),
  });
}

export function useDeleteRule() {
  const qc = useQueryClient();
  return useMutation<void, Error, string>({
    mutationFn: async (id) => {
      await apiClient.delete(`/rules/${id}`);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['rules'] }),
  });
}
