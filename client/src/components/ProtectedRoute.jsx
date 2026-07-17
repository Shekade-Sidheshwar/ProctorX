import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import PageLoader from './ui/PageLoader';

export default function ProtectedRoute({ children, role }) {
  const { user, checkingSession } = useAuth();

  if (checkingSession) {
    return <PageLoader />;
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  const userRole = String(user.role || '').trim().toUpperCase();
  if (role && userRole !== role) {
    return <Navigate to={`/${userRole.toLowerCase()}/dashboard`} replace />;
  }

  return children;
}
