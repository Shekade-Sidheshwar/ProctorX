import { request } from './apiClient';

export async function login(email, password) {
  return request("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
}

export async function register(name, email, password, role) {
  return request("/api/auth/register", {
    method: "POST",
    body: JSON.stringify({ name, email, password, role }),
  });
}

export async function googleAuth(credential, mode = 'login', role = 'STUDENT') {
  return request('/api/auth/google', {
    method: 'POST',
    body: JSON.stringify({ credential, mode, role }),
  });
}

export async function logout() {
  return request("/api/auth/logout", {
    method: "GET",
  });
}

export async function me() {
  return request("/api/auth/me", {
    method: "GET",
  });
}

export async function forgotPassword(email) {
  return request('/api/auth/forgot-password', {
    method: 'POST',
    body: JSON.stringify({ email }),
  });
}

export async function validateResetToken(token) {
  return request(`/api/auth/reset-password?token=${encodeURIComponent(token)}`);
}

export async function resetPassword(token, otpCode, newPassword, confirmPassword) {
  return request('/api/auth/reset-password', {
    method: 'POST',
    body: JSON.stringify({ token, otpCode, newPassword, confirmPassword }),
  });
}

export async function changePassword(currentPassword, newPassword, confirmPassword) {
  return request('/api/profile/change-password', {
    method: 'POST',
    body: JSON.stringify({ currentPassword, newPassword, confirmPassword }),
  });
}
