import type { ApiError } from '../api/types';

interface ErrorBoxProps {
  error: ApiError | null;
  className?: string;
}

export function ErrorBox({ error, className = '' }: ErrorBoxProps) {
  if (!error) {
    return null;
  }

  return (
    <div
      role="alert"
      className={`rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800 ${className}`.trim()}
    >
      <p className="font-medium">{error.mesaj}</p>
      {error.detay && <p className="mt-1 text-xs text-red-700">{error.detay}</p>}
      {error.alanHatalari.length > 0 && (
        <ul className="mt-2 list-disc space-y-1 pl-5 text-xs text-red-700">
          {error.alanHatalari.map((item, idx) => (
            <li key={`${item.alan}-${idx}`}>
              <span className="font-medium">{item.alan}:</span> {item.mesaj}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
