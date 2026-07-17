import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { saveStudentAnswer, startStudentExam, submitStudentAttempt } from '../../services/studentService';
import ProctoringSupervisor from './ProctoringSupervisor';

function formatTime(seconds) {
  if (seconds == null) return '--:--:--';
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const remaining = seconds % 60;
  return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(remaining).padStart(2, '0')}`;
}

function secondsUntil(value) {
  if (!value || value === 'null') return null;
  const remaining = Math.floor((new Date(value).getTime() - Date.now()) / 1000);
  return Math.max(0, remaining);
}

function formatDateTime(value) {
  if (!value || value === 'null') return '';
  return new Date(value).toLocaleString();
}

export default function ExamRoom() {
  // Exam room owns the live attempt state: timer, selected answers,
  // current question, submit confirmation, and proctoring wrapper.
  const { examId } = useParams();
  const navigate = useNavigate();
  const [attemptId, setAttemptId] = useState(null);
  const [exam, setExam] = useState(null);
  const [answers, setAnswers] = useState({});
  const [current, setCurrent] = useState(0);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState('');
  const [proctoringReleased, setProctoringReleased] = useState(false);
  const submittedRef = useRef(false);

  const submit = useCallback(async () => {
    // Submit sends the final answer set to the backend, then moves the student
    // to the result page. submittedRef prevents double-submission.
    if (!attemptId || submittedRef.current) return;
    submittedRef.current = true;
    setError('');
    try {
      const payload = Object.entries(answers).map(([questionId, selectedOption]) => ({
        questionId: Number(questionId),
        selectedOption,
      }));
      await submitStudentAttempt(attemptId, payload);
      setProctoringReleased(true);
      navigate(`/student/attempts/${attemptId}/result`);
    } catch (err) {
      submittedRef.current = false;
      setError(err.message);
    }
  }, [answers, attemptId, navigate]);

  useEffect(() => {
    // Starting an exam creates or resumes an in-progress attempt and returns
    // the questions plus proctoring settings.
    startStudentExam(examId)
      .then((data) => {
        setAttemptId(data.attempt.attemptId);
        setExam(data.attempt.exam);
        const savedAnswers = {};
        data.attempt.exam.questions.forEach((question) => {
          if (question.selectedOption) {
            savedAnswers[question.id] = question.selectedOption;
          }
        });
        setAnswers(savedAnswers);
        const effectiveEndTime = data.attempt.exam.isReattempt
          ? data.attempt.exam.reattemptEndTime
          : data.attempt.exam.endTime;
        const endTimeRemaining = secondsUntil(effectiveEndTime);
        setSecondsLeft(endTimeRemaining);
      })
      .catch((err) => setError(err.message));
  }, [examId]);

  useEffect(() => {
    // Countdown timer auto-submits when the scheduled exam window ends.
    if (secondsLeft == null || submittedRef.current) return undefined;
    const timer = setInterval(() => {
      setSecondsLeft((value) => {
        if (value <= 1) {
          clearInterval(timer);
          submit();
          return 0;
        }
        return value - 1;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [secondsLeft, submit]);

  const selectAnswer = async (questionId, selectedOption) => {
    // Answers are saved immediately when selected, so progress is not lost if
    // the student moves between questions.
    setAnswers((currentAnswers) => ({ ...currentAnswers, [questionId]: selectedOption }));
    if (!attemptId) return;
    setSaving('Saving...');
    try {
      await saveStudentAnswer(attemptId, questionId, selectedOption);
      setSaving('Saved');
      setTimeout(() => setSaving(''), 900);
    } catch (err) {
      setSaving('');
      setError(err.message);
    }
  };

  if (!exam) {
    return (
      <div className="flex min-h-[calc(100vh-57px)] items-center justify-center p-6">
        <div className="rounded-md border border-slate-200 bg-white p-6 shadow-sm">
          {error ? <p className="text-red-700">{error}</p> : <p>Preparing exam...</p>}
        </div>
      </div>
    );
  }

  const question = exam.questions[current];

  const room = (
    <div className="min-h-[calc(100vh-57px)] bg-slate-100">
      <div className="border-b border-slate-200 bg-white px-4 py-3">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4">
          <div>
            <h2 className="font-semibold">{exam.title}</h2>
            <p className="text-sm text-slate-500">{saving || `${Object.keys(answers).length} of ${exam.questions.length} answered`}</p>
            {(exam.isReattempt ? exam.reattemptEndTime : exam.endTime) && (exam.isReattempt ? exam.reattemptEndTime : exam.endTime) !== 'null' && (
              <p className="text-xs text-amber-700">
                {exam.isReattempt ? 'Re-attempt closes' : 'Exam closes'} at {formatDateTime(exam.isReattempt ? exam.reattemptEndTime : exam.endTime)}
              </p>
            )}
          </div>
          <div className="text-3xl font-semibold tabular-nums text-indigo-600">{formatTime(secondsLeft)}</div>
        </div>
      </div>
      <div className="mx-auto grid max-w-7xl gap-0 bg-white lg:min-h-[calc(100vh-73px)] lg:grid-cols-[250px_1fr]">
        <aside className="border-b border-slate-200 p-5 lg:border-b-0 lg:border-r">
          {/* Question navigator shows answered/unanswered state and lets the student jump quickly. */}
          <p className="stat-label">Questions</p>
          <div className="mt-6 grid grid-cols-5 gap-2">
            {exam.questions.map((item, index) => (
              <button
                key={item.id}
                onClick={() => setCurrent(index)}
                className={`h-9 rounded-md p-0 text-sm ${
                  current === index
                    ? 'border-indigo-600 bg-indigo-600 text-white'
                    : answers[item.id]
                      ? 'border-emerald-300 bg-emerald-50 text-emerald-700'
                      : 'border-slate-200 bg-slate-50 text-slate-500'
                }`}
              >
                {index + 1}
              </button>
            ))}
          </div>
          <div className="mt-7 space-y-3 border-t border-slate-200 pt-5 text-sm text-slate-600">
            <div className="flex items-center gap-2"><span className="h-2 w-2 rounded-sm bg-emerald-500" />Answered</div>
            <div className="flex items-center gap-2"><span className="h-2 w-2 rounded-sm bg-slate-200" />Unanswered</div>
          </div>
          <button onClick={() => setConfirmOpen(true)} className="btn-danger mt-7 w-full">
            Submit Exam
          </button>
        </aside>

        <section className="p-5 md:p-8">
          {error && <div className="mb-4 rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}
          <div className="flex items-center justify-between gap-3">
            <p className="text-lg font-semibold">Question {current + 1} of {exam.questions.length}</p>
            <p className="badge badge-amber">{question.marks} marks</p>
          </div>
          <h3 className="mt-7 text-lg font-semibold">{question.questionText}</h3>
          <div className="mt-6 space-y-3">
            {[
              ['A', question.optionA],
              ['B', question.optionB],
              ['C', question.optionC],
              ['D', question.optionD],
            ].map(([key, value]) => (
              <label key={key} className={`answer-option ${answers[question.id] === key ? 'answer-option-active' : ''}`}>
                <input
                  type="radio"
                  name={`question-${question.id}`}
                  checked={answers[question.id] === key}
                  onChange={() => selectAnswer(question.id, key)}
                  className="sr-only"
                />
                <span className={`grid h-7 w-7 place-items-center rounded-full text-sm font-semibold ${
                  answers[question.id] === key ? 'bg-indigo-600 text-white' : 'bg-slate-100 text-slate-600'
                }`}>{key}</span>
                <span>{value}</span>
              </label>
            ))}
          </div>
          <div className="mt-6 flex items-center justify-between">
            <button disabled={current === 0} onClick={() => setCurrent((value) => value - 1)} className="btn-secondary">
              Previous
            </button>
            <button
              disabled={current === exam.questions.length - 1}
              onClick={() => setCurrent((value) => value + 1)}
              className="btn-secondary"
            >
              Next
            </button>
          </div>
        </section>
      </div>

      {confirmOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-lg bg-white p-6 shadow-lg">
            <h3 className="text-lg font-semibold">Submit exam?</h3>
            <p className="mt-2 text-sm text-slate-600">You have answered {Object.keys(answers).length} of {exam.questions.length} questions.</p>
            <div className="mt-5 flex justify-end gap-3">
              <button onClick={() => setConfirmOpen(false)} className="btn-secondary">
                Cancel
              </button>
              <button onClick={submit} className="btn-danger">
                Submit
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );

  return (
    <ProctoringSupervisor attemptId={attemptId} settings={exam.settings} released={proctoringReleased}>
      {room}
    </ProctoringSupervisor>
  );
}
