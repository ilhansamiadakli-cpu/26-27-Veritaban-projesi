import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link } from 'react-router-dom';
import { extractApiError } from '../../api/client';
import { resepsiyonApi } from '../../api/resepsiyonApi';
import type { ApiError, RezervasyonDto, RezervasyonDurumu } from '../../api/types';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency, formatDate, todayIsoDate } from '../../lib/format';
import { REZERVASYON_DURUM_LABELS } from '../../lib/labels';

const STATUS_BADGE_CLASSES: Record<RezervasyonDurumu, string> = {
  BEKLEMEDE: 'bg-amber-100 text-amber-800',
  ONAYLI: 'bg-emerald-100 text-emerald-800',
  IPTAL: 'bg-red-100 text-red-800',
  TAMAMLANDI: 'bg-slate-100 text-slate-700',
};

const ALL_STATUSES: RezervasyonDurumu[] = ['BEKLEMEDE', 'ONAYLI', 'IPTAL', 'TAMAMLANDI'];

export function RezervasyonlarPage() {
  const queryClient = useQueryClient();

  const [durumFilter, setDurumFilter] = useState<RezervasyonDurumu | ''>('');
  const [tarihFilter, setTarihFilter] = useState<string>('');
  const [actionError, setActionError] = useState<ApiError | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [cancelTarget, setCancelTarget] = useState<RezervasyonDto | null>(null);
  const [cancelError, setCancelError] = useState<ApiError | null>(null);

  const query = useQuery({
    queryKey: ['resepsiyon-rezervasyonlar', durumFilter, tarihFilter],
    queryFn: () =>
      resepsiyonApi.getRezervasyonlar({
        ...(durumFilter ? { durum: durumFilter } : {}),
        ...(tarihFilter ? { tarih: tarihFilter } : {}),
      }),
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['resepsiyon-rezervasyonlar'] });
    void queryClient.invalidateQueries({ queryKey: ['resepsiyon-bugun'] });
    void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
  };

  const approveMutation = useMutation({
    mutationFn: resepsiyonApi.onaylaRezervasyon,
    onMutate: (id) => {
      setActionError(null);
      setBusyId(id);
    },
    onSuccess: (updated) => {
      toast.success(`#${updated.id} onaylandı ve bilgilendirme e-postası gönderildi.`);
      invalidateAll();
    },
    onError: (err) => {
      setActionError(extractApiError(err));
    },
    onSettled: () => setBusyId(null),
  });

  const checkinMutation = useMutation({
    mutationFn: (rezervasyonId: number) => resepsiyonApi.checkin({ rezervasyonId }),
    onMutate: (id) => {
      setActionError(null);
      setBusyId(id);
    },
    onSuccess: (res) => {
      toast.success(`Oda ${res.odaNo} için check-in yapıldı (Konaklama #${res.konaklamaId}).`);
      invalidateAll();
    },
    onError: (err) => {
      setActionError(extractApiError(err));
    },
    onSettled: () => setBusyId(null),
  });

  const cancelMutation = useMutation({
    mutationFn: resepsiyonApi.iptalRezervasyon,
    onSuccess: (updated) => {
      setCancelError(null);
      setCancelTarget(null);
      toast.success(`#${updated.id} numaralı rezervasyon iptal edildi.`);
      invalidateAll();
    },
    onError: (err) => {
      setCancelError(extractApiError(err));
    },
  });

  const listError = query.error ? extractApiError(query.error) : null;
  const today = todayIsoDate();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Rezervasyon Yönetimi</h1>
        <p className="mt-1 text-sm text-slate-600">
          Rezervasyonları durum veya tarihe göre filtreleyin; bekleyenleri onaylayın, iptal edin
          veya günü gelenler için check-in başlatın.
        </p>
      </div>

      <div className="flex flex-wrap items-end gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <label htmlFor="durumFilter" className="block text-xs font-medium text-slate-700">
            Durum
          </label>
          <select
            id="durumFilter"
            value={durumFilter}
            onChange={(e) => setDurumFilter(e.target.value as RezervasyonDurumu | '')}
            className="mt-1 block w-44 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            <option value="">Tümü</option>
            {ALL_STATUSES.map((status) => (
              <option key={status} value={status}>
                {REZERVASYON_DURUM_LABELS[status]}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="tarihFilter" className="block text-xs font-medium text-slate-700">
            Aktif Tarih
          </label>
          <input
            id="tarihFilter"
            type="date"
            value={tarihFilter}
            onChange={(e) => setTarihFilter(e.target.value)}
            className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>

        {(durumFilter || tarihFilter) && (
          <button
            type="button"
            onClick={() => {
              setDurumFilter('');
              setTarihFilter('');
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            Filtreleri Temizle
          </button>
        )}

        <div className="ml-auto text-xs text-slate-500">
          {query.data ? `${query.data.length} kayıt listeleniyor` : ''}
        </div>
      </div>

      <ErrorBox error={listError} />
      <ErrorBox error={actionError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !query.data || query.data.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            Seçilen filtrelere uygun rezervasyon bulunamadı.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">No</th>
                  <th className="px-4 py-3">Misafir</th>
                  <th className="px-4 py-3">Oda</th>
                  <th className="px-4 py-3">Giriş – Çıkış</th>
                  <th className="px-4 py-3 text-right">Tutar</th>
                  <th className="px-4 py-3">Durum</th>
                  <th className="px-4 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((rez) => {
                  const canApprove = rez.durum === 'BEKLEMEDE';
                  const canCancel =
                    (rez.durum === 'BEKLEMEDE' || rez.durum === 'ONAYLI') &&
                    rez.konaklamaId === null;
                  const canCheckin =
                    rez.durum === 'ONAYLI' &&
                    rez.konaklamaId === null &&
                    rez.girisTarihi <= today &&
                    today < rez.cikisTarihi;

                  return (
                    <tr key={rez.id} className="hover:bg-slate-50">
                      <td className="whitespace-nowrap px-4 py-3 font-medium text-slate-900">
                        #{rez.id}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3">
                        <div className="font-medium text-slate-900">{rez.misafirAdSoyad}</div>
                        <div className="text-xs text-slate-500">{rez.misafirEposta}</div>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-slate-800">
                        <span className="font-semibold">{rez.odaNo}</span>{' '}
                        <span className="text-xs text-slate-500">({rez.tipAdi})</span>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-slate-700">
                        <div>
                          {formatDate(rez.girisTarihi)} – {formatDate(rez.cikisTarihi)}
                        </div>
                        <div className="text-xs text-slate-500">
                          {rez.geceSayisi} gece · {rez.kisiSayisi} kişi
                        </div>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right font-semibold text-slate-900">
                        {formatCurrency(rez.odaTutari)}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_BADGE_CLASSES[rez.durum]}`}
                        >
                          {REZERVASYON_DURUM_LABELS[rez.durum]}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right">
                        <div className="inline-flex items-center gap-1.5">
                          {canApprove && (
                            <button
                              type="button"
                              onClick={() => approveMutation.mutate(rez.id)}
                              disabled={busyId === rez.id}
                              className="rounded-lg bg-indigo-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                            >
                              {busyId === rez.id ? 'Onaylanıyor...' : 'Onayla'}
                            </button>
                          )}
                          {canCheckin && (
                            <button
                              type="button"
                              onClick={() => checkinMutation.mutate(rez.id)}
                              disabled={busyId === rez.id}
                              className="rounded-lg bg-emerald-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
                            >
                              {busyId === rez.id ? 'İşleniyor...' : 'Check-in'}
                            </button>
                          )}
                          {canCancel && (
                            <button
                              type="button"
                              onClick={() => {
                                setCancelTarget(rez);
                                setCancelError(null);
                              }}
                              className="rounded-lg border border-red-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50"
                            >
                              İptal
                            </button>
                          )}
                          {rez.konaklamaId !== null && (
                            <Link
                              to={`/resepsiyon/konaklama/${rez.konaklamaId}`}
                              className="rounded-lg border border-indigo-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
                            >
                              Konaklama #{rez.konaklamaId}
                            </Link>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {cancelTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="res-iptal-title"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 id="res-iptal-title" className="text-lg font-semibold text-slate-900">
              Rezervasyon İptali
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>{cancelTarget.misafirAdSoyad}</strong> adına kayıtlı{' '}
              <strong>#{cancelTarget.id}</strong> (Oda {cancelTarget.odaNo}) rezervasyonunu iptal
              etmek istediğinizden emin misiniz?
            </p>

            <ErrorBox error={cancelError} className="mt-4" />

            <div className="mt-6 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setCancelTarget(null)}
                disabled={cancelMutation.isPending}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Vazgeç
              </button>
              <button
                type="button"
                onClick={() => cancelMutation.mutate(cancelTarget.id)}
                disabled={cancelMutation.isPending}
                className="rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700 disabled:opacity-60"
              >
                {cancelMutation.isPending ? 'İptal ediliyor...' : 'Evet, İptal Et'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
