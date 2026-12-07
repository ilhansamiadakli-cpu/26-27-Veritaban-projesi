import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link, useParams } from 'react-router-dom';
import { extractApiError } from '../../api/client';
import { resepsiyonApi } from '../../api/resepsiyonApi';
import type { ApiError, CheckoutDto, OdemeTuru } from '../../api/types';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency, formatDateTime } from '../../lib/format';
import { ODA_DURUM_LABELS, ODEME_TURU_LABELS } from '../../lib/labels';

export function KonaklamaPage() {
  const { id } = useParams<{ id: string }>();
  const konaklamaId = Number(id);
  const validId = Number.isInteger(konaklamaId) && konaklamaId > 0;
  const queryClient = useQueryClient();

  const [selectedHizmetId, setSelectedHizmetId] = useState<string>('');
  const [adet, setAdet] = useState<number>(1);
  const [serviceError, setServiceError] = useState<ApiError | null>(null);

  const [customTutar, setCustomTutar] = useState<string | null>(null);
  const [odemeTuru, setOdemeTuru] = useState<OdemeTuru>('KART');
  const [checkoutError, setCheckoutError] = useState<ApiError | null>(null);
  const [checkoutResult, setCheckoutResult] = useState<CheckoutDto | null>(null);

  const hesapQuery = useQuery({
    queryKey: ['konaklama-hesap', konaklamaId],
    queryFn: () => resepsiyonApi.getKonaklamaHesap(konaklamaId),
    enabled: validId,
  });

  const hizmetlerQuery = useQuery({
    queryKey: ['konaklama-hizmetler', konaklamaId],
    queryFn: () => resepsiyonApi.getKonaklamaHizmetleri(konaklamaId),
    enabled: validId,
  });

  const ekHizmetlerQuery = useQuery({
    queryKey: ['ek-hizmetler'],
    queryFn: resepsiyonApi.getEkHizmetler,
  });

  const addServiceMutation = useMutation({
    mutationFn: (payload: { ekHizmetId: number; adet: number }) =>
      resepsiyonApi.addKonaklamaHizmet(konaklamaId, payload),
    onSuccess: (added) => {
      setServiceError(null);
      setAdet(1);
      setCustomTutar(null);
      toast.success(`${added.hizmetAdi} ×${added.adet} eklendi (${formatCurrency(added.tutar)}).`);
      void queryClient.invalidateQueries({ queryKey: ['konaklama-hizmetler', konaklamaId] });
      void queryClient.invalidateQueries({ queryKey: ['konaklama-hesap', konaklamaId] });
    },
    onError: (err) => {
      setServiceError(extractApiError(err));
    },
  });

  const checkoutMutation = useMutation({
    mutationFn: (payload: { tutar: number; odemeTuru: OdemeTuru }) =>
      resepsiyonApi.checkout(konaklamaId, payload),
    onSuccess: (res) => {
      setCheckoutError(null);
      setCheckoutResult(res);
      setCustomTutar(null);
      toast.success(
        `Check-out tamamlandı! Ödeme #${res.odemeId} (${formatCurrency(res.tutar)}), oda durumu: ${ODA_DURUM_LABELS[res.odaDurumu]}.`,
      );
      void queryClient.invalidateQueries({ queryKey: ['konaklama-hesap', konaklamaId] });
      void queryClient.invalidateQueries({ queryKey: ['resepsiyon-bugun'] });
      void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
      void queryClient.invalidateQueries({ queryKey: ['resepsiyon-rezervasyonlar'] });
    },
    onError: (err) => {
      setCheckoutError(extractApiError(err));
      // 409 ROLLBACK sonrası hesabın değişmediğini göstermek için yeniden çek
      void queryClient.invalidateQueries({ queryKey: ['konaklama-hesap', konaklamaId] });
      void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
    },
  });

  if (!validId) {
    return (
      <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-800">
        Geçersiz konaklama kimliği.{' '}
        <Link to="/resepsiyon" className="font-semibold underline">
          Bugün panosuna dön
        </Link>
      </div>
    );
  }

  const hesap = hesapQuery.data;
  const effectiveHizmetId =
    selectedHizmetId ||
    (ekHizmetlerQuery.data && ekHizmetlerQuery.data.length > 0
      ? String(ekHizmetlerQuery.data[0].id)
      : '');
  const tutarInputValue = customTutar ?? (hesap ? hesap.kalan.toFixed(2) : '');
  const isClosed = Boolean(checkoutResult) || (hesap ? hesap.kalan <= 0 && hesap.odenen > 0 : false);

  const handleAddService = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!effectiveHizmetId) {
      return;
    }
    setServiceError(null);
    addServiceMutation.mutate({
      ekHizmetId: Number(effectiveHizmetId),
      adet,
    });
  };

  const handleCheckout = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setCheckoutError(null);
    const parsed = Number(tutarInputValue.replace(',', '.'));
    checkoutMutation.mutate({
      tutar: parsed,
      odemeTuru,
    });
  };

  const loadError = hesapQuery.error
    ? extractApiError(hesapQuery.error)
    : hizmetlerQuery.error
      ? extractApiError(hizmetlerQuery.error)
      : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Konaklama #{konaklamaId} — Hesap ve Check-out
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Ek hizmet ekleyin, güncel hesap özetini inceleyin ve atomik check-out işlemini
            tamamlayın.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            to="/resepsiyon"
            className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Bugün Panosu
          </Link>
          <Link
            to="/resepsiyon/odalar"
            className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Oda Durumları
          </Link>
        </div>
      </div>

      <ErrorBox error={loadError} />

      {checkoutResult && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-5 text-sm text-emerald-900">
          <p className="font-semibold">
            Check-out başarıyla tamamlandı (Ödeme #{checkoutResult.odemeId})
          </p>
          <p className="mt-1">
            Alınan tutar: <strong>{formatCurrency(checkoutResult.tutar)}</strong> (
            {ODEME_TURU_LABELS[checkoutResult.odemeTuru]}) · Güncel oda durumu:{' '}
            <strong>{ODA_DURUM_LABELS[checkoutResult.odaDurumu]}</strong>
          </p>
          <Link
            to="/resepsiyon/odalar"
            className="mt-3 inline-block rounded-lg bg-emerald-700 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800"
          >
            Temizlik Kaydı İçin Oda Durumlarına Git
          </Link>
        </div>
      )}

      {/* Hesap Özeti Kartları (C8) */}
      <div className="grid grid-cols-2 gap-4 sm:grid-cols-5">
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Oda Tutarı</p>
          <p className="mt-1 text-lg font-bold text-slate-900">
            {hesap ? formatCurrency(hesap.odaTutari) : '—'}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Ek Hizmetler</p>
          <p className="mt-1 text-lg font-bold text-slate-900">
            {hesap ? formatCurrency(hesap.hizmetTutari) : '—'}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Toplam Borç</p>
          <p className="mt-1 text-lg font-bold text-slate-900">
            {hesap ? formatCurrency(hesap.toplam) : '—'}
          </p>
        </div>
        <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4 shadow-sm">
          <p className="text-xs font-medium text-emerald-800">Ödenen</p>
          <p className="mt-1 text-lg font-bold text-emerald-900">
            {hesap ? formatCurrency(hesap.odenen) : '—'}
          </p>
        </div>
        <div className="rounded-xl border border-indigo-200 bg-indigo-50/60 p-4 shadow-sm">
          <p className="text-xs font-medium text-indigo-800">Kalan Borç</p>
          <p className="mt-1 text-lg font-bold text-indigo-900">
            {hesap ? formatCurrency(hesap.kalan) : '—'}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        {/* Sol: Ek Hizmetler (C6 + C7) */}
        <div className="space-y-6 lg:col-span-2">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-semibold text-slate-900">Ek Hizmet Ekle</h2>
            <ErrorBox error={serviceError} className="mt-3" />

            <form
              onSubmit={handleAddService}
              className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-4 sm:items-end"
            >
              <div className="sm:col-span-2">
                <label htmlFor="ekHizmet" className="block text-xs font-medium text-slate-700">
                  Hizmet
                </label>
                <select
                  id="ekHizmet"
                  value={effectiveHizmetId}
                  onChange={(e) => setSelectedHizmetId(e.target.value)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  {ekHizmetlerQuery.data?.map((eh) => (
                    <option key={eh.id} value={eh.id}>
                      {eh.hizmetAdi} — {formatCurrency(eh.birimFiyat)}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="adet" className="block text-xs font-medium text-slate-700">
                  Adet
                </label>
                <input
                  id="adet"
                  type="number"
                  min={1}
                  max={100}
                  required
                  value={adet}
                  onChange={(e) => setAdet(Number(e.target.value))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <button
                type="submit"
                disabled={addServiceMutation.isPending || !effectiveHizmetId}
                className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {addServiceMutation.isPending ? 'Ekleniyor...' : 'Hizmet Ekle'}
              </button>
            </form>
          </section>

          <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
            <div className="border-b border-slate-200 bg-slate-50 px-5 py-3.5">
              <h2 className="text-base font-semibold text-slate-900">
                Eklenen Hizmetler ({hizmetlerQuery.data?.length ?? 0})
              </h2>
            </div>

            {hizmetlerQuery.isLoading ? (
              <div className="space-y-3 p-6">
                <div className="h-9 animate-pulse rounded bg-slate-100" />
                <div className="h-9 animate-pulse rounded bg-slate-100" />
              </div>
            ) : !hizmetlerQuery.data || hizmetlerQuery.data.length === 0 ? (
              <div className="p-8 text-center text-sm text-slate-500">
                Bu konaklamaya henüz ek hizmet eklenmemiş.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                    <tr>
                      <th className="px-5 py-3">Hizmet</th>
                      <th className="px-5 py-3">Adet</th>
                      <th className="px-5 py-3 text-right">Birim Fiyat</th>
                      <th className="px-5 py-3 text-right">Tutar</th>
                      <th className="px-5 py-3">Tarih</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 bg-white">
                    {hizmetlerQuery.data.map((item) => (
                      <tr key={item.id}>
                        <td className="whitespace-nowrap px-5 py-3 font-medium text-slate-900">
                          {item.hizmetAdi}
                        </td>
                        <td className="whitespace-nowrap px-5 py-3 text-slate-700">
                          ×{item.adet}
                        </td>
                        <td className="whitespace-nowrap px-5 py-3 text-right text-slate-700">
                          {formatCurrency(item.birimFiyat)}
                        </td>
                        <td className="whitespace-nowrap px-5 py-3 text-right font-semibold text-slate-900">
                          {formatCurrency(item.tutar)}
                        </td>
                        <td className="whitespace-nowrap px-5 py-3 text-xs text-slate-500">
                          {formatDateTime(item.tarih)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>

        {/* Sağ: Check-out ve Ödeme Formu (C9) */}
        <section className="h-fit rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-base font-semibold text-slate-900">Check-out & Ödeme</h2>
          <p className="mt-1 text-xs text-slate-500">
            Ödeme kalan borca tam eşit olmalıdır; farklı tutarda veritabanı işlemi otomatik olarak
            geri alınır (ROLLBACK).
          </p>

          <ErrorBox error={checkoutError} className="mt-4" />

          <form onSubmit={handleCheckout} className="mt-4 space-y-4">
            <div>
              <label htmlFor="tutar" className="block text-sm font-medium text-slate-700">
                Ödeme Tutarı (₺)
              </label>
              <input
                id="tutar"
                type="number"
                step="0.01"
                min="0.01"
                required
                value={tutarInputValue}
                onChange={(e) => setCustomTutar(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              />
              {hesap && (
                <button
                  type="button"
                  onClick={() => setCustomTutar(hesap.kalan.toFixed(2))}
                  className="mt-1 text-xs font-medium text-indigo-600 hover:text-indigo-500"
                >
                  Kalan borcu doldur ({formatCurrency(hesap.kalan)})
                </button>
              )}
            </div>

            <div>
              <label htmlFor="odemeTuru" className="block text-sm font-medium text-slate-700">
                Ödeme Türü
              </label>
              <select
                id="odemeTuru"
                value={odemeTuru}
                onChange={(e) => setOdemeTuru(e.target.value as OdemeTuru)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              >
                {(['KART', 'NAKIT'] as const).map((tur) => (
                  <option key={tur} value={tur}>
                    {ODEME_TURU_LABELS[tur]}
                  </option>
                ))}
              </select>
            </div>

            <button
              type="submit"
              disabled={checkoutMutation.isPending || isClosed || !tutarInputValue}
              className="w-full rounded-lg bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {checkoutMutation.isPending
                ? 'Check-out yapılıyor...'
                : isClosed
                  ? 'Konaklama Kapandı'
                  : 'Ödemeyi Al ve Check-out Yap'}
            </button>
          </form>
        </section>
      </div>
    </div>
  );
}
