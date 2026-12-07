import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { extractApiError } from '../../api/client';
import type { ApiError, PersonelDto, PersonelGorev, PersonelRequest } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatDate, todayIsoDate } from '../../lib/format';
import { GOREV_LABELS, ROL_LABELS } from '../../lib/labels';

const ALL_GOREVLER: PersonelGorev[] = ['RESEPSIYON', 'KAT_GOREVLISI', 'YONETICI'];

interface PersonelFormState {
  ad: string;
  soyad: string;
  gorev: PersonelGorev;
  iseGirisTarihi: string;
  hesapOlustur: boolean;
  kullaniciAdi: string;
  sifre: string;
  rol: 'RESEPSIYON' | 'YONETICI';
}

function emptyForm(): PersonelFormState {
  return {
    ad: '',
    soyad: '',
    gorev: 'RESEPSIYON',
    iseGirisTarihi: todayIsoDate(),
    hesapOlustur: false,
    kullaniciAdi: '',
    sifre: '',
    rol: 'RESEPSIYON',
  };
}

export function PersonelPage() {
  const queryClient = useQueryClient();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<PersonelDto | null>(null);
  const [form, setForm] = useState<PersonelFormState>(emptyForm);
  const [formError, setFormError] = useState<ApiError | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<PersonelDto | null>(null);
  const [deleteError, setDeleteError] = useState<ApiError | null>(null);

  const query = useQuery({
    queryKey: ['admin-personel'],
    queryFn: yoneticiApi.getPersonel,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['admin-personel'] });
    void queryClient.invalidateQueries({ queryKey: ['personel'] });
  };

  const saveMutation = useMutation({
    mutationFn: (payload: PersonelRequest) =>
      editing
        ? yoneticiApi.updatePersonel(editing.id, payload)
        : yoneticiApi.createPersonel(payload),
    onSuccess: (saved) => {
      setFormError(null);
      setModalOpen(false);
      setEditing(null);
      toast.success(
        editing ? `${saved.ad} ${saved.soyad} güncellendi.` : `${saved.ad} ${saved.soyad} eklendi.`,
      );
      invalidate();
    },
    onError: (err) => setFormError(extractApiError(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: yoneticiApi.deletePersonel,
    onSuccess: () => {
      const fullName = deleteTarget ? `${deleteTarget.ad} ${deleteTarget.soyad}` : '';
      setDeleteError(null);
      setDeleteTarget(null);
      toast.success(`${fullName} silindi.`);
      invalidate();
    },
    onError: (err) => setDeleteError(extractApiError(err)),
  });

  const openCreate = () => {
    setEditing(null);
    setForm(emptyForm());
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (item: PersonelDto) => {
    setEditing(item);
    setForm({
      ad: item.ad,
      soyad: item.soyad,
      gorev: item.gorev,
      iseGirisTarihi: item.iseGirisTarihi,
      hesapOlustur: false,
      kullaniciAdi: '',
      sifre: '',
      rol: 'RESEPSIYON',
    });
    setFormError(null);
    setModalOpen(true);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);

    const includeAccount = !editing && form.gorev !== 'KAT_GOREVLISI' && form.hesapOlustur;
    const payload: PersonelRequest = {
      ad: form.ad.trim(),
      soyad: form.soyad.trim(),
      gorev: form.gorev,
      iseGirisTarihi: form.iseGirisTarihi,
      hesap: includeAccount
        ? {
            kullaniciAdi: form.kullaniciAdi.trim(),
            sifre: form.sifre,
            rol: form.rol,
          }
        : null,
    };

    saveMutation.mutate(payload);
  };

  const listError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Personel Yönetimi</h1>
          <p className="mt-1 text-sm text-slate-600">
            Otel personelini ve resepsiyon/yönetici giriş hesaplarını yönetin. Kat görevlilerine
            giriş hesabı tanımlanamaz.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          Yeni Personel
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
          <div className="p-10 text-center text-sm text-slate-500">Kayıtlı personel bulunmuyor.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Ad Soyad</th>
                  <th className="px-5 py-3">Görev</th>
                  <th className="px-5 py-3">İşe Giriş</th>
                  <th className="px-5 py-3">Kullanıcı Hesabı</th>
                  <th className="px-5 py-3 text-right">İşlemler</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-semibold text-slate-900">
                      {item.ad} {item.soyad}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5">
                      <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                        {GOREV_LABELS[item.gorev]}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-600">
                      {formatDate(item.iseGirisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {item.kullaniciAdi ? (
                        <span className="font-mono text-xs text-indigo-700">
                          @{item.kullaniciAdi}
                        </span>
                      ) : (
                        <span className="text-xs text-slate-400">Yok</span>
                      )}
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
              {editing ? `Personel Düzenle (#${editing.id})` : 'Yeni Personel'}
            </h2>
            <ErrorBox error={formError} className="mt-4" />

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="pAd" className="block text-sm font-medium text-slate-700">
                    Ad
                  </label>
                  <input
                    id="pAd"
                    type="text"
                    required
                    value={form.ad}
                    onChange={(e) => setForm((p) => ({ ...p, ad: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
                <div>
                  <label htmlFor="pSoyad" className="block text-sm font-medium text-slate-700">
                    Soyad
                  </label>
                  <input
                    id="pSoyad"
                    type="text"
                    required
                    value={form.soyad}
                    onChange={(e) => setForm((p) => ({ ...p, soyad: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="pGorev" className="block text-sm font-medium text-slate-700">
                    Görev
                  </label>
                  <select
                    id="pGorev"
                    value={form.gorev}
                    onChange={(e) => {
                      const nextGorev = e.target.value as PersonelGorev;
                      setForm((p) => ({
                        ...p,
                        gorev: nextGorev,
                        hesapOlustur: nextGorev === 'KAT_GOREVLISI' ? false : p.hesapOlustur,
                      }));
                    }}
                    className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  >
                    {ALL_GOREVLER.map((g) => (
                      <option key={g} value={g}>
                        {GOREV_LABELS[g]}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="pIseGiris" className="block text-sm font-medium text-slate-700">
                    İşe Giriş Tarihi
                  </label>
                  <input
                    id="pIseGiris"
                    type="date"
                    required
                    value={form.iseGirisTarihi}
                    onChange={(e) => setForm((p) => ({ ...p, iseGirisTarihi: e.target.value }))}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  />
                </div>
              </div>

              {!editing && form.gorev !== 'KAT_GOREVLISI' && (
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
                  <label className="flex items-center gap-2 text-sm font-medium text-slate-800">
                    <input
                      type="checkbox"
                      checked={form.hesapOlustur}
                      onChange={(e) =>
                        setForm((p) => ({ ...p, hesapOlustur: e.target.checked }))
                      }
                      className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                    />
                    Sisteme giriş hesabı oluştur
                  </label>

                  {form.hesapOlustur && (
                    <div className="mt-3 space-y-3">
                      <div>
                        <label
                          htmlFor="pKullaniciAdi"
                          className="block text-xs font-medium text-slate-700"
                        >
                          Kullanıcı Adı
                        </label>
                        <input
                          id="pKullaniciAdi"
                          type="text"
                          required
                          value={form.kullaniciAdi}
                          onChange={(e) =>
                            setForm((p) => ({ ...p, kullaniciAdi: e.target.value }))
                          }
                          placeholder="ör. resepsiyon3"
                          className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                        />
                      </div>

                      <div className="grid grid-cols-2 gap-3">
                        <div>
                          <label
                            htmlFor="pSifre"
                            className="block text-xs font-medium text-slate-700"
                          >
                            Şifre
                          </label>
                          <input
                            id="pSifre"
                            type="password"
                            required
                            value={form.sifre}
                            onChange={(e) => setForm((p) => ({ ...p, sifre: e.target.value }))}
                            placeholder="En az 8 karakter"
                            className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                          />
                        </div>
                        <div>
                          <label
                            htmlFor="pRol"
                            className="block text-xs font-medium text-slate-700"
                          >
                            Yetki Rolü
                          </label>
                          <select
                            id="pRol"
                            value={form.rol}
                            onChange={(e) =>
                              setForm((p) => ({
                                ...p,
                                rol: e.target.value as 'RESEPSIYON' | 'YONETICI',
                              }))
                            }
                            className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                          >
                            {(['RESEPSIYON', 'YONETICI'] as const).map((rol) => (
                              <option key={rol} value={rol}>
                                {ROL_LABELS[rol]}
                              </option>
                            ))}
                          </select>
                        </div>
                      </div>
                    </div>
                  )}
                </div>
              )}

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
            <h2 className="text-lg font-semibold text-slate-900">Personeli Sil</h2>
            <p className="mt-2 text-sm text-slate-600">
              <strong>
                {deleteTarget.ad} {deleteTarget.soyad}
              </strong>{' '}
              personelini (ve varsa giriş hesabını) silmek istediğinizden emin misiniz?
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
