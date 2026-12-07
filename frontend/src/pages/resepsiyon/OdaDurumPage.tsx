import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Link } from 'react-router-dom';
import { extractApiError } from '../../api/client';
import { resepsiyonApi } from '../../api/resepsiyonApi';
import type { ApiError, OdaDurumDto, OdaDurumu, TemizlikDurumu } from '../../api/types';
import { ErrorBox } from '../../components/ErrorBox';
import { formatDate, formatDateTime } from '../../lib/format';
import { ODA_DURUM_LABELS, TEMIZLIK_DURUM_LABELS } from '../../lib/labels';

const CARD_CLASSES: Record<OdaDurumu, string> = {
  BOS: 'border-emerald-200 bg-emerald-50/40',
  DOLU: 'border-red-200 bg-red-50/40',
  TEMIZLIKTE: 'border-amber-200 bg-amber-50/60',
  BAKIMDA: 'border-slate-300 bg-slate-100/80',
};

const BADGE_CLASSES: Record<OdaDurumu, string> = {
  BOS: 'bg-emerald-100 text-emerald-800',
  DOLU: 'bg-red-100 text-red-800',
  TEMIZLIKTE: 'bg-amber-100 text-amber-800',
  BAKIMDA: 'bg-slate-200 text-slate-700',
};

const ALL_STATUSES: OdaDurumu[] = ['BOS', 'DOLU', 'TEMIZLIKTE', 'BAKIMDA'];

