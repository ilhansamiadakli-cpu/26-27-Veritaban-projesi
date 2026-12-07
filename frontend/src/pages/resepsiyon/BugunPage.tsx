import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link } from 'react-router-dom';
import { extractApiError } from '../../api/client';
import { resepsiyonApi } from '../../api/resepsiyonApi';
import type { ApiError, BugunIslemDurumu } from '../../api/types';
import { ErrorBox } from '../../components/ErrorBox';
import { formatDate } from '../../lib/format';
import { ISLEM_DURUM_LABELS } from '../../lib/labels';

const ISLEM_BADGE_CLASSES: Record<BugunIslemDurumu, string> = {
  BEKLIYOR: 'bg-amber-100 text-amber-800',
  TAMAMLANDI: 'bg-emerald-100 text-emerald-800',
};

export function BugunPage() {
  const queryClient = useQueryClient();
  const [actionError, setActionError] = useState<ApiError | null>(null);
  const [checkingInRezId, setCheckingInRezId] = useState<number | null>(null);

  const query = useQuery({
    queryKey: ['resepsiyon-bugun'],
    queryFn: resepsiyonApi.getBugunHareketler,
  });

  const checkinMutation = useMutation({
    mutationFn: (rezervasyonId: number) => resepsiyonApi.checkin({ rezervasyonId }),
    onMutate: (rezervasyonId) => {
      setActionError(null);
      setCheckingInRezId(rezervasyonId);
    },
    onSuccess: (res) => {
      toast.success(`Oda ${res.odaNo} için check-in tamamlandı (Konaklama #${res.konaklamaId}).`);
      void queryClient.invalidateQueries({ queryKey: ['resepsiyon-bugun'] });
      void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
      void queryClient.invalidateQueries({ queryKey: ['resepsiyon-rezervasyonlar'] });
    },
    onError: (err) => {
      setActionError(extractApiError(err));
    },
    onSettled: () => {
      setCheckingInRezId(null);
    },
  });

  const listError = query.error ? extractApiError(query.error) : null;
  const rows = query.data ?? [];
  const girisler = rows.filter((item) => item.hareket === 'GIRIS');
  const cikislar = rows.filter((item) => item.hareket === 'CIKIS');

  const bekleyenGiris = girisler.filter((item) => item.islemDurumu === 'BEKLIYOR').length;
  const bekleyenCikis = cikislar.filter((item) => item.islemDurumu === 'BEKLIYOR').length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Resepsiyon — Bugün
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Bugün giriş ve çıkış yapacak misafirleri takip edin; tek tıkla check-in veya check-out
            ekranına geçin.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            to="/resepsiyon/rezervasyonlar"
            className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Tüm Rezervasyonlar
          </Link>
          <Link
            to="/resepsiyon/odalar"
            className="rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
          >
            Oda Durum Panosu
          </Link>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Bugün Giriş</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{girisler.length}</p>
        </div>
        <div className="rounded-xl border border-amber-200 bg-amber-50/50 p-4 shadow-sm">
          <p className="text-xs font-medium text-amber-800">Bekleyen Giriş</p>
          <p className="mt-1 text-2xl font-bold text-amber-900">{bekleyenGiris}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Bugün Çıkış</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{cikislar.length}</p>
        </div>
        <div className="rounded-xl border border-indigo-200 bg-indigo-50/50 p-4 shadow-sm">
          <p className="text-xs font-medium text-indigo-800">Bekleyen Çıkış</p>
          <p className="mt-1 text-2xl font-bold text-indigo-900">{bekleyenCikis}</p>
        </div>
      </div>

      <ErrorBox error={listError} />
      <ErrorBox error={actionError} />

      {/* Bugün Girişler */}
      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 bg-slate-50 px-5 py-3.5">
          <h2 className="text-base font-semibold text-slate-900">
            Bugün Girişler ({girisler.length})
          </h2>
        </div>

        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : girisler.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-500">
            Bugün için beklenen giriş kaydı bulunmuyor.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Oda</th>
                  <th className="px-5 py-3">Misafir</th>
                  <th className="px-5 py-3">Telefon</th>
                  <th className="px-5 py-3">Tarihler</th>
                  <th className="px-5 py-3">Kişi</th>
                  <th className="px-5 py-3">İşlem Durumu</th>
                  <th className="px-5 py-3 text-right">İşlem</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {girisler.map((item) => (
                  <tr key={`giris-${item.rezervasyonId}`} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {item.odaNo}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span className="font-medium text-slate-900">{item.misafirAdSoyad}</span>
                      <span className="ml-1.5 text-xs text-slate-400">
                        (Rez #{item.rezervasyonId})
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {item.telefon}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {formatDate(item.girisTarihi)} – {formatDate(item.cikisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {item.kisiSayisi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${ISLEM_BADGE_CLASSES[item.islemDurumu]}`}
                      >
                        {ISLEM_DURUM_LABELS[item.islemDurumu]}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right">
                      {item.islemDurumu === 'BEKLIYOR' ? (
                        <button
                          type="button"
                          onClick={() => checkinMutation.mutate(item.rezervasyonId)}
                          disabled={checkingInRezId === item.rezervasyonId}
                          className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-60"
                        >
                          {checkingInRezId === item.rezervasyonId
                            ? 'İşleniyor...'
                            : 'Check-in Yap'}
                        </button>
                      ) : item.konaklamaId !== null ? (
                        <Link
                          to={`/resepsiyon/konaklama/${item.konaklamaId}`}
                          className="rounded-lg border border-indigo-300 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
                        >
                          Konaklama #{item.konaklamaId}
                        </Link>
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
      </section>

      {/* Bugün Çıkışlar */}
      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 bg-slate-50 px-5 py-3.5">
          <h2 className="text-base font-semibold text-slate-900">
            Bugün Çıkışlar ({cikislar.length})
          </h2>
        </div>

        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : cikislar.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-500">
            Bugün için beklenen çıkış kaydı bulunmuyor.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Oda</th>
                  <th className="px-5 py-3">Misafir</th>
                  <th className="px-5 py-3">Telefon</th>
                  <th className="px-5 py-3">Tarihler</th>
                  <th className="px-5 py-3">Kişi</th>
                  <th className="px-5 py-3">İşlem Durumu</th>
                  <th className="px-5 py-3 text-right">İşlem</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {cikislar.map((item) => (
                  <tr key={`cikis-${item.rezervasyonId}`} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {item.odaNo}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span className="font-medium text-slate-900">{item.misafirAdSoyad}</span>
                      <span className="ml-1.5 text-xs text-slate-400">
                        (Kon #{item.konaklamaId})
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {item.telefon}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {formatDate(item.girisTarihi)} – {formatDate(item.cikisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {item.kisiSayisi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${ISLEM_BADGE_CLASSES[item.islemDurumu]}`}
                      >
                        {ISLEM_DURUM_LABELS[item.islemDurumu]}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right">
                      {item.konaklamaId !== null ? (
                        <Link
                          to={`/resepsiyon/konaklama/${item.konaklamaId}`}
                          className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                            item.islemDurumu === 'BEKLIYOR'
                              ? 'bg-indigo-600 text-white hover:bg-indigo-700'
                              : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                          }`}
                        >
                          {item.islemDurumu === 'BEKLIYOR' ? 'Hesap / Check-out' : 'Hesap Özeti'}
                        </Link>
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
      </section>
    </div>
  );
}
