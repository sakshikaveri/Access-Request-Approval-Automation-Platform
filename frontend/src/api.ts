const API = (import.meta as any).env.VITE_API_URL || '';

async function request(path: string, options: RequestInit = {}) {
  const token = localStorage.getItem('accessflow.token');
  const response = await fetch(`${API}${path}`, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...options.headers }
  });
  if (response.status === 401) {
    localStorage.removeItem('accessflow.token');
    window.location.hash = '/login';
  }
  if (!response.ok) {
    const body = await response.json().catch(() => ({ error: 'Request failed' }));
    throw new Error(body.error || body.message || 'Request failed');
  }
  return response.status === 204 ? null : response.json();
}

export const api = {
  login: (email: string, password: string) => request('/api/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) }),
  signup: (name: string, email: string, password: string) => request('/api/auth/signup', { method: 'POST', body: JSON.stringify({ name, email, password }) }),
  profile: () => request('/api/user/profile'),
  dashboard: () => request('/api/dashboard'),
  adminDashboard: () => request('/api/admin/dashboard'),
  mine: () => request('/api/requests/mine'),
  pending: () => request('/api/requests/pending'),
  queue: () => request('/api/requests/queue'),
  details: (id: string) => request(`/api/requests/${id}`),
  submit: (body: unknown) => request('/api/requests', { method: 'POST', body: JSON.stringify(body) }),
  decide: (id: number, action: 'approve' | 'reject', note: string) => request(`/api/requests/${id}/${action}`, { method: 'POST', body: JSON.stringify({ note }) }),
  notifications: () => request('/api/notifications'),
  readNotification: (id: number) => request(`/api/notifications/${id}/read`, { method: 'POST' }),
  audit: () => request('/api/admin/audit'),
  workflows: () => request('/api/admin/workflows'),
  saveWorkflow: (body: unknown) => request('/api/admin/workflows', { method: 'POST', body: JSON.stringify(body) })
}
