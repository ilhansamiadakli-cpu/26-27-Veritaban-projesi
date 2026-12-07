import type { ReactNode } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import type { KullaniciRol } from '../api/types';
import { getRoleHomePath, useAuth } from '../auth/useAuth';
import { ROL_LABELS } from '../lib/labels';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
}

const NAV_ITEMS_BY_ROLE: Record<KullaniciRol, NavItem[]> = {
  MISAFIR: [
    { to: '/misafir', label: 'Özet', end: true },
    { to: '/misafir/ara', label: 'Oda Ara' },
    { to: '/misafir/rezervasyonlarim', label: 'Rezervasyonlarım' },
    { to: '/misafir/gecmis', label: 'Geçmişim' },
  ],
  RESEPSIYON: [
    { to: '/resepsiyon', label: 'Bugün', end: true },
    { to: '/resepsiyon/rezervasyonlar', label: 'Rezervasyonlar' },
    { to: '/resepsiyon/odalar', label: 'Oda Durumu' },
  ],
  YONETICI: [
    { to: '/yonetici', label: 'Raporlar', end: true },
    { to: '/yonetici/odalar', label: 'Odalar' },
    { to: '/yonetici/oda-tipleri', label: 'Oda Tipleri' },
    { to: '/yonetici/sezon-fiyatlari', label: 'Sezonlar' },
    { to: '/yonetici/ek-hizmetler', label: 'Ek Hizmetler' },
    { to: '/yonetici/personel', label: 'Personel' },
    { to: '/yonetici/islem-loglari', label: 'Loglar' },
    { to: '/resepsiyon', label: 'Resepsiyon' },
  ],
};

interface AppLayoutProps {
  children?: ReactNode;
}

export function AppLayout({ children }: AppLayoutProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  const navItems = user ? NAV_ITEMS_BY_ROLE[user.rol] : [];
  const homePath = user ? getRoleHomePath(user.rol) : '/login';

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white shadow-sm">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-4 py-3">
          <div className="flex items-center gap-6">
            <Link
              to={homePath}
              className="text-base font-semibold tracking-tight text-slate-900 hover:text-indigo-700"
            >
              Otel Rezervasyon Sistemi
            </Link>
            <nav className="flex flex-wrap items-center gap-1" aria-label="Ana menü">
              {navItems.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    `rounded-md px-3 py-1.5 text-sm font-medium transition-colors ${
                      isActive
                        ? 'bg-indigo-50 text-indigo-700'
                        : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </div>

          {user && (
            <div className="flex items-center gap-3">
              <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-indigo-800">
                {ROL_LABELS[user.rol]}
              </span>
              <div className="text-right leading-tight">
                <p className="text-sm font-medium text-slate-900">{user.adSoyad}</p>
                <p className="text-xs text-slate-500">@{user.kullaniciAdi}</p>
              </div>
              <button
                type="button"
                onClick={handleLogout}
                className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-100"
              >
                Çıkış Yap
              </button>
            </div>
          )}
        </div>
      </header>

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8">
        {children ?? <Outlet />}
      </main>
    </div>
  );
}
