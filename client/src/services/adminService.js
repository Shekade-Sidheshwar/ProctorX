import { request } from './apiClient';

export function getAdminDashboard() {
  return request('/api/admin/dashboard');
}

export function getAdminSettings() {
  return request('/api/admin/settings');
}

export function saveAdminSettings(settings) {
  return request('/api/admin/settings', {
    method: 'POST',
    body: JSON.stringify({ settings }),
  });
}

export function testAdminEmail() {
  return request('/api/admin/test-email', {
    method: 'POST',
  });
}

export function getEmailLogs() {
  return request('/api/admin/email-logs');
}

export function clearEmailLogs(id) {
  const suffix = id ? `?id=${encodeURIComponent(id)}` : '';
  return request(`/api/admin/email-logs${suffix}`, {
    method: 'DELETE',
  });
}

export function getAdminCertificates() {
  return request('/api/admin/certificates');
}

export function verifyAdminCertificate(id) {
  return request(`/api/admin/certificate-verify?id=${encodeURIComponent(id)}`);
}

export function getAdminUsers() {
  return request('/api/admin/users');
}

export function getAdminExams() {
  return request('/api/admin/exams');
}

export function getAdminSubjects() {
  return request('/api/admin/subjects');
}

export function saveAdminSubject(payload) {
  return request('/api/admin/subjects', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function updateAdminUser(payload) {
  return request('/api/admin/users', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}
