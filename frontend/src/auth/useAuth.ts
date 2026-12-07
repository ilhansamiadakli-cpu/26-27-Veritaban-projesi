import { createContext, useContext } from 'react';
import type { AuthResponse, KullaniciDto, KullaniciRol } from '../api/types';

export interface AuthContextValue {
  token: string | null;
  user: KullaniciDto | null;
  isLoading: boolean;
  setSession: (authResponse: AuthResponse) => void;
  logout: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth yalnızca AuthProvider içinde kullanılabilir.');
  }
  return ctx;
}

export function getRoleHomePath(rol: KullaniciRol): string {
  switch (rol) {
    case 'MISAFIR':
      return '/misafir';
    case 'RESEPSIYON':
      return '/resepsiyon';
    case 'YONETICI':
      return '/yonetici';
  }
}
