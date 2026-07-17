import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import ChangePasswordPanel from '../../components/ChangePasswordPanel';
import { certificateDownloadUrl, listAvailableExams, listStudentAttempts } from '../../services/studentService';

function formatDate(value) {
  if (!value || value === 'null') return 'Open schedule';
  return new Date(value).toLocaleString();
}

function statusClass(status) {
  if (status === 'OPEN') return 'bg-emerald-100 text-emerald-800';
  if (status === 'CLOSED') return 'bg-red-100 text-red-800';
  return 'bg-slate-100 text-slate-700';
}

function examWindow(exam) {
  if (!exam.isReattempt) {
    return {
      start: exam.startTime,
      end: exam.endTime,
      label: formatDate(exam.startTime),
    };
  }
  return {
    start: exam.reattemptStartTime,
    end: exam.reattemptEndTime,
    label: `${formatDate(exam.reattemptStartTime)} to ${formatDate(exam.reattemptEndTime)}`,
  };
}

export default function Dashboard() {
  // Student dashboard shows two main things:
  // 1. exams that the student can start
  // 2. past attempts with result and certificate links
  const [exams, setExams] = useState([]);
  const [attempts, setAttempts] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    // Both lists are loaded together so the student sees current exam options
    // and previous attempt history after one page load.
    Promise.all([listAvailableExams(), listStudentAttempts()])
      .then(([examData, attemptData]) => {
        setExams(examData.exams || []);
        setAttempts(attemptData.attempts || []);
      })
      .catch((err) => setError(err.message));
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="page-title">Dashboard</h2>
        <p className="page-subtitle">Start available exams and review completed attempts.</p>
      </div>
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}

      <section className="card-pad">
        {/* Available exams include normal exams and teacher-granted re-attempts.
            The Start button is enabled only when the backend says the exam window is open. */}
        <h3 className="text-lg font-semibold">Available Exams</h3>
        <div className="mt-4 grid gap-3 md:grid-cols-2">
          {exams.map((exam) => (
            <div key={exam.id} className="rounded-lg border border-slate-200 p-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h4 className="font-semibold">{exam.title}</h4>
                    {exam.isReattempt && <span className="badge badge-amber">Re-attempt</span>}
                  </div>
                  {exam.subjectName && <p className="mt-1 text-xs font-semibold uppercase text-indigo-600">{exam.subjectName}</p>}
                  <p className="mt-1 text-sm text-slate-600">{exam.description}</p>
                  <div className="mt-3 flex flex-wrap items-center gap-2 text-sm text-slate-600">
                    <span>{examWindow(exam).label}</span>
                  <span className={`badge ${statusClass(exam.timeStatus)}`}>
                      {exam.timeStatusLabel || 'Open now'}
                    </span>
                  </div>
                </div>
                {exam.startAllowed ? (
                  <Link to={`/student/exams/${exam.id}/lobby`} className={exam.isReattempt ? 'rounded-md bg-emerald-600 px-3 py-2 text-sm font-semibold text-white hover:bg-emerald-700' : 'btn-primary px-3 py-2 text-sm'}>
                    Start
                  </Link>
                ) : (
                  <button
                    disabled
                    title={exam.isReattempt ? `Your re-attempt window: ${examWindow(exam).label}` : undefined}
                    className="btn-secondary px-3 py-2 text-sm text-slate-500"
                  >
                    Start
                  </button>
                )}
              </div>
            </div>
          ))}
          {exams.length === 0 && <p className="text-sm text-slate-600">No new exams are available.</p>}
        </div>
      </section>

      <section className="card-pad overflow-x-auto">
        {/* Past attempts help the student review marks, result status, and certificates. */}
        <h3 className="text-lg font-semibold">Past Attempts</h3>
        <table className="data-table mt-4">
          <thead>
            <tr>
              <th className="py-2 pr-4">Exam</th>
              <th className="py-2 pr-4">Score</th>
              <th className="py-2 pr-4">Status</th>
              <th className="py-2 pr-4">Result</th>
              <th className="py-2 pr-4">Certificate</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {attempts.map((attempt) => (
              <tr key={attempt.attemptId}>
                <td className="py-3 pr-4">
                  <div className="font-medium">{attempt.title}</div>
                  {attempt.subjectName && <div className="text-xs text-slate-500">{attempt.subjectName}</div>}
                </td>
                <td className="py-3 pr-4">{Number(attempt.score).toFixed(1)} / {attempt.totalMarks}</td>
                <td className="py-3 pr-4">{attempt.status}</td>
                <td className="py-3 pr-4">
                  {attempt.status === 'IN_PROGRESS' ? (
                    <span className="text-slate-500">In progress</span>
                  ) : (
                    <Link to={`/student/attempts/${attempt.attemptId}/result`} className="text-sky-700 hover:text-sky-900">
                      View
                    </Link>
                  )}
                </td>
                <td className="py-3 pr-4">
                  {attempt.passed && attempt.certificateEnabled && attempt.certificateReady && attempt.certificateId ? (
                    <a href={certificateDownloadUrl(attempt.certificateId)} className="text-emerald-700 hover:text-emerald-900">
                      Download
                    </a>
                  ) : attempt.passed && attempt.certificateEnabled ? (
                    <span className="text-slate-500">Preparing</span>
                  ) : (
                    <span className="text-slate-400">-</span>
                  )}
                </td>
              </tr>
            ))}
            {attempts.length === 0 && (
              <tr>
                <td colSpan="5" className="py-6 text-center text-slate-600">No attempts yet.</td>
              </tr>
            )}
          </tbody>
        </table>
      </section>
      <ChangePasswordPanel />
    </div>
  );
}
