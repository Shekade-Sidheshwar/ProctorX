import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { listAvailableExams } from '../../services/studentService';

export default function ExamLobby() {
  // Exam lobby is the safety screen before the exam room. It shows rules,
  // schedule, marks, and requires the student to confirm the camera check.
  const { examId } = useParams();
  const navigate = useNavigate();
  const [exam, setExam] = useState(null);
  const [cameraReady, setCameraReady] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    // Reuse the available-exams API so students cannot open an exam that is
    // closed, already attempted, or not assigned to them.
    listAvailableExams()
      .then((data) => {
        const found = (data.exams || []).find((item) => String(item.id) === String(examId));
        setExam(found || null);
      })
      .catch((err) => setError(err.message));
  }, [examId]);

  if (error) {
    return <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>;
  }

  if (!exam) {
    return (
      <div className="rounded-md border border-slate-200 bg-white p-6 shadow-sm">
        <h2 className="text-xl font-semibold">Exam not available</h2>
        <p className="mt-2 text-sm text-slate-600">This exam may already be attempted or no longer published.</p>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl rounded-md border border-slate-200 bg-white p-6 shadow-sm">
      <h2 className="text-2xl font-semibold">{exam.title}</h2>
      {exam.isReattempt && <span className="badge badge-amber mt-2 inline-flex">Re-attempt</span>}
      {exam.subjectName && <p className="mt-1 text-sm font-semibold text-indigo-700">{exam.subjectName}</p>}
      <p className="mt-2 text-slate-600">{exam.description}</p>
      <div className="mt-5 grid gap-3 text-sm md:grid-cols-2">
        <div className="rounded-md bg-slate-50 p-3">Total marks: {exam.totalMarks}</div>
        <div className="rounded-md bg-slate-50 p-3">Pass marks: {exam.passMarks}</div>
      </div>
      <div className="mt-4 rounded-md bg-slate-50 p-3 text-sm text-slate-700">
        {exam.isReattempt
          ? `${new Date(exam.reattemptStartTime).toLocaleString()} to ${new Date(exam.reattemptEndTime).toLocaleString()}`
          : (exam.timeStatusLabel || 'Open now')}
      </div>
      <div className="mt-6 rounded-md border border-slate-200 p-4">
        <h3 className="font-semibold">Rules</h3>
        <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
          <li>Do not refresh or close the tab during the exam.</li>
          <li>Answers are auto-saved when selected.</li>
          <li>The exam auto-submits when the timer reaches zero.</li>
        </ul>
      </div>
      <label className="mt-5 flex items-center gap-3 rounded-md border border-slate-200 p-4">
        <input type="checkbox" checked={cameraReady} onChange={(e) => setCameraReady(e.target.checked)} />
        <span>Camera check completed</span>
      </label>
      <div className="mt-6 text-right">
        <button
          disabled={!cameraReady || !exam.startAllowed}
          onClick={() => navigate(`/student/exams/${exam.id}/room`)}
          className="bg-sky-600 text-white hover:bg-sky-700 disabled:opacity-60"
        >
          Start Exam
        </button>
      </div>
    </div>
  );
}
