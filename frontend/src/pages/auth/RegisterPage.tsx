import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { authApi } from '../../api/authApi';
import { extractApiError } from '../../api/client';
import type { ApiError, KimlikTuru, RegisterRequest } from '../../api/types';
import { getRoleHomePath, useAuth } from '../../auth/useAuth';
import { ErrorBox } from '../../components/ErrorBox';
import { KIMLIK_TURU_LABELS } from '../../lib/labels';

const INITIAL_FORM: RegisterRequest = {
  kullaniciAdi: '',
  sifre: '',
  ad: '',
  soyad: '',
  kimlikTuru: 'TC',
  kimlikNo: '',
  telefon: '',
  eposta: '',
  dogumTarihi: '',
};

export function RegisterPage() {
  const { user, token, isLoading, setSession } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState<RegisterRequest>(INITIAL_FORM);
  const [apiError, setApiError] = useState<ApiError | null>(null);

  const registerMutation = useMutation({
    mutationFn: authApi.register,
    onSuccess: (data) => {
      setApiError(null);
      setSession(data);
      toast.success(`Kayıt tamamlandı! Hoş geldiniz, ${data.kullanici.adSoyad}`);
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

  const updateField = <K extends keyof RegisterRequest>(field: K, value: RegisterRequest[K]) => {
    setForm((prev) => ({ ...prev, [field]: value }));
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setApiError(null);
    registerMutation.mutate({
      ...form,
      kullaniciAdi: form.kullaniciAdi.trim(),
      ad: form.ad.trim(),
      soyad: form.soyad.trim(),
      kimlikNo: form.kimlikNo.trim(),
      telefon: form.telefon.trim(),
      eposta: form.eposta.trim(),
    });
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4 py-10">
      <div className="w-full max-w-xl rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="mb-6 text-center">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Misafir Kaydı</h1>
          <p className="mt-1 text-sm text-slate-600">
            Rezervasyon yapabilmek için yeni hesap oluşturun
          </p>
        </div>

        <ErrorBox error={apiError} className="mb-5" />

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="ad" className="block text-sm font-medium text-slate-700">
                Ad
              </label>
              <input
                id="ad"
                type="text"
                required
                value={form.ad}
                onChange={(e) => updateField('ad', e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('ad') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('ad')}</p>
              )}
            </div>

            <div>
              <label htmlFor="soyad" className="block text-sm font-medium text-slate-700">
                Soyad
              </label>
              <input
                id="soyad"
                type="text"
                required
                value={form.soyad}
                onChange={(e) => updateField('soyad', e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('soyad') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('soyad')}</p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="kullaniciAdi" className="block text-sm font-medium text-slate-700">
                Kullanıcı Adı
              </label>
              <input
                id="kullaniciAdi"
                type="text"
                autoComplete="username"
                required
                value={form.kullaniciAdi}
                onChange={(e) => updateField('kullaniciAdi', e.target.value)}
                placeholder="ör. ahmet.kaya"
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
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
                type="password"
                autoComplete="new-password"
                required
                value={form.sifre}
                onChange={(e) => updateField('sifre', e.target.value)}
                placeholder="En az 8 karakter, harf + rakam"
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('sifre') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('sifre')}</p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="kimlikTuru" className="block text-sm font-medium text-slate-700">
                Kimlik Türü
              </label>
              <select
                id="kimlikTuru"
                value={form.kimlikTuru}
                onChange={(e) => updateField('kimlikTuru', e.target.value as KimlikTuru)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              >
                {(['TC', 'PASAPORT'] as const).map((tur) => (
                  <option key={tur} value={tur}>
                    {KIMLIK_TURU_LABELS[tur]}
                  </option>
                ))}
              </select>
              {getFieldError('kimlikTuru') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('kimlikTuru')}</p>
              )}
            </div>

            <div>
              <label htmlFor="kimlikNo" className="block text-sm font-medium text-slate-700">
                Kimlik / Pasaport No
              </label>
              <input
                id="kimlikNo"
                type="text"
                required
                value={form.kimlikNo}
                onChange={(e) => updateField('kimlikNo', e.target.value)}
                placeholder={form.kimlikTuru === 'TC' ? '11 haneli T.C. Kimlik No' : 'Pasaport No'}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('kimlikNo') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('kimlikNo')}</p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="telefon" className="block text-sm font-medium text-slate-700">
                Telefon
              </label>
              <input
                id="telefon"
                type="tel"
                required
                value={form.telefon}
                onChange={(e) => updateField('telefon', e.target.value)}
                placeholder="05321234567"
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('telefon') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('telefon')}</p>
              )}
            </div>

            <div>
              <label htmlFor="dogumTarihi" className="block text-sm font-medium text-slate-700">
                Doğum Tarihi
              </label>
              <input
                id="dogumTarihi"
                type="date"
                required
                value={form.dogumTarihi}
                onChange={(e) => updateField('dogumTarihi', e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {getFieldError('dogumTarihi') && (
                <p className="mt-1 text-xs text-red-600">{getFieldError('dogumTarihi')}</p>
              )}
            </div>
          </div>

          <div>
            <label htmlFor="eposta" className="block text-sm font-medium text-slate-700">
              E-posta
            </label>
            <input
              id="eposta"
              type="email"
              autoComplete="email"
              required
              value={form.eposta}
              onChange={(e) => updateField('eposta', e.target.value)}
              placeholder="ornek@eposta.com"
              className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
            {getFieldError('eposta') && (
              <p className="mt-1 text-xs text-red-600">{getFieldError('eposta')}</p>
            )}
          </div>

          <button
            type="submit"
            disabled={registerMutation.isPending}
            className="w-full rounded-lg bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {registerMutation.isPending ? 'Kayıt oluşturuluyor...' : 'Kayıt Ol'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-slate-600">
          Zaten hesabınız var mı?{' '}
          <Link to="/login" className="font-medium text-indigo-600 hover:text-indigo-500">
            Giriş Yap
          </Link>
        </p>
      </div>
    </div>
  );
}
