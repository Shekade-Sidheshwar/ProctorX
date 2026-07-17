import { useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import AppLayout from '../../components/layout/AppLayout';

const navItems = [
  { to: '/student/dashboard', label: 'Dashboard', key: 'dashboard' },
];

export default function StudentLayout() {
  const { user, logout } = useAuth();
  const location = useLocation();
  const inExam = location.pathname.includes('/room');
  const title = location.pathname.includes('result')
    ? 'Exam Result'
    : location.pathname.includes('certificate')
      ? 'Certificate'
      : 'Student Portal';

  return <AppLayout role="Student" items={navItems} user={user} onLogout={logout} title={title} hideChrome={inExam} />;
}
