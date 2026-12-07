import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Toaster } from 'react-hot-toast';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { getRoleHomePath, useAuth } from './auth/useAuth';
import { AppLayout } from './components/AppLayout';
import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { GecmisPage } from './pages/misafir/GecmisPage';
import { OdaAraPage } from './pages/misafir/OdaAraPage';
import { RezervasyonlarimPage } from './pages/misafir/RezervasyonlarimPage';
import { BugunPage } from './pages/resepsiyon/BugunPage';
import { KonaklamaPage } from './pages/resepsiyon/KonaklamaPage';
import { OdaDurumPage } from './pages/resepsiyon/OdaDurumPage';
import { RezervasyonlarPage } from './pages/resepsiyon/RezervasyonlarPage';
import { EkHizmetlerPage } from './pages/yonetici/EkHizmetlerPage';
import { IslemLogPage } from './pages/yonetici/IslemLogPage';
import { OdaTipleriPage } from './pages/yonetici/OdaTipleriPage';
import { OdalarPage } from './pages/yonetici/OdalarPage';
import { PersonelPage } from './pages/yonetici/PersonelPage';
import { RaporlarPage } from './pages/yonetici/RaporlarPage';
import { SezonFiyatlariPage } from './pages/yonetici/SezonFiyatlariPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
      refetchOnWindowFocus: false,
    },
  },
});

function RootRedirect() {
  const { user, token, isLoading } = useAuth();
  if (isLoading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
        <div className="rounded-lg border border-slate-200 bg-white px-6 py-4 text-sm text-slate-600 shadow-sm">
          Yükleniyor...
        </div>
      </div>
    );
  }
  if (token && user) {
    return <Navigate to={getRoleHomePath(user.rol)} replace />;
  }
  return <Navigate to="/login" replace />;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/" element={<RootRedirect />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/giris" element={<Navigate to="/login" replace />} />
            <Route path="/kayit" element={<Navigate to="/register" replace />} />

            <Route element={<ProtectedRoute allowedRoles={['MISAFIR']} />}>
              <Route path="/misafir" element={<AppLayout />}>
                <Route index element={<Navigate to="/misafir/ara" replace />} />
                <Route path="ara" element={<OdaAraPage />} />
                <Route path="rezervasyonlarim" element={<RezervasyonlarimPage />} />
                <Route path="gecmis" element={<GecmisPage />} />
              </Route>
            </Route>

            <Route element={<ProtectedRoute allowedRoles={['RESEPSIYON', 'YONETICI']} />}>
              <Route path="/resepsiyon" element={<AppLayout />}>
                <Route index element={<BugunPage />} />
                <Route path="bugun" element={<BugunPage />} />
                <Route path="rezervasyonlar" element={<RezervasyonlarPage />} />
                <Route path="konaklama/:id" element={<KonaklamaPage />} />
                <Route path="odalar" element={<OdaDurumPage />} />
              </Route>
            </Route>

            <Route element={<ProtectedRoute allowedRoles={['YONETICI']} />}>
              <Route path="/yonetici" element={<AppLayout />}>
                <Route index element={<RaporlarPage />} />
                <Route path="raporlar" element={<RaporlarPage />} />
                <Route path="odalar" element={<OdalarPage />} />
                <Route path="oda-tipleri" element={<OdaTipleriPage />} />
                <Route path="sezon-fiyatlari" element={<SezonFiyatlariPage />} />
                <Route path="ek-hizmetler" element={<EkHizmetlerPage />} />
                <Route path="personel" element={<PersonelPage />} />
                <Route path="islem-loglari" element={<IslemLogPage />} />
              </Route>
            </Route>

            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
        <Toaster position="top-right" />
      </AuthProvider>
    </QueryClientProvider>
  );
}
