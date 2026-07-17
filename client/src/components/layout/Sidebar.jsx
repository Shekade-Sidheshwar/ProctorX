import { NavLink } from 'react-router-dom';
import Avatar from '../ui/Avatar';
import Badge from '../ui/Badge';

const iconMap = {
  dashboard: '▦',
  users: '◉',
  subjects: '▤',
  exams: '▣',
  reports: '▥',
  settings: '⚙',
  questions: '☷',
  results: '▧',
  proctoring: '◌',
  certificates: '★',
  profile: '●',
};

export default function Sidebar({
  role = 'Student',
  items = [],
  user,
  collapsed = false,
  onToggle,
  onLogout,
  mobileOpen = false,
  onClose,
}) {
  return (
    <>
      {mobileOpen && <button type="button" className="layout-backdrop" aria-label="Close menu" onClick={onClose} />}
      <aside className={`layout-sidebar ${collapsed ? 'layout-sidebar-collapsed' : ''} ${mobileOpen ? 'layout-sidebar-open' : ''}`}>
        <div className="layout-logo">
          <span className="layout-logo-icon">⌂</span>
          {!collapsed && <strong>ExamPortal</strong>}
          {onToggle && (
            <button type="button" onClick={onToggle} className="layout-collapse" aria-label="Toggle sidebar">
              {collapsed ? '›' : '‹'}
            </button>
          )}
        </div>
        <nav className="layout-nav">
          {items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              title={item.label}
              className={({ isActive }) => `layout-nav-link ${isActive ? 'layout-nav-link-active' : ''}`}
              onClick={onClose}
            >
              <span>{item.icon || iconMap[item.key] || '•'}</span>
              {!collapsed && <em>{item.label}</em>}
            </NavLink>
          ))}
        </nav>
        <div className="layout-sidebar-user">
          <Avatar name={user?.name || role} size="md" />
          {!collapsed && (
            <div className="min-w-0">
              <p>{user?.name || role}</p>
              <Badge variant="primary">{role}</Badge>
            </div>
          )}
        </div>
        <button type="button" className="layout-logout" onClick={onLogout}>
          <span>↳</span>
          {!collapsed && <em>Logout</em>}
        </button>
      </aside>
    </>
  );
}
