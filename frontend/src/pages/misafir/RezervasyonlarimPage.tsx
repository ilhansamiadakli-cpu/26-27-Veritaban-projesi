import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link } from 'react-router-dom';
import { extractApiError } from '../../api/client';
import { misafirApi } from '../../api/misafirApi';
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

function canGuestCancel(rez: RezervasyonDto): boolean {
  const validStatus = rez.durum === 'BEKLEMEDE' || rez.durum === 'ONAYLI';
  return validStatus && rez.konaklamaId === null && rez.girisTarihi > todayIsoDate();
}

export function RezervasyonlarimPage() {
  const queryClient = useQueryClient();
  const [cancelTarget, setCancelTarget] = useState<RezervasyonDto | null>(null);
  const [cancelError, setCancelError] = useState<ApiError | null>(null);

  const query = useQuery({
    queryKey: ['benim-rezervasyonlarim'],
    queryFn: misafirApi.getBenimRezervasyonlarim,
  });

  const cancelMutation = useMutation({
    mutationFn: misafirApi.cancelRezervasyon,
    onSuccess: (updated) => {
      setCancelError(null);
      setCancelTarget(null);
      toast.success(`#${updated.id} numaralı rezervasyon iptal edildi.`);
      void queryClient.invalidateQueries({ queryKey: ['benim-rezervasyonlarim'] });
      void queryClient.invalidateQueries({ queryKey: ['musait-odalar'] });
    },
    onError: (err) => {
      setCancelError(extractApiError(err));
    },
  });

  const listError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Rezervasyonlarım</h1>
          <p className="mt-1 text-sm text-slate-600">
            Aktif ve geçmiş tüm rezervasyonlarınızın durumunu takip edin.
          </p>
        </div>
        <Link
          to="/misafir/ara"
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-indigo-700"
        >
          Yeni Rezervasyon Yap
        </Link>
      </div>

      <ErrorBox error={listError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !query.data || query.data.length === 0 ? (
          <div className="p-10 text-center">
            <p className="text-sm font-medium text-slate-900">Henüz rezervasyonunuz bulunmuyor.</p>
            <p className="mt-1 text-xs text-slate-500">
              Müsait odaları inceleyip ilk rezervasyonunuzu oluşturabilirsiniz.
            </p>
            <Link
              to="/misafir/ara"
              className="mt-4 inline-block rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              Oda Ara
            </Link>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">No</th>
                  <th className="px-5 py-3">Oda</th>
                  <th className="px-5 py-3">Giriş – Çıkış</th>
                  <th className="px-5 py-3">Gece / Kişi</th>
                  <th className="px-5 py-3 text-right">Oda Tutarı</th>
                  <th className="px-5 py-3">Durum</th>
                  <th className="px-5 py-3 text-right">İşlem</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((rez) => (
                  <tr key={rez.id} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-medium text-slate-900">
                      #{rez.id}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-800">
                      <span className="font-semibold">{rez.odaNo}</span>{' '}
                      <span className="text-slate-500">({rez.tipAdi})</span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {formatDate(rez.girisTarihi)} – {formatDate(rez.cikisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {rez.geceSayisi} gece · {rez.kisiSayisi} kişi
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-slate-900">
                      {formatCurrency(rez.odaTutari)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_BADGE_CLASSES[rez.durum]}`}
                      >
                        {REZERVASYON_DURUM_LABELS[rez.durum]}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right">
                      {canGuestCancel(rez) ? (
                        <button
                          type="button"
                          onClick={() => {
                            setCancelTarget(rez);
                            setCancelError(null);
                          }}
                          className="rounded-lg border border-red-300 bg-white px-3 py-1.5 text-xs font-semibold text-red-700 transition-colors hover:bg-red-50"
                        >
                          İptal Et
                        </button>
                      ) : (
                        <span className="text-xs text-slate-400">—</span>
                      )}
                    </td>
                  </tr>
                ))}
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
          aria-labelledby="iptal-modal-title"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 id="iptal-modal-title" className="text-lg font-semibold text-slate-900">
              Rezervasyon İptali
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>#{cancelTarget.id}</strong> numaralı,{' '}
              <strong>
                {formatDate(cancelTarget.girisTarihi)} – {formatDate(cancelTarget.cikisTarihi)}
              </strong>{' '}
              tarihli <strong>Oda {cancelTarget.odaNo}</strong> rezervasyonunuzu iptal etmek
              istediğinizden emin misiniz? Bu işlem geri alınamaz.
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
                className="rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700 disabled:cursor-not-allowed disabled:opacity-60"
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
