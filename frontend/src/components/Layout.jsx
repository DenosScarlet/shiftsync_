import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../auth.jsx';

export default function Layout() {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  const groupsActive = pathname === '/' || pathname.startsWith('/groups');

  return (
    <div className="app">
      <header className="topbar">
        <span className="brand">ShiftSync</span>
        <span className="topbar-right">
          <span className="muted">{user.displayName}</span>
          <button type="button" className="link" onClick={logout}>Выйти</button>
        </span>
      </header>

      <main className="content">
        <Outlet />
      </main>

      <nav className="bottom-nav">
        <NavLink to="/" className={groupsActive ? 'active' : ''}>Группы</NavLink>
        <NavLink to="/me">Моё расписание</NavLink>
      </nav>
    </div>
  );
}
