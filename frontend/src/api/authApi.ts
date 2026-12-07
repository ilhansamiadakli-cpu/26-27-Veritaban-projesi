import { apiClient } from './client';
import type { AuthResponse, KullaniciDto, LoginRequest, RegisterRequest } from './types';

export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/login', payload);
    return data;
  },

  async register(payload: RegisterRequest): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/register', payload);
    return data;
  },

  async me(): Promise<KullaniciDto> {
    const { data } = await apiClient.get<KullaniciDto>('/api/auth/me');
    return data;
  },
};
