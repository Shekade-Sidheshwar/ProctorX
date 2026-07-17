import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getExamResultDetail, getTeacherExam, listExamResults } from '../../services/teacherService';

const proctorLabels = {
  TAB_SWITCH: 'Tab switch',
  WINDOW_BLUR: 'Window blur',
  FULLSCREEN_EXIT: 'Fullscreen exit',
  CAMERA_STOPPED: 'Camera stopped',
  SUSPICIOUS_MOVEMENT: 'Suspicious movement',
  AUTO_SUBMIT: 'Auto-submit',
};

export default function ExamResults() {
  const { examId } = useParams();
  const [exam, setExam] = useState(null);
  const [results, setResults] = useState([]);
  const [selected, setSelected] = useState(null);
  const [tab, setTab] = useState('answers');
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([getTeacherExam(examId), listExamResults(examId)])
      .then(([examData, resultData]) => {
        setExam(examData.exam);
        setResults(resultData.results || []);
      })
      .catch((err) => setError(err.message));
  }, [examId]);

  const openDetail = async (attemptId) => {
    setError('');
    try {
      const data = await getExamResultDetail(examId, attemptId);
      setSelected(data.result);
      setTab('answers');
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h2 className="text-2xl font-semibold">{exam?.title || 'Exam Results'}</h2>
        <p className="text-sm text-slate-600">
          {exam?.subjectName ? `${exam.subjectName} | ` : ''}Review student attempts, answer sheets, and suspicious activity.
        </p>
      </div>
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}
      <div className="overflow-x-auto rounded-md border border-slate-200 bg-white shadow-sm">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-slate-50 text-slate-600">
            <tr>
              <th className="px-4 py-3">Student</th>
              <th className="px-4 py-3">Score</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3">Warnings</th>
              <th className="px-4 py-3">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {results.map((result) => (
              <tr key={result.attemptId}>
                <td className="px-4 py-3">
                  <div className="font-medium">{result.studentName}</div>
                  <div className="text-slate-600">{result.studentEmail}</div>
                </td>
                <td className="px-4 py-3">{Number(result.score).toFixed(1)}</td>
                <td className="px-4 py-3">{result.status}</td>
                <td className="px-4 py-3">{result.warningCount}</td>
                <td className="px-4 py-3">
                  <button onClick={() => openDetail(result.attemptId)} className="bg-white hover:bg-slate-50">
                    View
                  </button>
                  {result.warningCount >= 2 && (
                    <Link to={`/teacher/proctor-logs?attemptId=${result.attemptId}`} className="ml-2 text-amber-700 hover:text-amber-900">
                      View Proctor Log
                    </Link>
                  )}
                </td>
              </tr>
            ))}
            {results.length === 0 && (
              <tr>
                <td colSpan="5" className="px-4 py-8 text-center text-slate-600">
                  No attempts yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {selected && (
        <section className="rounded-md border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="text-lg font-semibold">{selected.studentName}</h3>
              <p className="text-sm text-slate-600">Score: {Number(selected.score).toFixed(1)} | Status: {selected.status}</p>
            </div>
            <div className="space-x-2">
              <button onClick={() => setTab('answers')} className={tab === 'answers' ? 'bg-sky-600 text-white' : 'bg-white'}>
                Answers
              </button>
              <button onClick={() => setTab('logs')} className={tab === 'logs' ? 'bg-sky-600 text-white' : 'bg-white'}>
                Suspicious Logs
              </button>
            </div>
          </div>

          {tab === 'answers' && (
            <div className="mt-4 divide-y divide-slate-100">
              {(selected.answers || []).map((answer) => (
                <div key={answer.questionId} className="py-3">
                  <p className="font-medium">{answer.questionText}</p>
                  <p className="text-sm text-slate-600">
                    Selected: {answer.selectedOption || 'Blank'} | Correct: {answer.correctOption} | {answer.isCorrect ? 'Correct' : 'Incorrect'}
                  </p>
                </div>
              ))}
              {(selected.answers || []).length === 0 && <p className="py-3 text-sm text-slate-600">No answers recorded.</p>}
            </div>
          )}

          {tab === 'logs' && (
            <div className="mt-4 divide-y divide-slate-100">
              {(selected.proctoringLogs || []).map((log) => (
                <div key={log.id} className="py-3 text-sm">
                  <div className="flex items-center justify-between">
                    <span>{proctorLabels[log.eventType] || log.eventType}</span>
                    <span className="text-slate-600">Warnings: {log.warningCount}</span>
                  </div>
                  {log.detail && <p className="mt-1 text-slate-600">{log.detail}</p>}
                </div>
              ))}
              {(selected.proctoringLogs || []).length === 0 && <p className="py-3 text-sm text-slate-600">No suspicious logs.</p>}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
