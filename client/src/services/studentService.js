import { request } from './apiClient';

export function listAvailableExams() {
  // Gets exams the logged-in student is allowed to start now or later.
  return request('/api/student/exams/available');
}

export function startStudentExam(examId) {
  // Creates or resumes an in-progress attempt and loads exam questions.
  return request(`/api/student/exams/${examId}/start`);
}

export function listStudentAttempts() {
  // Gets the student's previous attempts for dashboard history.
  return request('/api/student/attempts');
}

export function saveStudentAnswer(attemptId, questionId, selectedOption) {
  // Auto-saves one selected answer while the exam is still in progress.
  return request(`/api/student/attempts/${attemptId}/answer`, {
    method: 'POST',
    body: JSON.stringify({ questionId, selectedOption }),
  });
}

export function submitStudentAttempt(attemptId, answers) {
  // Final submission sends all answers and asks backend to calculate score.
  return request(`/api/student/attempts/${attemptId}/submit`, {
    method: 'POST',
    body: JSON.stringify({ answers }),
  });
}

export function getStudentResult(attemptId) {
  return request(`/api/student/attempts/${attemptId}/result`);
}

export function getStudentCertificate(attemptId) {
  return request(`/api/student/certificates/${attemptId}`);
}

export function certificateDownloadUrl(certificateId) {
  return `/api/student/certificate?id=${encodeURIComponent(certificateId)}`;
}

export function reportProctoringEvent(attemptId, eventType, warningCount, detail = '') {
  // Sends proctoring warnings such as tab switch or camera stop to the backend.
  return request(`/api/student/attempts/${attemptId}/proctoring-event`, {
    method: 'POST',
    body: JSON.stringify({ eventType, warningCount, detail }),
  });
}
