import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { authApi } from '../../api/authApi';
import { extractApiError } from '../../api/client';
import type { ApiError } from '../../api/types';
import { getRoleHomePath, useAuth } from '../../auth/useAuth';
import { ErrorBox } from '../../components/ErrorBox';

export function LoginPage() {
  const { user, token, isLoading, setSession } = useAuth();
  const navigate = useNavigate();

  const [kullaniciAdi, setKullaniciAdi] = useState('');
  const [sifre, setSifre] = useState('');
  const [apiError, setApiError] = useState<ApiError | null>(null);

  const loginMutation = useMutation({
    mutationFn: authApi.login,
    onSuccess: (data) => {
      setApiError(null);
      setSession(data);
      toast.success(`Hoş geldiniz, ${data.kullanici.adSoyad}`);
      navigate(getRoleHomePath(data.kullanici.rol), { replace: true });
    },
    onError: (err) => {
      setApiError(extractApiError(err));
    },
  });

  if (!isLoading && token && user) {
    return <Navigate to={getRoleHomePath(user.rol)} replace />;
  }

  const getFieldError = (field: string): string | undefined =>
    apiError?.alanHatalari.find((item) => item.alan === field)?.mesaj;

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setApiError(null);
    loginMutation.mutate({
      kullaniciAdi: kullaniciAdi.trim(),
      sifre,
    });
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4 py-12">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="mb-6 text-center">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Otel Rezervasyon Sistemi
          </h1>
          <p className="mt-1 text-sm text-slate-600">Hesabınızla giriş yapın</p>
        </div>

        <ErrorBox error={apiError} className="mb-5" />

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div>
            <label htmlFor="kullaniciAdi" className="block text-sm font-medium text-slate-700">
              Kullanıcı Adı
            </label>
            <input
              id="kullaniciAdi"
              name="kullaniciAdi"
              type="text"
              autoComplete="username"
              required
              value={kullaniciAdi}
              onChange={(e) => setKullaniciAdi(e.target.value)}
              placeholder="ör. misafir01"
              className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
            {getFieldError('kullaniciAdi') && (
              <p className="mt-1 text-xs text-red-600">{getFieldError('kullaniciAdi')}</p>
            )}
          </div>

          <div>
            <label htmlFor="sifre" className="block text-sm font-medium text-slate-700">
              Şifre
            </label>
            <input
              id="sifre"
              name="sifre"
              type="password"
              autoComplete="current-password"
              required
              value={sifre}
              onChange={(e) => setSifre(e.target.value)}
              placeholder="••••••••"
              className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
            {getFieldError('sifre') && (
              <p className="mt-1 text-xs text-red-600">{getFieldError('sifre')}</p>
            )}
          </div>

          <button
            type="submit"
            disabled={loginMutation.isPending}
            className="w-full rounded-lg bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loginMutation.isPending ? 'Giriş yapılıyor...' : 'Giriş Yap'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-slate-600">
          Hesabınız yok mu?{' '}
          <Link to="/register" className="font-medium text-indigo-600 hover:text-indigo-500">
            Misafir Kaydı Oluştur
          </Link>
        </p>
      </div>
    </div>
  );
}
