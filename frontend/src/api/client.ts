import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import type { AlanHatasi, ApiError } from './types';

export const TOKEN_STORAGE_KEY = 'otel_token';
export const USER_STORAGE_KEY = 'otel_kullanici';
export const UNAUTHORIZED_EVENT = 'otel:unauthorized';

function resolveBaseUrl(): string {
  const raw = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080').trim().replace(/\/+$/, '');
  if (raw === '/api') {
    return '';
  }
  return raw.endsWith('/api') ? raw.slice(0, -4) : raw;
}

export class ApiClientError extends Error {
  readonly apiError: ApiError;

  constructor(apiError: ApiError) {
    super(apiError.mesaj);
    this.name = 'ApiClientError';
    this.apiError = apiError;
  }
}

export function isApiClientError(err: unknown): err is ApiClientError {
  return err instanceof ApiClientError;
}

function isAlanHatasi(value: unknown): value is AlanHatasi {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const obj = value as Record<string, unknown>;
  return typeof obj.alan === 'string' && typeof obj.mesaj === 'string';
}

function parseBackendApiError(data: unknown, fallbackStatus: number, fallbackPath: string): ApiError {
  if (typeof data === 'object' && data !== null) {
    const obj = data as Record<string, unknown>;
    if (typeof obj.kod === 'string' && typeof obj.mesaj === 'string') {
      const alanHatalari = Array.isArray(obj.alanHatalari)
        ? obj.alanHatalari.filter(isAlanHatasi)
        : [];
      return {
        timestamp: typeof obj.timestamp === 'string' ? obj.timestamp : new Date().toISOString(),
        status: typeof obj.status === 'number' ? obj.status : fallbackStatus,
        kod: obj.kod,
        mesaj: obj.mesaj,
        detay: typeof obj.detay === 'string' ? obj.detay : null,
        path: typeof obj.path === 'string' ? obj.path : fallbackPath,
        alanHatalari,
      };
    }
  }

  return {
    timestamp: new Date().toISOString(),
    status: fallbackStatus,
    kod: fallbackStatus === 0 ? 'ERR_AG' : 'ERR_SUNUCU',
    mesaj:
      fallbackStatus === 0
        ? 'Sunucuya ulaşılamadı. Lütfen bağlantınızı kontrol edin.'
        : 'Beklenmeyen bir sunucu hatası oluştu.',
    detay: null,
    path: fallbackPath,
    alanHatalari: [],
  };
}

export function extractApiError(err: unknown): ApiError {
  if (isApiClientError(err)) {
    return err.apiError;
  }
  return {
    timestamp: new Date().toISOString(),
    status: 0,
    kod: 'ERR_BILINMEYEN',
    mesaj: err instanceof Error ? err.message : 'Beklenmeyen bir hata oluştu.',
    detay: null,
    path: '',
    alanHatalari: [],
  };
}

export const apiClient = axios.create({
  baseURL: resolveBaseUrl(),
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    const status = error.response?.status ?? 0;
    const requestUrl = error.config?.url ?? '';
    const apiError = parseBackendApiError(error.response?.data, status, requestUrl);

    const isLoginRequest = requestUrl.includes('/api/auth/login');
    if (status === 401 && !isLoginRequest) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
      if (window.location.pathname !== '/login' && window.location.pathname !== '/register') {
        window.location.assign('/login');
      }
    }

    return Promise.reject(new ApiClientError(apiError));
  },
);
