import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import Layout from './components/Layout.jsx';
import AuthPage from './pages/AuthPage.jsx';
import GroupPage from './pages/GroupPage.jsx';
import GroupsPage from './pages/GroupsPage.jsx';
import JoinPage from './pages/JoinPage.jsx';
import MySchedulePage from './pages/MySchedulePage.jsx';

function LoginRoute() {
  const { user } = useAuth();
  const location = useLocation();
  if (user) return <Navigate to={location.state?.from || '/'} replace />;
  return <AuthPage />;
}

function RequireAuth() {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return <Layout />;
}

export default function App() {
  const { loading } = useAuth();
  if (loading) return <div className="center muted">Загрузка…</div>;

  return (
    <Routes>
      <Route path="/login" element={<LoginRoute />} />
      <Route element={<RequireAuth />}>
        <Route path="/" element={<GroupsPage />} />
        <Route path="/groups/:groupId" element={<GroupPage />} />
        <Route path="/me" element={<MySchedulePage />} />
        <Route path="/join/:code" element={<JoinPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
