const TOKEN_KEY = 'bw_token';

export const getToken = () => localStorage.getItem(TOKEN_KEY);

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

/** Turns an RFC 7807 problem response into one readable message. */
function messageFrom(data, status) {
  if (data?.errors) return Object.values(data.errors).join('. ');
  if (data?.detail) return data.detail;
  return status === 401 ? 'Please log in to continue' : `Request failed (${status})`;
}

export async function api(path, { method = 'GET', body } = {}) {
  const headers = {};
  const token = getToken();
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(path, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    if (res.status === 401 && token) window.dispatchEvent(new Event('bw-logout'));
    throw new ApiError(messageFrom(data, res.status), res.status);
  }
  return data;
}
