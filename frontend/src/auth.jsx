import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import {
  clearTokens, getRefreshToken, hasRefreshToken, refreshAccessToken, request,
  setAuthLostHandler, setTokens,
} from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  // При запуске: если есть сохранённый refresh-токен, пробуем войти без пароля
  useEffect(() => {
    setAuthLostHandler(() => setUser(null));
    let cancelled = false;
    (async () => {
      if (hasRefreshToken() && (await refreshAccessToken())) {
        try {
          const me = await request('/api/users/me');
          if (!cancelled) setUser(me);
        } catch {
          // не получилось — покажем форму входа
        }
      }
      if (!cancelled) setLoading(false);
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const login = useCallback(async (email, password) => {
    const tokens = await request('/api/auth/login', { method: 'POST', body: { email, password }, auth: false });
    setTokens(tokens);
    setUser(await request('/api/users/me'));
  }, []);

  const register = useCallback(async (data) => {
    const tokens = await request('/api/auth/register', { method: 'POST', body: data, auth: false });
    setTokens(tokens);
    setUser(await request('/api/users/me'));
  }, []);

  const logout = useCallback(async () => {
    const refreshToken = getRefreshToken();
    if (refreshToken) {
      try {
        await request('/api/auth/logout', { method: 'POST', body: { refreshToken }, auth: false });
      } catch {
        // выходим локально в любом случае
      }
    }
    clearTokens();
    setUser(null);
  }, []);

  const value = useMemo(() => ({ user, loading, login, register, logout }), [user, loading, login, register, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
