import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import type { ApiError, OdaTipiDto, OdaTipiRequest } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency } from '../../lib/format';

interface FormState {
  tipAdi: string;
  kapasite: string;
  aciklama: string;
  temelFiyat: string;
}

const EMPTY_FORM: FormState = {
  tipAdi: '',
  kapasite: '2',
  aciklama: '',
  temelFiyat: '',
};

export function OdaTipleriPage() {
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<OdaTipiDto | null>(null);
  const [form, setForm] = useState<FormState>(EMPTY_FORM);
  const [formError, setFormError] = useState<ApiError | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<OdaTipiDto | null>(null);
  const [deleteError, setDeleteError] = useState<ApiError | null>(null);

  const query = useQuery({
    queryKey: ['admin-oda-tipleri'],
    queryFn: yoneticiApi.getOdaTipleri,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['admin-oda-tipleri'] });
    void queryClient.invalidateQueries({ queryKey: ['oda-tipleri'] });
  };

  const saveMutation = useMutation({
    mutationFn: (payload: OdaTipiRequest) =>
      editing
        ? yoneticiApi.updateOdaTipi(editing.id, payload)
        : yoneticiApi.createOdaTipi(payload),
    onSuccess: (saved) => {
      setFormError(null);
      setModalOpen(false);
      setEditing(null);
      toast.success(editing ? `"${saved.tipAdi}" güncellendi.` : `"${saved.tipAdi}" eklendi.`);
      invalidate();
    },
    onError: (err) => setFormError(extractApiError(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: yoneticiApi.deleteOdaTipi,
    onSuccess: () => {
      const name = deleteTarget?.tipAdi ?? '';
      setDeleteError(null);
      setDeleteTarget(null);
      toast.success(`"${name}" silindi.`);
      invalidate();
    },
    onError: (err) => setDeleteError(extractApiError(err)),
  });

  const openCreate = () => {
    setEditing(null);
    setForm(EMPTY_FORM);
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (item: OdaTipiDto) => {
    setEditing(item);
    setForm({
      tipAdi: item.tipAdi,
      kapasite: String(item.kapasite),
      aciklama: item.aciklama ?? '',
      temelFiyat: item.temelFiyat.toFixed(2),
    });
    setFormError(null);
    setModalOpen(true);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    saveMutation.mutate({
      tipAdi: form.tipAdi.trim(),
      kapasite: Number(form.kapasite),
      aciklama: form.aciklama.trim() || null,
      temelFiyat: Number(form.temelFiyat.replace(',', '.')),
    });
  };

  const listError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Oda Tipleri</h1>
          <p className="mt-1 text-sm text-slate-600">
            Oteldeki oda kategorilerini, maksimum kapasitelerini ve temel gecelik fiyatlarını
            yönetin.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          Yeni Oda Tipi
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
            Henüz oda tipi tanımlanmamış.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">ID</th>
                  <th className="px-5 py-3">Tip Adı</th>
                  <th className="px-5 py-3">Kapasite</th>
                  <th className="px-5 py-3">Açıklama</th>
                  <th className="px-5 py-3 text-right">Temel Fiyat</th>
                  <th className="px-5 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-500">#{item.id}</td>
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {item.tipAdi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {item.kapasite} kişi
                    </td>
                    <td className="max-w-xs truncate px-5 py-3.5 text-slate-600">
                      {item.aciklama || '—'}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-slate-900">
                      {formatCurrency(item.temelFiyat)}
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
              {editing ? `Oda Tipini Düzenle (#${editing.id})` : 'Yeni Oda Tipi'}
            </h2>
            <ErrorBox error={formError} className="mt-4" />

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div>
                <label htmlFor="tipAdi" className="block text-sm font-medium text-slate-700">
                  Tip Adı
                </label>
                <input
                  id="tipAdi"
                  type="text"
                  required
                  value={form.tipAdi}
                  onChange={(e) => setForm((p) => ({ ...p, tipAdi: e.target.value }))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="kapasite" className="block text-sm font-medium text-slate-700">
                    Kapasite
                  </label>
                  <input
                    id="kapasite"
                    type="number"
                    min={1}
                    max={10}
                    required
                    value={form.kapasite}
                    onChange={(e) => setForm((p) => ({ ...p, kapasite: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
                <div>
                  <label htmlFor="temelFiyat" className="block text-sm font-medium text-slate-700">
                    Temel Fiyat (₺)
                  </label>
                  <input
                    id="temelFiyat"
                    type="number"
                    step="0.01"
                    min="0.01"
                    required
                    value={form.temelFiyat}
                    onChange={(e) => setForm((p) => ({ ...p, temelFiyat: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div>
                <label htmlFor="aciklama" className="block text-sm font-medium text-slate-700">
                  Açıklama
                </label>
                <textarea
                  id="aciklama"
                  rows={3}
                  value={form.aciklama}
                  onChange={(e) => setForm((p) => ({ ...p, aciklama: e.target.value }))}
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
            <h2 className="text-lg font-semibold text-slate-900">Oda Tipini Sil</h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>{deleteTarget.tipAdi}</strong> oda tipini silmek istediğinizden emin misiniz?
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
