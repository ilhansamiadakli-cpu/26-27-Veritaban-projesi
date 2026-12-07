import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import type { ApiError, SezonFiyatiDto, SezonFiyatiRequest } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency, formatDate } from '../../lib/format';

interface SezonFormState {
  odaTipiId: string;
  sezonAdi: string;
  baslangicTarihi: string;
  bitisTarihi: string;
  gecelikFiyat: string;
}

export function SezonFiyatlariPage() {
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<SezonFiyatiDto | null>(null);
  const [form, setForm] = useState<SezonFormState>({
    odaTipiId: '',
    sezonAdi: '',
    baslangicTarihi: '',
    bitisTarihi: '',
    gecelikFiyat: '',
  });
  const [formError, setFormError] = useState<ApiError | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<SezonFiyatiDto | null>(null);
  const [deleteError, setDeleteError] = useState<ApiError | null>(null);

  const sezonlarQuery = useQuery({
    queryKey: ['admin-sezon-fiyatlari'],
    queryFn: yoneticiApi.getSezonFiyatlari,
  });

  const tiplerQuery = useQuery({
    queryKey: ['admin-oda-tipleri'],
    queryFn: yoneticiApi.getOdaTipleri,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['admin-sezon-fiyatlari'] });
  };

  const saveMutation = useMutation({
    mutationFn: (payload: SezonFiyatiRequest) =>
      editing
        ? yoneticiApi.updateSezonFiyati(editing.id, payload)
        : yoneticiApi.createSezonFiyati(payload),
    onSuccess: (saved) => {
      setFormError(null);
      setModalOpen(false);
      setEditing(null);
      toast.success(
        editing ? `"${saved.sezonAdi}" güncellendi.` : `"${saved.sezonAdi}" sezon fiyatı eklendi.`,
      );
      invalidate();
    },
    onError: (err) => setFormError(extractApiError(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: yoneticiApi.deleteSezonFiyati,
    onSuccess: () => {
      const name = deleteTarget?.sezonAdi ?? '';
      setDeleteError(null);
      setDeleteTarget(null);
      toast.success(`"${name}" silindi.`);
      invalidate();
    },
    onError: (err) => setDeleteError(extractApiError(err)),
  });

  const defaultTipId = tiplerQuery.data?.[0]?.id ? String(tiplerQuery.data[0].id) : '';

  const openCreate = () => {
    setEditing(null);
    setForm({
      odaTipiId: defaultTipId,
      sezonAdi: '',
      baslangicTarihi: '',
      bitisTarihi: '',
      gecelikFiyat: '',
    });
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (item: SezonFiyatiDto) => {
    setEditing(item);
    setForm({
      odaTipiId: String(item.odaTipiId),
      sezonAdi: item.sezonAdi,
      baslangicTarihi: item.baslangicTarihi,
      bitisTarihi: item.bitisTarihi,
      gecelikFiyat: item.gecelikFiyat.toFixed(2),
    });
    setFormError(null);
    setModalOpen(true);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    saveMutation.mutate({
      odaTipiId: Number(form.odaTipiId || defaultTipId),
      sezonAdi: form.sezonAdi.trim(),
      baslangicTarihi: form.baslangicTarihi,
      bitisTarihi: form.bitisTarihi,
      gecelikFiyat: Number(form.gecelikFiyat.replace(',', '.')),
    });
  };

  const listError = sezonlarQuery.error ? extractApiError(sezonlarQuery.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Sezon Fiyatları</h1>
          <p className="mt-1 text-sm text-slate-600">
            Oda tipi bazlı dönemsel fiyatları tanımlayın. Aynı oda tipi için çakışan tarih
            aralıkları veritabanı tetikleyicisi ile engellenir.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          Yeni Sezon Fiyatı
        </button>
      </div>

      <ErrorBox error={listError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {sezonlarQuery.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !sezonlarQuery.data || sezonlarQuery.data.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            Kayıtlı sezon fiyatı bulunmuyor.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Oda Tipi</th>
                  <th className="px-5 py-3">Sezon Adı</th>
                  <th className="px-5 py-3">Başlangıç</th>
                  <th className="px-5 py-3">Bitiş (Dahil)</th>
                  <th className="px-5 py-3 text-right">Gecelik Fiyat</th>
                  <th className="px-5 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {sezonlarQuery.data.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-medium text-slate-900">
                      {item.tipAdi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-800">
                      {item.sezonAdi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {formatDate(item.baslangicTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {formatDate(item.bitisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-slate-900">
                      {formatCurrency(item.gecelikFiyat)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right">
                      <div className="inline-flex gap-1.5">
                        <button
                          type="button"
                          onClick={() => openEdit(item)}
                          className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                        >
                          Düzenle
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setDeleteTarget(item);
                            setDeleteError(null);
                          }}
                          className="rounded-lg border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50"
                        >
                          Sil
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 className="text-lg font-semibold text-slate-900">
              {editing ? `Sezon Fiyatını Düzenle (#${editing.id})` : 'Yeni Sezon Fiyatı'}
            </h2>
            <ErrorBox error={formError} className="mt-4" />

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div>
                <label htmlFor="sfTip" className="block text-sm font-medium text-slate-700">
                  Oda Tipi
                </label>
                <select
                  id="sfTip"
                  required
                  value={form.odaTipiId || defaultTipId}
                  onChange={(e) => setForm((p) => ({ ...p, odaTipiId: e.target.value }))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  {tiplerQuery.data?.map((tip) => (
                    <option key={tip.id} value={tip.id}>
                      {tip.tipAdi}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="sezonAdi" className="block text-sm font-medium text-slate-700">
                  Sezon Adı
                </label>
                <input
                  id="sezonAdi"
                  type="text"
                  required
                  value={form.sezonAdi}
                  onChange={(e) => setForm((p) => ({ ...p, sezonAdi: e.target.value }))}
                  placeholder="ör. Bahar 2027"
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="baslangic" className="block text-sm font-medium text-slate-700">
                    Başlangıç Tarihi
                  </label>
                  <input
                    id="baslangic"
                    type="date"
                    required
                    value={form.baslangicTarihi}
                    onChange={(e) => setForm((p) => ({ ...p, baslangicTarihi: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
                <div>
                  <label htmlFor="bitis" className="block text-sm font-medium text-slate-700">
                    Bitiş Tarihi
                  </label>
                  <input
                    id="bitis"
                    type="date"
                    required
                    value={form.bitisTarihi}
                    onChange={(e) => setForm((p) => ({ ...p, bitisTarihi: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div>
                <label htmlFor="gecelikFiyat" className="block text-sm font-medium text-slate-700">
                  Gecelik Fiyat (₺)
                </label>
                <input
                  id="gecelikFiyat"
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  value={form.gecelikFiyat}
                  onChange={(e) => setForm((p) => ({ ...p, gecelikFiyat: e.target.value }))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  disabled={saveMutation.isPending}
                  className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Vazgeç
                </button>
                <button
                  type="submit"
                  disabled={saveMutation.isPending}
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {saveMutation.isPending ? 'Kaydediliyor...' : 'Kaydet'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {deleteTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 className="text-lg font-semibold text-slate-900">Sezon Fiyatını Sil</h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>{deleteTarget.tipAdi}</strong> — <strong>{deleteTarget.sezonAdi}</strong>{' '}
              sezonunu silmek istediğinizden emin misiniz?
            </p>
            <ErrorBox error={deleteError} className="mt-4" />
            <div className="mt-6 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setDeleteTarget(null)}
                disabled={deleteMutation.isPending}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Vazgeç
              </button>
              <button
                type="button"
                onClick={() => deleteMutation.mutate(deleteTarget.id)}
                disabled={deleteMutation.isPending}
                className="rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700 disabled:opacity-60"
              >
                {deleteMutation.isPending ? 'Siliniyor...' : 'Sil'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
