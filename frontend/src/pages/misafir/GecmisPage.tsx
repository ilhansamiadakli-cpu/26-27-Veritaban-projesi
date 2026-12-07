import { useQuery } from '@tanstack/react-query';
import { extractApiError } from '../../api/client';
import { misafirApi } from '../../api/misafirApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency, formatDate, formatDateTime } from '../../lib/format';

export function GecmisPage() {
  const query = useQuery({
    queryKey: ['gecmis-konaklamalar'],
    queryFn: misafirApi.getGecmisKonaklamalar,
  });

  const apiError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Konaklama Geçmişim</h1>
        <p className="mt-1 text-sm text-slate-600">
          Tamamlanmış konaklamalarınızın oda, ek hizmet ve ödeme özetleri.
        </p>
      </div>

      <ErrorBox error={apiError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : !query.data || query.data.length === 0 ? (
          <div className="p-10 text-center">
            <p className="text-sm font-medium text-slate-900">
              Tamamlanmış konaklama kaydınız bulunmuyor.
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Check-out işlemi tamamlanan konaklamalarınız burada listelenir.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Konaklama</th>
                  <th className="px-5 py-3">Oda</th>
                  <th className="px-5 py-3">Planlanan Tarihler</th>
                  <th className="px-5 py-3">Giriş / Çıkış Zamanı</th>
                  <th className="px-5 py-3 text-right">Oda Tutarı</th>
                  <th className="px-5 py-3 text-right">Ek Hizmet</th>
                  <th className="px-5 py-3 text-right">Ödenen Toplam</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {query.data.map((item) => (
                  <tr key={item.konaklamaId} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3.5 font-medium text-slate-900">
                      #{item.konaklamaId}
                      <span className="ml-1.5 text-xs text-slate-400">
                        (Rez #{item.rezervasyonId})
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-800">
                      <span className="font-semibold">{item.odaNo}</span>{' '}
                      <span className="text-slate-500">({item.tipAdi})</span>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-slate-700">
                      {formatDate(item.girisTarihi)} – {formatDate(item.cikisTarihi)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-xs text-slate-600">
                      <div>Giriş: {formatDateTime(item.girisZamani)}</div>
                      <div>Çıkış: {formatDateTime(item.cikisZamani)}</div>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right text-slate-700">
                      {formatCurrency(item.odaTutari)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right text-slate-700">
                      {formatCurrency(item.hizmetTutari)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3.5 text-right font-semibold text-emerald-700">
                      {formatCurrency(item.odenenTutar)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
