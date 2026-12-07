import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { extractApiError } from '../../api/client';
import type { LogIslem } from '../../api/types';
import { yoneticiApi } from '../../api/yoneticiApi';
import { ErrorBox } from '../../components/ErrorBox';
import { formatDateTime } from '../../lib/format';
import { LOG_ISLEM_LABELS } from '../../lib/labels';

const ISLEM_BADGE: Record<LogIslem, string> = {
  INSERT: 'bg-emerald-100 text-emerald-800',
  UPDATE: 'bg-indigo-100 text-indigo-800',
  DELETE: 'bg-red-100 text-red-800',
};

function renderJsonSnapshot(data: Record<string, unknown> | null): string {
  if (!data) {
    return '—';
  }
  return Object.entries(data)
    .map(([key, val]) => `${key}: ${val === null ? 'null' : String(val)}`)
    .join(', ');
}

export function IslemLogPage() {
  const [tablo, setTablo] = useState<string>('');
  const [islemFilter, setIslemFilter] = useState<LogIslem | ''>('');
  const [limit, setLimit] = useState<number>(100);

  const query = useQuery({
    queryKey: ['admin-islem-loglari', tablo, limit],
    queryFn: () =>
      yoneticiApi.getIslemLoglari({
        ...(tablo ? { tablo } : {}),
        limit,
      }),
  });

  const allLogs = query.data ?? [];
  const filteredLogs = islemFilter
    ? allLogs.filter((item) => item.islem === islemFilter)
    : allLogs;

  const apiError = query.error ? extractApiError(query.error) : null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Denetim Logları (islem_log)
        </h1>
        <p className="mt-1 text-sm text-slate-600">
          Rezervasyon ve ödeme tablolarındaki tüm INSERT, UPDATE ve DELETE tetikleyici kayıtları.
        </p>
      </div>

      <div className="flex flex-wrap items-end gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <label htmlFor="logTablo" className="block text-xs font-medium text-slate-700">
            Tablo
          </label>
          <select
            id="logTablo"
            value={tablo}
            onChange={(e) => setTablo(e.target.value)}
            className="mt-1 block w-40 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            <option value="">Tümü</option>
            <option value="rezervasyon">rezervasyon</option>
            <option value="odeme">odeme</option>
          </select>
        </div>

        <div>
          <label htmlFor="logIslem" className="block text-xs font-medium text-slate-700">
            İşlem Türü
          </label>
          <select
            id="logIslem"
            value={islemFilter}
            onChange={(e) => setIslemFilter(e.target.value as LogIslem | '')}
            className="mt-1 block w-36 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            <option value="">Tümü</option>
            {(['INSERT', 'UPDATE', 'DELETE'] as const).map((op) => (
              <option key={op} value={op}>
                {LOG_ISLEM_LABELS[op]} ({op})
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="logLimit" className="block text-xs font-medium text-slate-700">
            Kayıt Limiti
          </label>
          <select
            id="logLimit"
            value={limit}
            onChange={(e) => setLimit(Number(e.target.value))}
            className="mt-1 block w-28 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          >
            {[50, 100, 250, 500].map((n) => (
              <option key={n} value={n}>
                Son {n}
              </option>
            ))}
          </select>
        </div>

        <button
          type="button"
          onClick={() => void query.refetch()}
          disabled={query.isFetching}
          className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          {query.isFetching ? 'Yenileniyor...' : 'Yenile'}
        </button>

        <div className="ml-auto text-xs text-slate-500">{filteredLogs.length} kayıt</div>
      </div>

      <ErrorBox error={apiError} />

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {query.isLoading ? (
          <div className="space-y-3 p-6">
            <div className="h-10 animate-pulse rounded bg-slate-100" />
            <div className="h-10 animate-pulse rounded bg-slate-100" />
          </div>
        ) : filteredLogs.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            Seçilen filtrelere uygun denetim logu bulunmuyor.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">ID</th>
                  <th className="px-4 py-3">Zaman</th>
                  <th className="px-4 py-3">Tablo / Kayıt</th>
                  <th className="px-4 py-3">İşlem</th>
                  <th className="px-4 py-3">Eski Değer</th>
                  <th className="px-4 py-3">Yeni Değer</th>
                  <th className="px-4 py-3">DB Kullanıcı</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {filteredLogs.map((log) => (
                  <tr key={log.id} className="align-top hover:bg-slate-50">
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-500">
                      #{log.id}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-600">
                      {formatDateTime(log.islemZamani)}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">
                      <span className="font-mono text-xs font-semibold text-slate-900">
                        {log.tabloAdi}
                      </span>
                      <span className="ml-1.5 text-xs text-slate-500">#{log.kayitId}</span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">
                      <span
                        className={`inline-flex rounded-full px-2 py-0.5 text-xs font-semibold ${ISLEM_BADGE[log.islem]}`}
                      >
                        {LOG_ISLEM_LABELS[log.islem]}
                      </span>
                    </td>
                    <td className="max-w-xs break-words px-4 py-3 font-mono text-xs text-slate-600">
                      {renderJsonSnapshot(log.eskiDeger)}
                    </td>
                    <td className="max-w-xs break-words px-4 py-3 font-mono text-xs text-slate-800">
                      {renderJsonSnapshot(log.yeniDeger)}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-mono text-xs text-slate-500">
                      {log.dbKullanici}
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
