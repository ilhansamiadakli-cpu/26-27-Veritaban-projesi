import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import type { ApiError, OdaDto, OdaDurumu, OdaRequest } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { ODA_DURUM_LABELS } from '../../lib/labels';

const DURUM_BADGE: Record<OdaDurumu, string> = {
  BOS: 'bg-emerald-100 text-emerald-800',
  DOLU: 'bg-red-100 text-red-800',
  TEMIZLIKTE: 'bg-amber-100 text-amber-800',
  BAKIMDA: 'bg-slate-200 text-slate-700',
};

interface OdaFormState {
  odaNo: string;
  kat: string;
  odaTipiId: string;
}

export function OdalarPage() {
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<OdaDto | null>(null);
  const [form, setForm] = useState<OdaFormState>({ odaNo: '', kat: '1', odaTipiId: '' });
  const [formError, setFormError] = useState<ApiError | null>(null);

  const [actionError, setActionError] = useState<ApiError | null>(null);
  const [busyStatusId, setBusyStatusId] = useState<number | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<OdaDto | null>(null);
  const [deleteError, setDeleteError] = useState<ApiError | null>(null);

  const odalarQuery = useQuery({
    queryKey: ['admin-odalar'],
    queryFn: yoneticiApi.getOdalar,
  });

  const tiplerQuery = useQuery({
    queryKey: ['admin-oda-tipleri'],
    queryFn: yoneticiApi.getOdaTipleri,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['admin-odalar'] });
    void queryClient.invalidateQueries({ queryKey: ['oda-durumlari'] });
  };

  const saveMutation = useMutation({
    mutationFn: (payload: OdaRequest) =>
      editing ? yoneticiApi.updateOda(editing.id, payload) : yoneticiApi.createOda(payload),
    onSuccess: (saved) => {
      setFormError(null);
      setModalOpen(false);
      setEditing(null);
      toast.success(editing ? `Oda ${saved.odaNo} güncellendi.` : `Oda ${saved.odaNo} eklendi.`);
      invalidate();
    },
    onError: (err) => setFormError(extractApiError(err)),
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, durum }: { id: number; durum: 'BOS' | 'BAKIMDA' }) =>
      yoneticiApi.updateOdaDurum(id, { durum }),
    onMutate: ({ id }) => {
      setActionError(null);
      setBusyStatusId(id);
    },
    onSuccess: (updated) => {
      toast.success(`Oda ${updated.odaNo} durumu: ${ODA_DURUM_LABELS[updated.durum]}.`);
      invalidate();
    },
    onError: (err) => setActionError(extractApiError(err)),
    onSettled: () => setBusyStatusId(null),
  });

  const deleteMutation = useMutation({
    mutationFn: yoneticiApi.deleteOda,
    onSuccess: () => {
      const no = deleteTarget?.odaNo ?? '';
      setDeleteError(null);
      setDeleteTarget(null);
      toast.success(`Oda ${no} silindi.`);
      invalidate();
    },
    onError: (err) => setDeleteError(extractApiError(err)),
  });

  const defaultTipId = tiplerQuery.data?.[0]?.id ? String(tiplerQuery.data[0].id) : '';

  const openCreate = () => {
    setEditing(null);
    setForm({ odaNo: '', kat: '1', odaTipiId: defaultTipId });
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (oda: OdaDto) => {
    setEditing(oda);
    setForm({
      odaNo: oda.odaNo,
      kat: String(oda.kat),
      odaTipiId: String(oda.odaTipiId),
    });
    setFormError(null);
    setModalOpen(true);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    saveMutation.mutate({
      odaNo: form.odaNo.trim(),
      kat: Number(form.kat),
      odaTipiId: Number(form.odaTipiId || defaultTipId),
    });
  };

  const listError = odalarQuery.error ? extractApiError(odalarQuery.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Odalar</h1>
          <p className="mt-1 text-sm text-slate-600">
            Fiziksel odaları yönetin ve Boş ↔ Bakımda durum geçişlerini yapın.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          Yeni Oda
        </button>
      </div>

      <ErrorBox error={listError} />
      <ErrorBox error={actionError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {odalarQuery.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !odalarQuery.data || odalarQuery.data.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">Kayıtlı oda bulunmuyor.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Oda No</th>
                  <th className="px-5 py-3">Kat</th>
                  <th className="px-5 py-3">Oda Tipi</th>
                  <th className="px-5 py-3">Durum</th>
                  <th className="px-5 py-3 text-right">Bakım Geçişi</th>
                  <th className="px-5 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {odalarQuery.data.map((oda) => {
                  const canToggle = oda.durum === 'BOS' || oda.durum === 'BAKIMDA';
                  const targetDurum: 'BOS' | 'BAKIMDA' = oda.durum === 'BOS' ? 'BAKIMDA' : 'BOS';
                  return (
                    <tr key={oda.id} className="hover:bg-slate-50">
                      <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                        {oda.odaNo}
                      </td>
                      <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                        {oda.kat}. Kat
                      </td>
                      <td className="whitespace-nowrap px-5 py-3.5 text-slate-800">{oda.tipAdi}</td>
                      <td className="whitespace-nowrap px-5 py-3.5">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${DURUM_BADGE[oda.durum]}`}
                        >
                          {ODA_DURUM_LABELS[oda.durum]}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-5 py-3.5 text-right">
                        {canToggle ? (
                          <button
                            type="button"
                            onClick={() =>
                              statusMutation.mutate({ id: oda.id, durum: targetDurum })
                            }
                            disabled={busyStatusId === oda.id}
                            className={`rounded-lg px-2.5 py-1 text-xs font-semibold transition-colors disabled:opacity-60 ${
                              oda.durum === 'BOS'
                                ? 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
                                : 'bg-emerald-600 text-white hover:bg-emerald-700'
                            }`}
                          >
                            {busyStatusId === oda.id
                              ? 'Güncelleniyor...'
                              : oda.durum === 'BOS'
                                ? 'Bakıma Al'
                                : 'Boşa Al'}
                          </button>
                        ) : (
                          <span className="text-xs text-slate-400">Değiştirilemez</span>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-5 py-3.5 text-right">
                        <div className="inline-flex gap-1.5">
                          <button
                            type="button"
                            onClick={() => openEdit(oda)}
                            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                          >
                            Düzenle
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setDeleteTarget(oda);
                              setDeleteError(null);
                            }}
                            className="rounded-lg border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50"
                          >
                            Sil
                          </button>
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

      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 className="text-lg font-semibold text-slate-900">
              {editing ? `Oda ${editing.odaNo} Düzenle` : 'Yeni Oda'}
            </h2>
            <ErrorBox error={formError} className="mt-4" />

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="odaNo" className="block text-sm font-medium text-slate-700">
                    Oda No
                  </label>
                  <input
                    id="odaNo"
                    type="text"
                    required
                    value={form.odaNo}
                    onChange={(e) => setForm((p) => ({ ...p, odaNo: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
                <div>
                  <label htmlFor="kat" className="block text-sm font-medium text-slate-700">
                    Kat
                  </label>
                  <input
                    id="kat"
                    type="number"
                    min={-2}
                    max={50}
                    required
                    value={form.kat}
                    onChange={(e) => setForm((p) => ({ ...p, kat: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div>
                <label htmlFor="odaTipiId" className="block text-sm font-medium text-slate-700">
                  Oda Tipi
                </label>
                <select
                  id="odaTipiId"
                  required
                  value={form.odaTipiId || defaultTipId}
                  onChange={(e) => setForm((p) => ({ ...p, odaTipiId: e.target.value }))}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  {tiplerQuery.data?.map((tip) => (
                    <option key={tip.id} value={tip.id}>
                      {tip.tipAdi} (Maks. {tip.kapasite} kişi)
                    </option>
                  ))}
                </select>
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
            <h2 className="text-lg font-semibold text-slate-900">Odayı Sil</h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>Oda {deleteTarget.odaNo}</strong> kaydını silmek istediğinizden emin misiniz?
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
