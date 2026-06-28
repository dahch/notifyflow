import { create } from 'zustand';

interface AuthState {
  apiKey: string | null;
  tenantName: string | null;
  setApiKey: (key: string) => void;
  clearApiKey: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  apiKey: localStorage.getItem('notifyflow_api_key'),
  tenantName: localStorage.getItem('notifyflow_tenant'),
  setApiKey: (key: string) => {
    localStorage.setItem('notifyflow_api_key', key);
    set({ apiKey: key });
  },
  clearApiKey: () => {
    localStorage.removeItem('notifyflow_api_key');
    localStorage.removeItem('notifyflow_tenant');
    set({ apiKey: null, tenantName: null });
  },
}));
