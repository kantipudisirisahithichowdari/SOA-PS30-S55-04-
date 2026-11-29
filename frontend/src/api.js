const API_BASE = import.meta.env.VITE_API_BASE || '/api';

async function request(path, options = {}) {
  const token = localStorage.getItem('vc_token');
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {})
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers
  });

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = text;
  }

  if (!res.ok) {
    const msg =
      (data && typeof data === 'object' && (data.message?.toString() || data.error)) ||
      (typeof data === 'string' && data) ||
      `Request failed (${res.status})`;
    throw new Error(typeof msg === 'object' ? JSON.stringify(msg) : msg);
  }
  return data;
}

export const api = {
  register: (payload) => request('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload) => request('/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  me: () => request('/auth/me'),
  getPackages: () => request('/packages'),
  searchPackages: (params) => {
    const qs = new URLSearchParams();
    if (params.query) qs.set('query', params.query);
    if (params.category) qs.set('category', params.category);
    if (params.maxPrice) qs.set('maxPrice', params.maxPrice);
    if (params.minSeats) qs.set('minSeats', params.minSeats);
    const s = qs.toString();
    return request(`/packages/search${s ? `?${s}` : ''}`);
  },
  recommendPackages: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.query) qs.set('query', params.query);
    if (params.category) qs.set('category', params.category);
    if (params.maxPrice) qs.set('maxPrice', params.maxPrice);
    if (params.travelers) qs.set('travelers', params.travelers);
    const s = qs.toString();
    return request(`/packages/recommendations${s ? `?${s}` : ''}`);
  },
  createPackage: (payload) => request('/packages', { method: 'POST', body: JSON.stringify(payload) }),
  deletePackage: (id) => request(`/packages/${id}`, { method: 'DELETE' }),
  getReviews: (id) => request(`/packages/${id}/reviews`),
  addReview: (id, payload) => request(`/packages/${id}/reviews`, { method: 'POST', body: JSON.stringify(payload) }),
  createBooking: (payload) => request('/bookings', { method: 'POST', body: JSON.stringify(payload) }),
  getMyBookings: () => request('/bookings/my'),
  getAllBookings: () => request('/bookings'),
  cancelBooking: (id) => request(`/bookings/${id}/cancel`, { method: 'PUT' }),
  getAllPayments: () => request('/payments')
};

