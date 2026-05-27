import axios from 'axios';

const API = axios.create({ baseURL: '/api' });

// Attach JWT token to every request automatically
API.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

export const authService = {
  register: (data) => API.post('/auth/register', data).then(r => r.data),
  login:    (data) => API.post('/auth/login',    data).then(r => r.data),
};

export default API;
