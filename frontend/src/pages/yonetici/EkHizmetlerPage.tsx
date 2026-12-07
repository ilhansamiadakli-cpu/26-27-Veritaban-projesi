import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import type { ApiError, EkHizmetDto, EkHizmetRequest } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency } from '../../lib/format';

export function EkHizmetlerPage() {
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<EkHizmetDto | null>(null);
  const [hizmetAdi, setHizmetAdi] = useState('');
  const [birimFiyat, setBirimFiyat] = useState('');
  const [formError, setFormError] = useState<ApiError | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<EkHizmetDto | null>(null);
  const [deleteError, setDeleteError] = useState<ApiError | null>(null);

  const query = useQuery({
    queryKey: ['admin-ek-hizmetler'],
    queryFn: yoneticiApi.getEkHizmetler,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['admin-ek-hizmetler'] });
    void queryClient.invalidateQueries({ queryKey: ['ek-hizmetler'] });
  };

  const saveMutation = useMutation({
    mutationFn: (payload: EkHizmetRequest) =>
      editing
        ? yoneticiApi.updateEkHizmet(editing.id, payload)
        : yoneticiApi.createEkHizmet(payload),
    onSuccess: (saved) => {
      setFormError(null);
      setModalOpen(false);
      setEditing(null);
      toast.success(editing ? `"${saved.hizmetAdi}" güncellendi.` : `"${saved.hizmetAdi}" eklendi.`);
      invalidate();
    },
    onError: (err) => setFormError(extractApiError(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: yoneticiApi.deleteEkHizmet,
    onSuccess: () => {
      const name = deleteTarget?.hizmetAdi ?? '';
      setDeleteError(null);
      setDeleteTarget(null);
      toast.success(`"${name}" silindi.`);
      invalidate();
    },
    onError: (err) => setDeleteError(extractApiError(err)),
  });

  const openCreate = () => {
    setEditing(null);
    setHizmetAdi('');
    setBirimFiyat('');
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (item: EkHizmetDto) => {
    setEditing(item);
    setHizmetAdi(item.hizmetAdi);
    setBirimFiyat(item.birimFiyat.toFixed(2));
    setFormError(null);
    setModalOpen(true);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    saveMutation.mutate({
      hizmetAdi: hizmetAdi.trim(),
      birimFiyat: Number(birimFiyat.replace(',', '.')),
    });
  };

  const listError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Ek Hizmetler</h1>
          <p className="mt-1 text-sm text-slate-600">
            Konaklamalara eklenebilecek hizmetleri ve güncel birim fiyatlarını yönetin.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          Yeni Ek Hizmet
        </button>
      </div>

      <ErrorBox error={listError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !query.data || query.data.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            Henüz ek hizmet tanımlanmamış.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">ID</th>
                  <th className="px-5 py-3">Hizmet Adı</th>
                  <th className="px-5 py-3 text-right">Birim Fiyat</th>
                  <th className="px-5 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-500">#{item.id}</td>
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {item.hizmetAdi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-slate-900">
                      {formatCurrency(item.birimFiyat)}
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
              {editing ? `Ek Hizmeti Düzenle (#${editing.id})` : 'Yeni Ek Hizmet'}
            </h2>
            <ErrorBox error={formError} className="mt-4" />

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div>
                <label htmlFor="hizmetAdi" className="block text-sm font-medium text-slate-700">
                  Hizmet Adı
                </label>
                <input
                  id="hizmetAdi"
                  type="text"
                  required
                  value={hizmetAdi}
                  onChange={(e) => setHizmetAdi(e.target.value)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div>
                <label htmlFor="birimFiyat" className="block text-sm font-medium text-slate-700">
                  Birim Fiyat (₺)
                </label>
                <input
                  id="birimFiyat"
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  value={birimFiyat}
                  onChange={(e) => setBirimFiyat(e.target.value)}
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
            <h2 className="text-lg font-semibold text-slate-900">Ek Hizmeti Sil</h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>{deleteTarget.hizmetAdi}</strong> hizmetini silmek istediğinizden emin
              misiniz?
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
