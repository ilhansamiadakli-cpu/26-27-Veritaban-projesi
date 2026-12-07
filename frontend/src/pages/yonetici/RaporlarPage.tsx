import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { extractApiError } from '../../api/client';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatCurrency } from '../../lib/format';

const MONTH_SHORT_NAMES = [
  'Oca',
  'Şub',
  'Mar',
  'Nis',
  'May',
  'Haz',
  'Tem',
  'Ağu',
  'Eyl',
  'Eki',
  'Kas',
  'Ara',
];

const MONTH_FULL_NAMES = [
  'Ocak',
  'Şubat',
  'Mart',
  'Nisan',
  'Mayıs',
  'Haziran',
  'Temmuz',
  'Ağustos',
  'Eylül',
  'Ekim',
  'Kasım',
  'Aralık',
];

export function RaporlarPage() {
  const currentYear = new Date().getFullYear();
  const [yil, setYil] = useState<number>(currentYear);

  const query = useQuery({
    queryKey: ['admin-aylik-rapor', yil],
    queryFn: () => yoneticiApi.getAylikRapor(yil),
  });

  const rows = query.data ?? [];
  const chartData = rows.map((row) => ({
    ...row,
    ayAdi: MONTH_SHORT_NAMES[row.ay - 1] ?? String(row.ay),
  }));

  const toplamGelir = rows.reduce((acc, r) => acc + r.gelir, 0);
  const toplamOdeme = rows.reduce((acc, r) => acc + r.odemeAdedi, 0);
  const toplamDoluGece = rows.reduce((acc, r) => acc + r.doluGece, 0);
  const toplamKapasite = rows.reduce((acc, r) => acc + r.kapasiteGece, 0);

  const yearOptions = [currentYear - 2, currentYear - 1, currentYear, currentYear + 1];
  const apiError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Aylık Doluluk ve Gelir Raporu
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Veriler doğrudan <code className="rounded bg-slate-100 px-1 py-0.5 text-xs">sp_aylik_rapor</code>{' '}
            saklı yordamından gelir.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <label htmlFor="raporYil" className="text-sm font-medium text-slate-700">
            Yıl:
          </label>
          <select
            id="raporYil"
            value={yil}
            onChange={(e) => setYil(Number(e.target.value))}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            {yearOptions.map((y) => (
              <option key={y} value={y}>
                {y}
              </option>
            ))}
          </select>
        </div>
      </div>

      <ErrorBox error={apiError} />

      {/* Yıllık Özet Kartları */}
      <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
        <div className="rounded-xl border border-indigo-200 bg-indigo-50/60 p-4 shadow-sm">
          <p className="text-xs font-medium text-indigo-800">{yil} Toplam Gelir</p>
          <p className="mt-1 text-xl font-bold text-indigo-950">{formatCurrency(toplamGelir)}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Ödeme Adedi</p>
          <p className="mt-1 text-xl font-bold text-slate-900">{toplamOdeme}</p>
        </div>
        <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4 shadow-sm">
          <p className="text-xs font-medium text-emerald-800">Toplam Dolu Gece</p>
          <p className="mt-1 text-xl font-bold text-emerald-950">{toplamDoluGece}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-xs font-medium text-slate-500">Kapasite Gece</p>
          <p className="mt-1 text-xl font-bold text-slate-900">{toplamKapasite}</p>
        </div>
      </div>

      {/* Recharts Grafikleri (SPEC §8.2) */}
      {query.isLoading ? (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <div className="h-72 animate-pulse rounded-xl bg-slate-200/70" />
          <div className="h-72 animate-pulse rounded-xl bg-slate-200/70" />
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-semibold text-slate-900">Aylık Doluluk Oranı (%)</h2>
            <p className="mt-0.5 text-xs text-slate-500">{yil} yılı oda-gece doluluk yüzdesi</p>
            <div className="mt-4 h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartData} margin={{ top: 8, right: 12, left: 0, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="ayAdi" tick={{ fontSize: 12, fill: '#475569' }} />
                  <YAxis
                    domain={[0, 100]}
                    tickFormatter={(v: number) => `%${v}`}
                    tick={{ fontSize: 12, fill: '#475569' }}
                  />
                  <Tooltip
                    formatter={(value: number) => [`%${value.toFixed(2)}`, 'Doluluk Oranı']}
                    labelFormatter={(label: string) => `${label} ${yil}`}
                  />
                  <Bar dataKey="dolulukOrani" fill="#4f46e5" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-semibold text-slate-900">Aylık Gelir (₺)</h2>
            <p className="mt-0.5 text-xs text-slate-500">{yil} yılı gerçekleşen ödeme toplamları</p>
            <div className="mt-4 h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartData} margin={{ top: 8, right: 12, left: 8, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="ayAdi" tick={{ fontSize: 12, fill: '#475569' }} />
                  <YAxis
                    tickFormatter={(v: number) =>
                      v >= 1000 ? `${Math.round(v / 1000)}b ₺` : `${v} ₺`
                    }
                    tick={{ fontSize: 12, fill: '#475569' }}
                  />
                  <Tooltip
                    formatter={(value: number) => [formatCurrency(value), 'Gelir']}
                    labelFormatter={(label: string) => `${label} ${yil}`}
                  />
                  <Line
                    type="monotone"
                    dataKey="gelir"
                    stroke="#059669"
                    strokeWidth={2.5}
                    dot={{ r: 3.5, fill: '#059669' }}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </section>
        </div>
      )}

      {/* 12 Aylık Özet Tablosu */}
      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 bg-slate-50 px-5 py-3.5">
          <h2 className="text-base font-semibold text-slate-900">{yil} Yılı Aylık Döküm</h2>
        </div>

        {query.isLoading ? (
          <div className="space-y-2 p-6">
            <div className="h-9 animate-pulse rounded bg-slate-100" />
            <div className="h-9 animate-pulse rounded bg-slate-100" />
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-5 py-3">Ay</th>
                  <th className="px-5 py-3 text-right">Gün</th>
                  <th className="px-5 py-3 text-right">Kapasite Gece</th>
                  <th className="px-5 py-3 text-right">Dolu Gece</th>
                  <th className="px-5 py-3 text-right">Doluluk (%)</th>
                  <th className="px-5 py-3 text-right">Ödeme Adedi</th>
                  <th className="px-5 py-3 text-right">Gelir</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {rows.map((row) => (
                  <tr key={row.ay} className="hover:bg-slate-50">
                    <td className="whitespace-nowrap px-5 py-3 font-medium text-slate-900">
                      {MONTH_FULL_NAMES[row.ay - 1] ?? `${row.ay}. Ay`}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right text-slate-600">
                      {row.gunSayisi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right text-slate-600">
                      {row.kapasiteGece}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right font-medium text-slate-800">
                      {row.doluGece}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right font-semibold text-indigo-700">
                      %{row.dolulukOrani.toFixed(2)}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right text-slate-700">
                      {row.odemeAdedi}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-right font-semibold text-emerald-700">
                      {formatCurrency(row.gelir)}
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
