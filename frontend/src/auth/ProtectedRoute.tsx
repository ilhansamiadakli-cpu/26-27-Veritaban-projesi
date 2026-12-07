import type { ReactNode } from 'react';
import { Navigate, Outlet } from 'react-router-dom';
import type { KullaniciRol } from '../api/types';
import { getRoleHomePath, useAuth } from './useAuth';

interface ProtectedRouteProps {
  allowedRoles?: KullaniciRol[];
  children?: ReactNode;
}

export function ProtectedRoute({ allowedRoles, children }: ProtectedRouteProps) {
  const { user, token, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
        <div className="rounded-lg border border-slate-200 bg-white px-6 py-4 text-sm text-slate-600 shadow-sm">
          Oturum doğrulanıyor...
        </div>
      </div>
    );
  }

  if (!token || !user) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.rol)) {
    return <Navigate to={getRoleHomePath(user.rol)} replace />;
  }

  return children ? <>{children}</> : <Outlet />;
}
