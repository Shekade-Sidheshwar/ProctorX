import { request } from './apiClient';

export function getTeacherDashboard() {
  return request('/api/teacher/dashboard');
}

export function listTeacherExams() {
  return request('/api/teacher/exams');
}

export function listSubjects() {
  return request('/api/teacher/subjects');
}

export function getTeacherExam(examId) {
  return request(`/api/teacher/exams/${examId}`);
}

export function createTeacherExam(exam) {
  return request('/api/teacher/exams', {
    method: 'POST',
    body: JSON.stringify(exam),
  });
}

export function publishTeacherExam(examId) {
  return request(`/api/teacher/exams/${examId}/publish`, {
    method: 'PUT',
  });
}

export function updateTeacherExamMarks(examId, marks) {
  return request(`/api/teacher/exams/${examId}`, {
    method: 'PUT',
    body: JSON.stringify(marks),
  });
}

export function updateTeacherExamSettings(examId, settings) {
  return request(`/api/teacher/exams/${examId}`, {
    method: 'PUT',
    body: JSON.stringify(settings),
  });
}

export function addTeacherQuestion(examId, question) {
  return request(`/api/teacher/exams/${examId}/questions`, {
    method: 'POST',
    body: JSON.stringify(question),
  });
}

export function updateTeacherQuestion(questionId, question) {
  return request(`/api/teacher/questions/${questionId}`, {
    method: 'PUT',
    body: JSON.stringify(question),
  });
}

export function deleteTeacherQuestion(questionId) {
  return request(`/api/teacher/questions/${questionId}`, {
    method: 'DELETE',
  });
}

export function listExamResults(examId) {
  return request(`/api/teacher/exams/${examId}/results`);
}

export function getExamResultDetail(examId, attemptId) {
  return request(`/api/teacher/exams/${examId}/results/${attemptId}`);
}

export function getExamAnalytics(examId) {
  return request(`/api/teacher/analytics?examId=${encodeURIComponent(examId)}`);
}

export function listMissedStudents(examId) {
  return request(`/api/teacher/exams/${examId}/missed-students`);
}

export function grantReattempt(examId, payload) {
  return request(`/api/teacher/exams/${examId}/reattempt-grant`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function listReattemptGrants(examId) {
  return request(`/api/teacher/exams/${examId}/reattempt-grants`);
}

export function revokeReattemptGrant(grantId) {
  return request(`/api/teacher/reattempt-grants/${grantId}`, {
    method: 'DELETE',
  });
}

export function getProctorLogs(attemptId) {
  return request(`/api/teacher/proctor-logs?attemptId=${encodeURIComponent(attemptId)}`);
}

export function listQuestionBank() {
  return request('/api/teacher/question-bank');
}

export function addQuestionToBank(question) {
  return request('/api/teacher/question-bank', {
    method: 'POST',
    body: JSON.stringify({ ...question, action: 'add' }),
  });
}

export function deleteBankQuestion(questionId) {
  return request('/api/teacher/question-bank', {
    method: 'POST',
    body: JSON.stringify({ action: 'delete', questionId }),
  });
}

export function importBankQuestion(bankQuestionId, examId) {
  return request('/api/teacher/question-bank', {
    method: 'POST',
    body: JSON.stringify({ action: 'import', bankQuestionId, examId }),
  });
}

export function saveQuestionToBank(questionId) {
  return request('/api/teacher/question-bank', {
    method: 'POST',
    body: JSON.stringify({ action: 'saveToBank', questionId }),
  });
}
