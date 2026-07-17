import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getStudentResult } from '../../services/studentService';

function correctAnswerText(answer) {
  const option = answer.correctOption || answer.correct_option;
  if (!option) return '';
  const key = `option${option.toUpperCase()}`;
  return answer[key] || answer[`option_${option.toLowerCase()}`] || '';
}

export default function ResultPage() {
  const { attemptId } = useParams();
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    getStudentResult(attemptId)
      .then((data) => setResult(data.result))
      .catch((err) => setError(err.message));
  }, [attemptId]);

  if (error) {
    return <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>;
  }

  if (!result) {
    return <div className="card-pad">Loading result...</div>;
  }

  const score = Number(result.score || 0);
  const totalMarks = Number(result.totalMarks || 0);
  const percent = totalMarks > 0 ? Math.round((score / totalMarks) * 100) : 0;
  const certificateAvailable = Boolean(result.certificateEnabled && result.passed && result.status !== 'IN_PROGRESS');
  const openCertificatePrint = () => {
    window.open(`/student/attempts/${attemptId}/certificate?print=1`, '_blank', 'noopener,noreferrer');
  };

  return (
    <div className="space-y-5">
      <div>
        <h2 className="page-title">Exam result - {result.title}</h2>
        {result.subjectName && <p className="page-subtitle">{result.subjectName}</p>}
        {result.isReattempt && (
          <p className="mt-2 text-sm font-medium text-amber-700">This was a re-attempt granted by your teacher.</p>
        )}
      </div>
      <section className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_230px]">
        <div className="card-pad">
          <div className="flex items-center gap-5">
            <div
              className="grid h-20 w-20 shrink-0 place-items-center rounded-full"
              style={{ background: `conic-gradient(#4f46e5 ${percent * 3.6}deg, #eef2ff 0deg)` }}
            >
              <div className="grid h-14 w-14 place-items-center rounded-full bg-white text-lg font-semibold">
                {percent}%
              </div>
            </div>
            <div>
              <div className="text-3xl font-semibold tracking-tight">{Number(result.score).toFixed(0)} / {result.totalMarks}</div>
              <p className="text-sm text-slate-500">Total marks scored</p>
              <span className={`badge mt-2 ${result.passed ? 'badge-green' : 'badge-red'}`}>
                {result.passed ? 'Passed' : 'Failed'}
              </span>
            </div>
          </div>
          <div className="mt-7 grid grid-cols-2 gap-4 border-t border-slate-200 pt-5 text-sm">
            <div>
              <p className="text-slate-400">Warnings</p>
              <p className="font-semibold text-amber-700">{result.warningCount ?? 0}</p>
            </div>
            <div>
              <p className="text-slate-400">Status</p>
              <p className={result.passed ? 'font-semibold text-emerald-700' : 'font-semibold text-red-700'}>
                {result.passed ? 'Pass' : 'Fail'}
              </p>
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-slate-200 bg-white p-6 text-center shadow-sm">
          <h3 className="text-xl font-semibold text-indigo-700">Certificate of Achievement</h3>
          <p className="mt-2 text-sm text-slate-600">
            {certificateAvailable
              ? 'Your certificate is ready to view and download.'
              : 'Certificate will be available once you pass this exam.'}
          </p>
          {certificateAvailable && (
            <div className="mt-6 flex flex-col gap-2">
              <Link to={`/student/attempts/${attemptId}/certificate`} target="_blank" className="btn-secondary">
                View Certificate
              </Link>
              <button type="button" onClick={openCertificatePrint} className="btn-primary">
                Download Certificate
              </button>
            </div>
          )}
        </div>
      </section>

      <section className="card overflow-x-auto">
        <div className="border-b border-slate-200 p-5">
        <h3 className="text-lg font-semibold">Answer Review</h3>
        </div>
        <table className="data-table">
          <thead>
            <tr>
              <th>#</th>
              <th>Question</th>
              <th>Your answer</th>
              <th>Correct</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {(result.answers || []).map((answer, index) => (
              <tr key={answer.id}>
                <td>{index + 1}</td>
                <td className="group relative font-medium">
                  <span
                    className="cursor-help"
                    title={`Correct answer: ${answer.correctOption}${correctAnswerText(answer) ? ` - ${correctAnswerText(answer)}` : ''}`}
                  >
                    {answer.questionText}
                  </span>
                  <span className="pointer-events-none absolute left-4 top-10 z-10 hidden max-w-md rounded-md border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-700 shadow-lg group-hover:block">
                    Correct answer: {answer.correctOption}{correctAnswerText(answer) ? ` - ${correctAnswerText(answer)}` : ''}
                  </span>
                </td>
                <td>{answer.selectedOption || 'Blank'}</td>
                <td>{answer.correctOption}</td>
                <td>
                  <span className={`badge ${answer.isCorrect ? 'badge-green' : 'badge-red'}`}>
                    {answer.isCorrect ? 'Correct' : 'Wrong'}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
      <Link to="/student/dashboard" className="btn-secondary inline-block">
        Back to dashboard
      </Link>
    </div>
  );
}
