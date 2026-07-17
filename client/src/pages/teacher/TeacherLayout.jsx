import { useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import AppLayout from '../../components/layout/AppLayout';

const navItems = [
  { to: '/teacher/dashboard', label: 'Dashboard', key: 'dashboard' },
  { to: '/teacher/exams', label: 'My Exams', key: 'exams' },
  { to: '/teacher/question-bank', label: 'Questions', key: 'questions' },
  { to: '/teacher/proctor-logs', label: 'Proctoring', key: 'proctoring' },
  { to: '/teacher/exams/create', label: 'Create Exam', key: 'results' },
];

export default function TeacherLayout() {
  const { user, logout } = useAuth();
  const location = useLocation();
  const title = location.pathname.includes('question-bank')
    ? 'Question Bank'
    : location.pathname.includes('exams')
      ? 'Teacher Exams'
      : 'Teacher Workspace';

  return <AppLayout role="Teacher" items={navItems} user={user} onLogout={logout} title={title} />;
}
