import { useTheme } from '../ThemeProvider';
import Avatar from '../ui/Avatar';

export default function Topbar({ title, user, onMenu, onLogout }) {
  const { theme, toggleTheme } = useTheme();

  return (
    <header className="layout-topbar">
      <div className="flex items-center gap-3">
        {onMenu && <button type="button" className="layout-icon-button md:hidden" onClick={onMenu} aria-label="Open menu">☰</button>}
        <h2>{title}</h2>
      </div>
      <div className="layout-topbar-actions">
        <button type="button" onClick={toggleTheme} className="layout-icon-button" aria-label="Toggle theme">
          {theme === 'dark' ? '☀' : '☾'}
        </button>
        <button type="button" className="layout-icon-button" aria-label="Notifications">
          ◦
        </button>
        <div className="layout-avatar-menu">
          <Avatar name={user?.name || 'User'} />
          <button type="button" onClick={onLogout}>Logout</button>
        </div>
      </div>
    </header>
  );
}