export function OdaDurumPage() {
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState<OdaDurumu | 'ALL'>('ALL');
  const [cleaningRoom, setCleaningRoom] = useState<OdaDurumDto | null>(null);
  const [selectedPersonelId, setSelectedPersonelId] = useState<string>('');
  const [cleaningDurum, setCleaningDurum] = useState<TemizlikDurumu>('TAMAMLANDI');
  const [cleaningError, setCleaningError] = useState<ApiError | null>(null);

  const odalarQuery = useQuery({
    queryKey: ['oda-durumlari'],
    queryFn: resepsiyonApi.getOdaDurumlari,
  });

  const katGorevlisiQuery = useQuery({
    queryKey: ['personel', 'KAT_GOREVLISI'],
    queryFn: () => resepsiyonApi.getPersonel('KAT_GOREVLISI'),
  });

  const cleaningMutation = useMutation({
    mutationFn: resepsiyonApi.createTemizlikKaydi,
    onSuccess: (res) => {
      const odaNo = cleaningRoom?.odaNo ?? `#${res.odaId}`;
      setCleaningError(null);
      setCleaningRoom(null);
      toast.success(
        `Oda ${odaNo} için temizlik kaydedildi — yeni durum: ${ODA_DURUM_LABELS[res.odaDurum]}.`,
      );
      void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
    },
    onError: (err) => {
      setCleaningError(extractApiError(err));
    },
  });

  const rooms = odalarQuery.data ?? [];
  const filteredRooms =
    statusFilter === 'ALL' ? rooms : rooms.filter((room) => room.durum === statusFilter);

  const effectivePersonelId =
    selectedPersonelId ||
    (katGorevlisiQuery.data && katGorevlisiQuery.data.length > 0
      ? String(katGorevlisiQuery.data[0].id)
      : '');

  const openCleaningModal = (room: OdaDurumDto) => {
    setCleaningRoom(room);
    setCleaningDurum('TAMAMLANDI');
    setCleaningError(null);
  };

  const handleCleaningSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!cleaningRoom || !effectivePersonelId) {
      return;
    }
    setCleaningError(null);
    cleaningMutation.mutate({
      odaId: cleaningRoom.odaId,
      personelId: Number(effectivePersonelId),
      durum: cleaningDurum,
    });
  };

  const listError = odalarQuery.error ? extractApiError(odalarQuery.error) : null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Oda Durumları & Temizlik
        </h1>
        <p className="mt-1 text-sm text-slate-600">
          Tüm odaların anlık durumlarını, aktif misafirleri ve son temizlik tarihlerini izleyin;
          temizlikteki odalar için temizlik kaydı oluşturun.
        </p>
      </div>

      {/* Durum filtreleri */}
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={() => setStatusFilter('ALL')}
          className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition-colors ${
            statusFilter === 'ALL'
              ? 'bg-slate-900 text-white'
              : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
          }`}
        >
          Tümü ({rooms.length})
        </button>
        {ALL_STATUSES.map((st) => {
          const count = rooms.filter((r) => r.durum === st).length;
          return (
            <button
              key={st}
              type="button"
              onClick={() => setStatusFilter(st)}
              className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition-colors ${
                statusFilter === st
                  ? 'bg-indigo-600 text-white'
                  : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              {ODA_DURUM_LABELS[st]} ({count})
            </button>
          );
        })}
      </div>

      <ErrorBox error={listError} />

      {odalarQuery.isLoading ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {[1, 2, 3, 4, 5, 6, 7, 8].map((n) => (
            <div key={n} className="h-40 animate-pulse rounded-xl bg-slate-200/70" />
          ))}
        </div>
      ) : filteredRooms.length === 0 ? (
        <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Bu durumda oda bulunmuyor.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {filteredRooms.map((room) => (
            <div
              key={room.odaId}
              className={`flex flex-col justify-between rounded-xl border p-4 shadow-sm ${CARD_CLASSES[room.durum]}`}
            >
              <div>
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h2 className="text-lg font-bold text-slate-900">Oda {room.odaNo}</h2>
                    <p className="text-xs text-slate-600">
                      {room.kat}. Kat · {room.tipAdi}
                    </p>
                  </div>
                  <span
                    className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${BADGE_CLASSES[room.durum]}`}
                  >
                    {ODA_DURUM_LABELS[room.durum]}
                  </span>
                </div>

                <dl className="mt-3 space-y-1 text-xs text-slate-700">
                  <div className="flex justify-between gap-2">
                    <dt className="text-slate-500">Son Temizlik</dt>
                    <dd className="font-medium">{formatDateTime(room.sonTemizlikTarihi)}</dd>
                  </div>
                  {room.aktifMisafir && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-slate-500">Aktif Misafir</dt>
                      <dd className="font-semibold text-slate-900">{room.aktifMisafir}</dd>
                    </div>
                  )}
                  {room.planlananCikis && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-slate-500">Planlanan Çıkış</dt>
                      <dd className="font-medium">{formatDate(room.planlananCikis)}</dd>
                    </div>
                  )}
                </dl>
              </div>

              <div className="mt-4 pt-2">
                {room.durum === 'DOLU' && room.aktifKonaklamaId !== null && (
                  <Link
                    to={`/resepsiyon/konaklama/${room.aktifKonaklamaId}`}
                    className="block w-full rounded-lg bg-indigo-600 px-3 py-1.5 text-center text-xs font-semibold text-white hover:bg-indigo-700"
                  >
                    Hesap / Check-out
                  </Link>
                )}

                {room.durum === 'TEMIZLIKTE' && (
                  <button
                    type="button"
                    onClick={() => openCleaningModal(room)}
                    className="w-full rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-700"
                  >
                    Temizlik Kaydı Ekle
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {cleaningRoom && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="temizlik-modal-title"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 id="temizlik-modal-title" className="text-lg font-semibold text-slate-900">
              Temizlik Kaydı — Oda {cleaningRoom.odaNo}
            </h2>
            <p className="mt-1 text-xs text-slate-500">
              &ldquo;Tamamlandı&rdquo; seçildiğinde oda tetikleyici ile otomatik olarak Boş durumuna
              döner.
            </p>

            <ErrorBox error={cleaningError} className="mt-4" />

            <form onSubmit={handleCleaningSubmit} className="mt-4 space-y-4">
              <div>
                <label htmlFor="katGorevlisi" className="block text-sm font-medium text-slate-700">
                  Kat Görevlisi
                </label>
                <select
                  id="katGorevlisi"
                  required
                  value={effectivePersonelId}
                  onChange={(e) => setSelectedPersonelId(e.target.value)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  {katGorevlisiQuery.data?.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.ad} {p.soyad}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="temizlikDurum" className="block text-sm font-medium text-slate-700">
                  Sonuç
                </label>
                <select
                  id="temizlikDurum"
                  value={cleaningDurum}
                  onChange={(e) => setCleaningDurum(e.target.value as TemizlikDurumu)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  {(['TAMAMLANDI', 'BAKIM_GEREKLI'] as const).map((durum) => (
                    <option key={durum} value={durum}>
                      {TEMIZLIK_DURUM_LABELS[durum]}
                    </option>
                  ))}
                </select>
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setCleaningRoom(null)}
                  disabled={cleaningMutation.isPending}
                  className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Vazgeç
                </button>
                <button
                  type="submit"
                  disabled={cleaningMutation.isPending || !effectivePersonelId}
                  className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
                >
                  {cleaningMutation.isPending ? 'Kaydediliyor...' : 'Kaydet'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
