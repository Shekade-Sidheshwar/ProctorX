import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import Sidebar from './Sidebar';
import Topbar from './Topbar';

export default function AppLayout({ role, items, user, onLogout, title, hideChrome = false }) {
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);

  if (hideChrome) {
    return <Outlet />;
  }

  return (
    <div className={`layout-shell ${collapsed ? 'layout-shell-collapsed' : ''}`}>
      <Sidebar
        role={role}
        items={items}
        user={user}
        collapsed={collapsed}
        mobileOpen={mobileOpen}
        onToggle={() => setCollapsed((current) => !current)}
        onClose={() => setMobileOpen(false)}
        onLogout={onLogout}
      />
      <main className="layout-main">
        <Topbar title={title} user={user} onMenu={() => setMobileOpen(true)} onLogout={onLogout} />
        <div className="layout-page page-fade">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
