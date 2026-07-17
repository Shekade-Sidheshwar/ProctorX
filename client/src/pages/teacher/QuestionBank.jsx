import { useEffect, useState } from 'react';
import {
  addQuestionToBank,
  deleteBankQuestion,
  importBankQuestion,
  listQuestionBank,
  listTeacherExams,
} from '../../services/teacherService';

const emptyQuestion = {
  question_text: '',
  option_a: '',
  option_b: '',
  option_c: '',
  option_d: '',
  correct_option: 'A',
  marks: 1,
  subject_tag: '',
};

export default function QuestionBank() {
  const [questions, setQuestions] = useState([]);
  const [exams, setExams] = useState([]);
  const [selectedExamId, setSelectedExamId] = useState('');
  const [selectedQuestions, setSelectedQuestions] = useState([]);
  const [importing, setImporting] = useState(false);
  const [form, setForm] = useState(emptyQuestion);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const load = () => {
    Promise.all([listQuestionBank(), listTeacherExams()])
      .then(([bankData, examData]) => {
        setQuestions(bankData.questions || []);
        const nextExams = examData.exams || [];
        setExams(nextExams);
        setSelectedExamId((current) => current || String(nextExams[0]?.id || ''));
      })
      .catch((err) => setError(err.message));
  };

  useEffect(load, []);

  const update = (field, value) => setForm((current) => ({ ...current, [field]: value }));

  const add = async (event) => {
    event.preventDefault();
    setError('');
    setMessage('');
    try {
      await addQuestionToBank(form);
      setForm(emptyQuestion);
      setMessage('Question added to bank.');
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const remove = async (questionId) => {
    if (!window.confirm('Delete this bank question?')) return;
    setError('');
    setMessage('');
    try {
      await deleteBankQuestion(questionId);
      setMessage('Question deleted.');
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const toggleSelected = (questionId) => {
    setSelectedQuestions((current) =>
      current.includes(questionId) ? current.filter((id) => id !== questionId) : [...current, questionId]
    );
  };

  const importToExam = async (questionIds) => {
    if (!selectedExamId) {
      setError('Select an exam first.');
      return;
    }
    setImporting(true);
    setError('');
    setMessage('');
    try {
      await Promise.all(questionIds.map((questionId) => importBankQuestion(questionId, Number(selectedExamId))));
      setSelectedQuestions([]);
      const exam = exams.find((item) => String(item.id) === String(selectedExamId));
      setMessage(`Question${questionIds.length === 1 ? '' : 's'} added to ${exam?.title || 'exam'}.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setImporting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="page-title">Question Bank</h2>
        <p className="page-subtitle">Create reusable questions and import them into exams.</p>
      </div>
      {message && <div className="rounded-md bg-emerald-50 px-4 py-3 text-emerald-700">{message}</div>}
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}

      <section className="card-pad">
        <h3 className="text-lg font-semibold">Add to Bank</h3>
        <form onSubmit={add} className="mt-4 grid gap-4 md:grid-cols-2">
          <label className="md:col-span-2">
            <span className="block text-sm font-medium text-slate-700">Question text</span>
            <textarea value={form.question_text} onChange={(e) => update('question_text', e.target.value)} className="mt-1 min-h-20 w-full rounded-md border px-3 py-2 outline-none focus:ring-2 focus:ring-sky-500" required />
          </label>
          {['a', 'b', 'c', 'd'].map((option) => (
            <label key={option}>
              <span className="block text-sm font-medium text-slate-700">Option {option.toUpperCase()}</span>
              <input value={form[`option_${option}`]} onChange={(e) => update(`option_${option}`, e.target.value)} className="mt-1 w-full" required={option === 'a' || option === 'b'} />
            </label>
          ))}
          <label>
            <span className="block text-sm font-medium text-slate-700">Correct option</span>
            <select value={form.correct_option} onChange={(e) => update('correct_option', e.target.value)} className="mt-1 w-full">
              <option value="A">A</option>
              <option value="B">B</option>
              <option value="C">C</option>
              <option value="D">D</option>
            </select>
          </label>
          <label>
            <span className="block text-sm font-medium text-slate-700">Marks</span>
            <input type="number" min="1" value={form.marks} onChange={(e) => update('marks', Number(e.target.value))} className="mt-1 w-full" />
          </label>
          <label className="md:col-span-2">
            <span className="block text-sm font-medium text-slate-700">Subject tag</span>
            <input value={form.subject_tag} onChange={(e) => update('subject_tag', e.target.value)} className="mt-1 w-full" />
          </label>
          <div className="md:col-span-2">
            <button className="btn-primary">Add Question</button>
          </div>
        </form>
      </section>

      <section className="card-pad">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-lg font-semibold">Bank Questions</h3>
            <p className="mt-1 text-sm text-slate-500">Select reusable questions and add them directly to an exam.</p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <select value={selectedExamId} onChange={(e) => setSelectedExamId(e.target.value)} className="min-w-56">
              <option value="">Select exam</option>
              {exams.map((exam) => (
                <option key={exam.id} value={exam.id}>{exam.title}</option>
              ))}
            </select>
            <button
              onClick={() => importToExam(selectedQuestions)}
              disabled={importing || selectedQuestions.length === 0}
              className="btn-primary"
            >
              {importing ? 'Adding...' : `Add selected (${selectedQuestions.length})`}
            </button>
          </div>
        </div>
        <div className="mt-4 divide-y divide-slate-100">
          {questions.map((question) => (
            <div key={question.id} className="py-4">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="flex items-start gap-3">
                  <input
                    type="checkbox"
                    checked={selectedQuestions.includes(question.id)}
                    onChange={() => toggleSelected(question.id)}
                    className="mt-1 h-4 w-4 accent-indigo-600"
                  />
                  <div>
                  <p className="font-medium">{question.questionText}</p>
                  <p className="mt-1 text-sm text-slate-600">
                    A. {question.optionA} | B. {question.optionB} | C. {question.optionC || '-'} | D. {question.optionD || '-'}
                  </p>
                  <p className="mt-1 text-sm text-slate-600">Correct: {question.correctOption} | Marks: {question.marks} {question.subjectTag ? `| ${question.subjectTag}` : ''}</p>
                  </div>
                </div>
                <div className="flex flex-wrap gap-2">
                  <button onClick={() => importToExam([question.id])} disabled={importing || !selectedExamId} className="btn-secondary">
                    Add to exam
                  </button>
                  <button onClick={() => remove(question.id)} className="btn-danger">Delete</button>
                </div>
              </div>
            </div>
          ))}
          {questions.length === 0 && <p className="py-6 text-center text-slate-600">No bank questions yet.</p>}
        </div>
      </section>
    </div>
  );
}
