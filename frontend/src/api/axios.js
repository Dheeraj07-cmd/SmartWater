import axios from 'axios';

const baseURL = (import.meta.env.VITE_API_URL || 'http://localhost:8080/api/v1').replace(/\/+$/, '');

const api = axios.create({
  baseURL,
  timeout: 25000, // 25s covers Groq AI tool-calling (Gateway TimeLimiter = 20s)
  headers: {
    'Content-Type': 'application/json',
  },
});

// Automatically attach the JWT token stored under 'jwt_token'
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('jwt_token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    if (config.data instanceof FormData) {
      delete config.headers['Content-Type'];
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Standardized handling for Gateway Redis Rate Limit (429), Circuit Breaker (503), and Blacklisted JWT (401)
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const serverMessage = error.response?.data?.message;
    const requestUrl = error.config?.url || '';

    if (status === 429) {
      error.friendlyMessage = 'Too many requests. Please wait a few seconds and try again.';
    } else if (status === 503) {
      error.friendlyMessage =
        serverMessage || 'This SmartWater service is temporarily unavailable. Please try again shortly.';
    } else if (status === 401) {
      error.friendlyMessage = serverMessage || 'Session expired or logged out. Please sign in again.';
      // Clear stale/blacklisted token and bounce to login on protected API calls
      if (!requestUrl.includes('/auth/') && window.location.pathname !== '/login') {
        localStorage.clear();
        window.location.href = '/login';
      }
    } else {
      error.friendlyMessage = serverMessage || error.message || 'Unexpected request error.';
    }

    return Promise.reject(error);
  }
);

export default api;