import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getProctorLogs, listTeacherExams } from '../../services/teacherService';

const labels = {
  TAB_SWITCH: 'Tab switch',
  WINDOW_BLUR: 'Window blur',
  FULLSCREEN_EXIT: 'Fullscreen exit',
  CAMERA_STOPPED: 'Camera stopped',
  SUSPICIOUS_MOVEMENT: 'Suspicious movement',
  AUTO_SUBMIT: 'Auto-submit',
};

function severity(eventType) {
  if (eventType === 'AUTO_SUBMIT') return 'bg-red-600';
  if (eventType === 'SUSPICIOUS_MOVEMENT') return 'bg-red-500';
  if (eventType === 'FULLSCREEN_EXIT') return 'bg-orange-500';
  if (eventType === 'TAB_SWITCH' || eventType === 'WINDOW_BLUR') return 'bg-amber-500';
  return 'bg-slate-400';
}

function formatDate(value) {
  if (!value || value === 'null') return '-';
  return new Date(value).toLocaleString();
}

export default function ProctorLogs() {
  const [searchParams] = useSearchParams();
  const attemptId = searchParams.get('attemptId');
  const [payload, setPayload] = useState(null);
  const [exams, setExams] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!attemptId) {
      listTeacherExams()
        .then((data) => setExams(data.exams || []))
        .catch((err) => setError(err.message));
      return;
    }
    getProctorLogs(attemptId)
      .then((data) => setPayload(data.proctoring))
      .catch((err) => setError(err.message));
  }, [attemptId]);

  if (error) {
    return <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>;
  }

  if (!attemptId) {
    return (
      <div className="space-y-6">
        <div>
          <h2 className="page-title">Proctoring</h2>
          <p className="page-subtitle">Open an exam result page and choose a student attempt to view its proctoring timeline.</p>
        </div>
        <section className="card-pad">
          <h3 className="text-lg font-semibold">Select an Exam</h3>
          <div className="mt-4 divide-y divide-slate-100">
            {exams.map((exam) => (
              <div key={exam.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <div>
                  <p className="font-medium text-slate-900">{exam.title}</p>
                  <p className="text-sm text-slate-600">
                    {exam.subjectName || exam.customSubjectName || 'General'}
                  </p>
                </div>
                <Link to={`/teacher/exams/${exam.id}/results`} className="btn-secondary">
                  View Attempts
                </Link>
              </div>
            ))}
            {exams.length === 0 && <p className="py-6 text-center text-slate-600">No exams available.</p>}
          </div>
        </section>
      </div>
    );
  }

  if (!payload) {
    return <div className="rounded-md border border-slate-200 bg-white p-6 shadow-sm">Loading proctor logs...</div>;
  }

  const attempt = payload.attempt || {};
  const logs = payload.logs || [];

  return (
    <div className="space-y-6">
      <div>
        <Link to={`/teacher/exams/${attempt.examId}/results`} className="text-sm text-sky-700 hover:text-sky-900">
          Back to results
        </Link>
        <h2 className="mt-2 text-2xl font-semibold">Proctor Timeline</h2>
        <p className="text-sm text-slate-600">{attempt.studentName} | {attempt.examTitle}</p>
      </div>

      <section className="grid gap-4 md:grid-cols-4">
        <div className="rounded-md border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-sm text-slate-600">Started</p>
          <p className="mt-2 font-semibold">{formatDate(attempt.startTime)}</p>
        </div>
        <div className="rounded-md border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-sm text-slate-600">Ended</p>
          <p className="mt-2 font-semibold">{formatDate(attempt.endTime)}</p>
        </div>
        <div className="rounded-md border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-sm text-slate-600">Total warnings</p>
          <p className="mt-2 text-2xl font-semibold">{attempt.finalWarningCount}</p>
        </div>
        <div className="rounded-md border border-slate-200 bg-white p-4 shadow-sm">
          <p className="text-sm text-slate-600">Student</p>
          <p className="mt-2 font-semibold">{attempt.studentEmail}</p>
        </div>
      </section>

      <section className="rounded-md border border-slate-200 bg-white p-5 shadow-sm">
        <div className="relative ml-3 border-l border-slate-200">
          {logs.map((log) => (
            <div key={log.id} className="relative pb-6 pl-8">
              <span className={`absolute -left-[9px] top-1 h-4 w-4 rounded-full border-2 border-white ${severity(log.eventType)}`} />
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-mono text-sm text-slate-600">{log.timeIntoExam}</span>
                <span className="font-semibold">{labels[log.eventType] || log.eventType}</span>
                {log.warningCount > 0 && (
                  <span className="rounded-full bg-amber-100 px-2 py-1 text-xs font-semibold text-amber-800">
                    Warnings {log.warningCount}
                  </span>
                )}
              </div>
              {log.detail && <p className="mt-1 text-sm text-slate-600">{log.detail}</p>}
            </div>
          ))}
          {logs.length === 0 && <p className="py-6 text-center text-slate-600">No proctoring events recorded.</p>}
        </div>
      </section>
    </div>
  );
}
