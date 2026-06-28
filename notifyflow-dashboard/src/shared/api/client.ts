import axios from 'axios';
import { useAuthStore } from '@shared/store/authStore';

const apiClient = axios.create({
  baseURL: '/api/v1',
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
});

apiClient.interceptors.request.use((config) => {
  const apiKey = useAuthStore.getState().apiKey;
  if (apiKey) {
    config.headers['X-Api-Key'] = apiKey;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      useAuthStore.getState().clearApiKey();
    }
    const message = error.response?.data?.message ?? error.message;
    console.error(`API Error [${error.response?.status}]:`, message);
    return Promise.reject(error);
  },
);

export default apiClient;
