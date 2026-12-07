import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import { misafirApi, type MusaitOdaParams } from '../../api/misafirApi';
import type { ApiError, MusaitOdaDto } from '../../api/types';
import { ErrorBox } from '../../components/ErrorBox';
import { addDaysIsoDate, formatCurrency, formatDate, todayIsoDate } from '../../lib/format';

export function OdaAraPage() {
  const queryClient = useQueryClient();

  const [girisInput, setGirisInput] = useState<string>(() => addDaysIsoDate(1));
  const [cikisInput, setCikisInput] = useState<string>(() => addDaysIsoDate(3));
  const [odaTipiInput, setOdaTipiInput] = useState<string>('');
  const [kisiInput, setKisiInput] = useState<string>('1');

  const [searchParams, setSearchParams] = useState<MusaitOdaParams>(() => ({
    giris: addDaysIsoDate(1),
    cikis: addDaysIsoDate(3),
    kisi: 1,
  }));

  const [selectedRoom, setSelectedRoom] = useState<MusaitOdaDto | null>(null);
  const [modalKisi, setModalKisi] = useState<number>(1);
  const [bookingError, setBookingError] = useState<ApiError | null>(null);

  const odaTipleriQuery = useQuery({
    queryKey: ['oda-tipleri'],
    queryFn: misafirApi.getOdaTipleri,
  });

  const musaitOdalarQuery = useQuery({
    queryKey: ['musait-odalar', searchParams],
    queryFn: () => misafirApi.getMusaitOdalar(searchParams),
  });

  const fiyatQuery = useQuery({
    queryKey: ['oda-fiyat', selectedRoom?.odaId, searchParams.giris, searchParams.cikis],
    queryFn: () =>
      misafirApi.getOdaFiyat(selectedRoom!.odaId, searchParams.giris, searchParams.cikis),
    enabled: selectedRoom !== null,
  });

  const createMutation = useMutation({
    mutationFn: misafirApi.createRezervasyon,
    onSuccess: (created) => {
      setBookingError(null);
      setSelectedRoom(null);
      toast.success(`#${created.id} numaralı rezervasyonunuz oluşturuldu.`);
      void queryClient.invalidateQueries({ queryKey: ['musait-odalar'] });
      void queryClient.invalidateQueries({ queryKey: ['benim-rezervasyonlarim'] });
    },
    onError: (err) => {
      setBookingError(extractApiError(err));
    },
  });

  const handleSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const parsedTipId = odaTipiInput ? Number(odaTipiInput) : undefined;
    const parsedKisi = kisiInput ? Number(kisiInput) : undefined;
    setSearchParams({
      giris: girisInput,
      cikis: cikisInput,
      ...(parsedTipId ? { odaTipiId: parsedTipId } : {}),
      ...(parsedKisi ? { kisi: parsedKisi } : {}),
    });
  };

  const openBookingModal = (room: MusaitOdaDto) => {
    setSelectedRoom(room);
    setModalKisi(Math.min(Math.max(searchParams.kisi ?? 1, 1), room.kapasite));
    setBookingError(null);
  };

  const closeBookingModal = () => {
    if (createMutation.isPending) {
      return;
    }
    setSelectedRoom(null);
    setBookingError(null);
  };

  const handleBookingSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedRoom) {
      return;
    }
    setBookingError(null);
    createMutation.mutate({
      odaId: selectedRoom.odaId,
      girisTarihi: searchParams.giris,
      cikisTarihi: searchParams.cikis,
      kisiSayisi: modalKisi,
    });
  };

  const searchApiError = musaitOdalarQuery.error ? extractApiError(musaitOdalarQuery.error) : null;
  const fiyatApiError = fiyatQuery.error ? extractApiError(fiyatQuery.error) : null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Müsait Oda Ara</h1>
        <p className="mt-1 text-sm text-slate-600">
          Giriş ve çıkış tarihlerinizi seçerek uygun odaları ve sezon fiyatlarını görüntüleyin.
        </p>
      </div>

      <form
        onSubmit={handleSearch}
        className="grid grid-cols-1 gap-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:grid-cols-2 lg:grid-cols-5 lg:items-end"
      >
        <div>
          <label htmlFor="giris" className="block text-xs font-medium text-slate-700">
            Giriş Tarihi
          </label>
          <input
            id="giris"
            type="date"
            required
            min={todayIsoDate()}
            value={girisInput}
            onChange={(e) => setGirisInput(e.target.value)}
            className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>

        <div>
          <label htmlFor="cikis" className="block text-xs font-medium text-slate-700">
            Çıkış Tarihi
          </label>
          <input
            id="cikis"
            type="date"
            required
            min={girisInput || todayIsoDate()}
            value={cikisInput}
            onChange={(e) => setCikisInput(e.target.value)}
            className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>

        <div>
          <label htmlFor="odaTipi" className="block text-xs font-medium text-slate-700">
            Oda Tipi
          </label>
          <select
            id="odaTipi"
            value={odaTipiInput}
            onChange={(e) => setOdaTipiInput(e.target.value)}
            className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            <option value="">Tümü</option>
            {odaTipleriQuery.data?.map((tip) => (
              <option key={tip.id} value={tip.id}>
                {tip.tipAdi} (Maks. {tip.kapasite} kişi)
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="kisi" className="block text-xs font-medium text-slate-700">
            Kişi Sayısı
          </label>
          <input
            id="kisi"
            type="number"
            min={1}
            max={10}
            value={kisiInput}
            onChange={(e) => setKisiInput(e.target.value)}
            className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>

        <button
          type="submit"
          disabled={musaitOdalarQuery.isFetching}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {musaitOdalarQuery.isFetching ? 'Aranıyor...' : 'Müsait Odaları Ara'}
        </button>
      </form>

      <ErrorBox error={searchApiError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 px-5 py-3.5 text-sm text-slate-600">
          Arama aralığı:{' '}
          <span className="font-semibold text-slate-900">
            {formatDate(searchParams.giris)} – {formatDate(searchParams.cikis)}
          </span>
        </div>

        {musaitOdalarQuery.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : musaitOdalarQuery.data && musaitOdalarQuery.data.length === 0 ? (
          <div className="p-10 text-center">
            <p className="text-sm font-medium text-slate-900">
              Seçilen tarih ve filtrelere uygun müsait oda bulunamadı.
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Farklı bir tarih aralığı veya oda tipi deneyebilirsiniz.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Oda No</th>
                  <th className="px-5 py-3">Kat</th>
                  <th className="px-5 py-3">Oda Tipi</th>
                  <th className="px-5 py-3">Kapasite</th>
                  <th className="px-5 py-3">Gece</th>
                  <th className="px-5 py-3 text-right">Toplam Tutar</th>
                  <th className="px-5 py-3 text-right">İşlem</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {musaitOdalarQuery.data?.map((oda) => (
                  <tr key={oda.odaId} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {oda.odaNo}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">{oda.kat}. Kat</td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-800">{oda.tipAdi}</td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {oda.kapasite} kişi
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {oda.geceSayisi} gece
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-slate-900">
                      {formatCurrency(oda.toplamTutar)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right">
                      <button
                        type="button"
                        onClick={() => openBookingModal(oda)}
                        className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-indigo-700"
                      >
                        Rezervasyon Yap
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selectedRoom && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="rez-modal-title"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 id="rez-modal-title" className="text-lg font-semibold text-slate-900">
              Rezervasyon Onayı — Oda {selectedRoom.odaNo}
            </h2>
            <p className="mt-1 text-xs text-slate-500">
              {selectedRoom.tipAdi} · Maksimum {selectedRoom.kapasite} kişi
            </p>

            <div className="mt-4 rounded-lg border border-slate-200 bg-slate-50 p-4 text-sm">
              {fiyatQuery.isLoading ? (
                <p className="text-slate-500">Fiyat teklifi hesaplanıyor...</p>
              ) : fiyatApiError ? (
                <ErrorBox error={fiyatApiError} />
              ) : fiyatQuery.data ? (
                <dl className="space-y-1.5">
                  <div className="flex justify-between">
                    <dt className="text-slate-600">Giriş Tarihi</dt>
                    <dd className="font-medium text-slate-900">
                      {formatDate(fiyatQuery.data.giris)}
                    </dd>
                  </div>
                  <div className="flex justify-between">
                    <dt className="text-slate-600">Çıkış Tarihi</dt>
                    <dd className="font-medium text-slate-900">
                      {formatDate(fiyatQuery.data.cikis)}
                    </dd>
                  </div>
                  <div className="flex justify-between">
                    <dt className="text-slate-600">Konaklama Süresi</dt>
                    <dd className="font-medium text-slate-900">
                      {fiyatQuery.data.geceSayisi} gece
                    </dd>
                  </div>
                  <div className="flex justify-between border-t border-slate-200 pt-2">
                    <dt className="font-semibold text-slate-900">Toplam Oda Tutarı</dt>
                    <dd className="text-base font-bold text-indigo-700">
                      {formatCurrency(fiyatQuery.data.toplamTutar)}
                    </dd>
                  </div>
                </dl>
              ) : null}
            </div>

            <ErrorBox error={bookingError} className="mt-4" />

            <form onSubmit={handleBookingSubmit} className="mt-4 space-y-4">
              <div>
                <label htmlFor="modalKisi" className="block text-sm font-medium text-slate-700">
                  Kişi Sayısı
                </label>
                <input
                  id="modalKisi"
                  type="number"
                  min={1}
                  max={10}
                  required
                  value={modalKisi}
                  onChange={(e) => setModalKisi(Number(e.target.value))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
                <p className="mt-1 text-xs text-slate-500">
                  Bu odanın maksimum kapasitesi {selectedRoom.kapasite} kişidir.
                </p>
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={closeBookingModal}
                  disabled={createMutation.isPending}
                  className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Vazgeç
                </button>
                <button
                  type="submit"
                  disabled={createMutation.isPending || fiyatQuery.isLoading}
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
                >
                  {createMutation.isPending ? 'Oluşturuluyor...' : 'Rezervasyonu Onayla'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
