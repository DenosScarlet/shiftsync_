// Обёртка над fetch: подставляет access-токен, при ответе 401 один раз обновляет его
// через refresh-токен и повторяет запрос. Access-токен хранится только в памяти,
// refresh-токен — в localStorage (переживает перезагрузку страницы).

const REFRESH_KEY = 'shiftsync.refreshToken';

let accessToken = null;
let refreshPromise = null;
let onAuthLost = () => {};

export class ApiError extends Error {
  constructor(status, message, details) {
    super(message);
    this.status = status;
    this.details = details;
  }
}

export function setAuthLostHandler(fn) {
  onAuthLost = fn;
}

export function getAccessToken() {
  return accessToken;
}

export function getRefreshToken() {
  return localStorage.getItem(REFRESH_KEY);
}

export function hasRefreshToken() {
  return !!getRefreshToken();
}

export function setTokens(tokens) {
  accessToken = tokens.accessToken;
  if (tokens.refreshToken) {
    localStorage.setItem(REFRESH_KEY, tokens.refreshToken);
  }
}

export function clearTokens() {
  accessToken = null;
  localStorage.removeItem(REFRESH_KEY);
}

/** Сколько секунд осталось до истечения JWT (0, если токен не разобрать). */
export function tokenExpiresInSeconds(token) {
  try {
    const part = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const payload = JSON.parse(atob(part));
    return payload.exp - Date.now() / 1000;
  } catch {
    return 0;
  }
}

function rawFetch(path, { method = 'GET', body, auth = true } = {}) {
  const headers = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (auth && accessToken) headers.Authorization = `Bearer ${accessToken}`;
  return fetch(path, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
}

async function parseResponse(res) {
  if (res.ok) {
    return res.status === 204 ? null : res.json();
  }
  let problem = null;
  try {
    problem = await res.json();
  } catch {
    // тело ответа не JSON — оставляем общее сообщение
  }
  throw new ApiError(res.status, problem?.detail || `Ошибка ${res.status}`, problem?.errors);
}

/** Обновление access-токена. Параллельные вызовы делят один запрос (refresh-токен одноразовый). */
export function refreshAccessToken() {
  if (refreshPromise) return refreshPromise;
  const refreshToken = getRefreshToken();
  if (!refreshToken) return Promise.resolve(false);

  refreshPromise = (async () => {
    try {
      const res = await rawFetch('/api/auth/refresh', { method: 'POST', body: { refreshToken }, auth: false });
      if (!res.ok) {
        clearTokens();
        return false;
      }
      setTokens(await res.json());
      return true;
    } catch {
      return false; // нет сети: токены не трогаем
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}

/** Перед (пере)подключением к WebSocket: убеждаемся, что токен не истекает в ближайшую минуту. */
export async function ensureFreshToken() {
  if (!accessToken || tokenExpiresInSeconds(accessToken) < 60) {
    await refreshAccessToken();
  }
}

export async function request(path, options = {}) {
  let res = await rawFetch(path, options);
  if (res.status === 401 && options.auth !== false) {
    if (await refreshAccessToken()) {
      res = await rawFetch(path, options);
    } else {
      onAuthLost();
    }
  }
  return parseResponse(res);
}

/** Текст ошибки для показа пользователю (с перечнем полей при ошибках валидации). */
export function errorText(e) {
  if (e instanceof ApiError && e.details && typeof e.details === 'object') {
    const fields = Object.values(e.details).join('; ');
    if (fields) return fields;
  }
  return e?.message || 'Что-то пошло не так';
}
