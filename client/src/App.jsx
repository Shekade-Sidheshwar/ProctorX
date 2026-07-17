import { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import PageLoader from './components/ui/PageLoader';

const Login = lazy(() => import('./pages/Login'));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const ResetPassword = lazy(() => import('./pages/ResetPassword'));
const Register = lazy(() => import('./pages/Register'));
const RegisterChoice = lazy(() => import('./pages/RegisterChoice'));
const AdminDashboard = lazy(() => import('./pages/AdminDashboard'));
const TeacherLayout = lazy(() => import('./pages/teacher/TeacherLayout'));
const TeacherDashboard = lazy(() => import('./pages/teacher/Dashboard'));
const CreateExam = lazy(() => import('./pages/teacher/CreateExam'));
const ExamList = lazy(() => import('./pages/teacher/ExamList'));
const ExamResults = lazy(() => import('./pages/teacher/ExamResults'));
const ExamAnalytics = lazy(() => import('./pages/teacher/ExamAnalytics'));
const ExamQuestions = lazy(() => import('./pages/teacher/ExamQuestions'));
const MissedStudentsPage = lazy(() => import('./pages/teacher/MissedStudentsPage'));
const QuestionBank = lazy(() => import('./pages/teacher/QuestionBank'));
const ProctorLogs = lazy(() => import('./pages/teacher/ProctorLogs'));
const StudentLayout = lazy(() => import('./pages/student/StudentLayout'));
const StudentDashboard = lazy(() => import('./pages/student/Dashboard'));
const ExamLobby = lazy(() => import('./pages/student/ExamLobby'));
const ExamRoom = lazy(() => import('./pages/student/ExamRoom'));
const ResultPage = lazy(() => import('./pages/student/ResultPage'));
const CertificatePage = lazy(() => import('./pages/student/CertificatePage'));

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Suspense fallback={<PageLoader />}>
          <Routes>
            <Route path="/" element={<Navigate to="/login" replace />} />
            <Route path="/login" element={<Login />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/register" element={<RegisterChoice />} />
            <Route path="/register/admin" element={<Navigate to="/register/teacher" replace />} />
            <Route path="/register/teacher" element={<Register role="TEACHER" />} />
            <Route path="/register/student" element={<Register role="STUDENT" />} />
            <Route
              path="/admin/dashboard"
              element={
                <ProtectedRoute role="ADMIN">
                  <AdminDashboard />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/exams/:examId/missed-students"
              element={
                <ProtectedRoute role="ADMIN">
                  <MissedStudentsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/teacher"
              element={
                <ProtectedRoute role="TEACHER">
                  <TeacherLayout />
                </ProtectedRoute>
              }
            >
              <Route index element={<Navigate to="/teacher/dashboard" replace />} />
              <Route path="dashboard" element={<TeacherDashboard />} />
              <Route path="exams" element={<ExamList />} />
              <Route path="exams/create" element={<CreateExam />} />
              <Route path="exams/:examId/questions" element={<ExamQuestions />} />
              <Route path="exams/:examId/results" element={<ExamResults />} />
              <Route path="exams/:examId/missed-students" element={<MissedStudentsPage />} />
              <Route path="exams/:examId/analytics" element={<ExamAnalytics />} />
              <Route path="proctor-logs" element={<ProctorLogs />} />
              <Route path="question-bank" element={<QuestionBank />} />
            </Route>
            <Route
              path="/student"
              element={
                <ProtectedRoute role="STUDENT">
                  <StudentLayout />
                </ProtectedRoute>
              }
            >
              <Route index element={<Navigate to="/student/dashboard" replace />} />
              <Route path="dashboard" element={<StudentDashboard />} />
              <Route path="exams/:examId/lobby" element={<ExamLobby />} />
              <Route path="exams/:examId/room" element={<ExamRoom />} />
              <Route path="attempts/:attemptId/result" element={<ResultPage />} />
              <Route path="attempts/:attemptId/certificate" element={<CertificatePage />} />
            </Route>
            <Route path="*" element={<Navigate to="/login" replace />} />
          </Routes>
        </Suspense>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
