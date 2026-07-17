const API_BASE_URL = import.meta.env.VITE_API_URL || '';
const cache = new Map();
const activeControllers = new Map();
const CACHEABLE_GETS = new Set([
  '/api/teacher/subjects',
  '/api/admin/settings',
  '/api/admin/subjects',
]);

function urlFor(path) {
  if (/^https?:\/\//i.test(path)) return path;
  return `${API_BASE_URL}${path}`;
}

function emitApiError(message, type = 'error') {
  window.dispatchEvent(new CustomEvent('proctorx:toast', { detail: { type, message } }));
}

function shouldRedirectOnUnauthorized(path) {
  if (path.startsWith('/api/auth/')) {
    return false;
  }
  return window.location.pathname !== '/login';
}

export function clearApiCache(prefix = '') {
  for (const key of cache.keys()) {
    if (!prefix || key.includes(prefix)) {
      cache.delete(key);
    }
  }
}

export async function request(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase();
  const cacheKey = `${method}:${path}`;
  const shouldCache = method === 'GET' && CACHEABLE_GETS.has(path);

  if (shouldCache && cache.has(cacheKey)) {
    return cache.get(cacheKey);
  }

  const controller = options.signal ? null : new AbortController();
  if (options.cancelStale && controller) {
    activeControllers.get(cacheKey)?.abort();
    activeControllers.set(cacheKey, controller);
  }

  const token = localStorage.getItem('proctorx_token');
  let response;
  try {
    response = await fetch(urlFor(path), {
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(options.headers || {}),
      },
      ...options,
      signal: options.signal || controller?.signal,
    });
  } catch (error) {
    const message = 'Backend server is not reachable. Please start the backend on http://127.0.0.1:8081.';
    emitApiError(message);
    throw new Error(message);
  }

  const contentType = response.headers.get('content-type') || '';
  const body = await response.text();
  let data = {};

  if (body && contentType.includes('application/json')) {
    data = JSON.parse(body);
  } else if (body) {
    const preview = body.replace(/\s+/g, ' ').slice(0, 120);
    throw new Error(`API returned non-JSON response (${response.status}). ${preview}`);
  }

  if (!response.ok || data.success === false) {
    if (response.status === 401) {
      localStorage.removeItem('proctorx_token');
      localStorage.removeItem('proctorx_user');
      if (shouldRedirectOnUnauthorized(path)) {
        window.location.assign('/login');
      }
    }
    if (response.status === 403 && data.message === 'Your account has been deactivated.') {
      localStorage.removeItem('proctorx_user');
      window.location.assign('/login?message=Your%20account%20has%20been%20deactivated.');
    }
    if (response.status >= 500) {
      emitApiError(data.message || 'Server error. Please try again.');
    }
    throw new Error(data.message || 'Request failed.');
  }
  if (shouldCache) {
    cache.set(cacheKey, data);
  }
  if (method !== 'GET') {
    clearApiCache();
  }
  return data;
}
