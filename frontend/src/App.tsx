import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Toaster } from 'react-hot-toast';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { getRoleHomePath, useAuth } from './auth/useAuth';
import { AppLayout } from './components/AppLayout';
import { PlaceholderPage } from './pages/PlaceholderPage';
import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';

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
                <Route
                  index
                  element={
                    <PlaceholderPage
                      title="Misafir Paneli"
                      description="Müsait oda arama, rezervasyonlarım ve geçmiş konaklamalar ekranları bir sonraki adımda eklenecektir."
                    />
                  }
                />
                <Route
                  path="ara"
                  element={
                    <PlaceholderPage
                      title="Oda Ara"
                      description="Tarih aralığına göre müsait oda arama ve rezervasyon oluşturma ekranı."
                    />
                  }
                />
                <Route
                  path="rezervasyonlarim"
                  element={
                    <PlaceholderPage
                      title="Rezervasyonlarım"
                      description="Aktif ve geçmiş rezervasyonlarınızı görüntüleme ve iptal ekranı."
                    />
                  }
                />
                <Route
                  path="gecmis"
                  element={
                    <PlaceholderPage
                      title="Geçmiş Konaklamalarım"
                      description="Tamamlanmış konaklamalar ve ödeme özeti ekranı."
                    />
                  }
                />
              </Route>
            </Route>

            <Route element={<ProtectedRoute allowedRoles={['RESEPSIYON', 'YONETICI']} />}>
              <Route path="/resepsiyon" element={<AppLayout />}>
                <Route
                  index
                  element={
                    <PlaceholderPage
                      title="Resepsiyon — Bugün"
                      description="Bugünkü giriş ve çıkış hareketleri ekranı bir sonraki adımda eklenecektir."
                    />
                  }
                />
                <Route
                  path="rezervasyonlar"
                  element={
                    <PlaceholderPage
                      title="Resepsiyon — Rezervasyonlar"
                      description="Rezervasyon filtreleme, onaylama ve iptal ekranı."
                    />
                  }
                />
                <Route
                  path="odalar"
                  element={
                    <PlaceholderPage
                      title="Resepsiyon — Oda Durumu"
                      description="Oda durum panosu ve temizlik kaydı ekranı."
                    />
                  }
                />
              </Route>
            </Route>

            <Route element={<ProtectedRoute allowedRoles={['YONETICI']} />}>
              <Route path="/yonetici" element={<AppLayout />}>
                <Route
                  index
                  element={
                    <PlaceholderPage
                      title="Yönetici — Aylık Raporlar"
                      description="Aylık doluluk ve gelir grafikleri ekranı bir sonraki adımda eklenecektir."
                    />
                  }
                />
                <Route
                  path="odalar"
                  element={
                    <PlaceholderPage
                      title="Yönetici — Odalar"
                      description="Oda CRUD ve BOS↔BAKIMDA durum yönetimi ekranı."
                    />
                  }
                />
                <Route
                  path="oda-tipleri"
                  element={
                    <PlaceholderPage
                      title="Yönetici — Oda Tipleri"
                      description="Oda tipi CRUD ekranı."
                    />
                  }
                />
                <Route
                  path="sezon-fiyatlari"
                  element={
                    <PlaceholderPage
                      title="Yönetici — Sezon Fiyatları"
                      description="Sezon fiyatı tanımlama ve güncelleme ekranı."
                    />
                  }
                />
                <Route
                  path="ek-hizmetler"
                  element={
                    <PlaceholderPage
                      title="Yönetici — Ek Hizmetler"
                      description="Ek hizmet kataloğu CRUD ekranı."
                    />
                  }
                />
                <Route
                  path="personel"
                  element={
                    <PlaceholderPage
                      title="Yönetici — Personel"
                      description="Personel ve kullanıcı hesabı yönetim ekranı."
                    />
                  }
                />
                <Route
                  path="islem-loglari"
                  element={
                    <PlaceholderPage
                      title="Yönetici — İşlem Logları"
                      description="Veritabanı denetim kayıtları ekranı."
                    />
                  }
                />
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
