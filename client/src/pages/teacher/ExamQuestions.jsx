import { useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import useDebouncedValue from '../../hooks/useDebouncedValue';
import {
  addTeacherQuestion,
  getTeacherExam,
  importBankQuestion,
  listQuestionBank,
  saveQuestionToBank,
} from '../../services/teacherService';

const emptyQuestion = {
  question_text: '',
  option_a: '',
  option_b: '',
  option_c: '',
  option_d: '',
  correct_option: 'A',
  marks: 1,
};

function normalize(question) {
  return {
    ...emptyQuestion,
    question_text: question.question_text || question.questionText || '',
    option_a: question.option_a || question.optionA || '',
    option_b: question.option_b || question.optionB || '',
    option_c: question.option_c || question.optionC || '',
    option_d: question.option_d || question.optionD || '',
    correct_option: question.correct_option || question.correctOption || 'A',
    marks: question.marks || 1,
  };
}

export default function ExamQuestions() {
  const { examId } = useParams();
  const [searchParams] = useSearchParams();
  const [exam, setExam] = useState(null);
  const [bank, setBank] = useState([]);
  const [selected, setSelected] = useState([]);
  const [query, setQuery] = useState('');
  const debouncedQuery = useDebouncedValue(query, 300);
  const [showImport, setShowImport] = useState(false);
  const [form, setForm] = useState(emptyQuestion);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadExam = () => {
    getTeacherExam(examId)
      .then((data) => setExam(data.exam))
      .catch((err) => setError(err.message));
  };

  const loadBank = () => {
    listQuestionBank()
      .then((data) => setBank(data.questions || []))
      .catch((err) => setError(err.message));
  };

  useEffect(() => {
    loadExam();
    loadBank();
  }, [examId]);

  useEffect(() => {
    if (searchParams.get('import') === '1') {
      setShowImport(true);
    }
  }, [searchParams]);

  const filteredBank = useMemo(() => {
    const needle = debouncedQuery.trim().toLowerCase();
    if (!needle) return bank;
    return bank.filter((question) =>
      `${question.questionText} ${question.subjectTag || ''}`.toLowerCase().includes(needle)
    );
  }, [bank, debouncedQuery]);

  const update = (field, value) => setForm((current) => ({ ...current, [field]: value }));

  const add = async (event) => {
    event.preventDefault();
    setError('');
    setMessage('');
    try {
      await addTeacherQuestion(examId, form);
      setForm(emptyQuestion);
      setMessage('Question added.');
      loadExam();
    } catch (err) {
      setError(err.message);
    }
  };

  const saveToBank = async (questionId) => {
    setError('');
    setMessage('');
    try {
      await saveQuestionToBank(questionId);
      setMessage('Question saved to bank.');
      loadBank();
    } catch (err) {
      setError(err.message);
    }
  };

  const toggleSelected = (questionId) => {
    setSelected((current) =>
      current.includes(questionId) ? current.filter((id) => id !== questionId) : [...current, questionId]
    );
  };

  const importSelected = async () => {
    setError('');
    setMessage('');
    try {
      await Promise.all(selected.map((questionId) => importBankQuestion(questionId, examId)));
      setSelected([]);
      setShowImport(false);
      setMessage('Selected questions imported.');
      loadExam();
    } catch (err) {
      setError(err.message);
    }
  };

  if (!exam) {
    return <div className="card-pad">Loading questions...</div>;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="text-sm text-slate-600">
            <Link to="/teacher/exams" className="text-indigo-700 hover:text-indigo-900">Exams</Link>
            <span className="mx-2">/</span>
            <span>{exam.title}</span>
            <span className="mx-2">/</span>
            <span>Questions</span>
          </div>
          <h2 className="mt-2 page-title">Exam Questions</h2>
        </div>
        <button onClick={() => setShowImport(true)} className="btn-primary">Import from Bank</button>
      </div>

      {message && <div className="rounded-md bg-emerald-50 px-4 py-3 text-emerald-700">{message}</div>}
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}
      {exam.shuffleQuestions && (
        <div className="rounded-md border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-800">
          <span className="font-semibold">Info</span> Shuffle is ON. Students will see questions in a random order. The order shown here is the default order only.
        </div>
      )}

      <section className="card-pad">
        <h3 className="text-lg font-semibold">Add Question</h3>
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
          <div className="md:col-span-2">
            <button className="btn-primary">Add Question</button>
          </div>
        </form>
      </section>

      <section className="card-pad">
        <h3 className="text-lg font-semibold">Current Questions</h3>
        <div className="mt-4 divide-y divide-slate-100">
          {(exam.questions || []).map((question, index) => {
            const normalized = normalize(question);
            return (
              <div key={question.id} className="py-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="font-medium">{index + 1}. {normalized.question_text}</p>
                    <p className="mt-1 text-sm text-slate-600">
                      A. {normalized.option_a} | B. {normalized.option_b} | C. {normalized.option_c || '-'} | D. {normalized.option_d || '-'}
                    </p>
                    <p className="mt-1 text-sm text-slate-600">Correct: {normalized.correct_option} | Marks: {normalized.marks}</p>
                  </div>
                  <button onClick={() => saveToBank(question.id)} className="btn-secondary">Save to Bank</button>
                </div>
              </div>
            );
          })}
          {(exam.questions || []).length === 0 && <p className="py-6 text-center text-slate-600">No questions yet.</p>}
        </div>
      </section>

      {showImport && (
        <div className="fixed inset-0 z-20 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="max-h-[85vh] w-full max-w-3xl overflow-y-auto rounded-lg bg-white p-5 shadow-xl">
            <div className="flex items-center justify-between gap-3">
              <h3 className="text-lg font-semibold">Import from Bank</h3>
              <button onClick={() => setShowImport(false)} className="btn-secondary">Close</button>
            </div>
            <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search bank questions" className="mt-4 w-full" />
            <div className="mt-4 divide-y divide-slate-100">
              {filteredBank.map((question) => (
                <label key={question.id} className="flex cursor-pointer items-start gap-3 py-3">
                  <input type="checkbox" checked={selected.includes(question.id)} onChange={() => toggleSelected(question.id)} className="mt-1 h-4 w-4" />
                  <span>
                    <span className="block font-medium">{question.questionText}</span>
                    <span className="block text-sm text-slate-600">Correct: {question.correctOption} | Marks: {question.marks} {question.subjectTag ? `| ${question.subjectTag}` : ''}</span>
                  </span>
                </label>
              ))}
              {filteredBank.length === 0 && <p className="py-6 text-center text-slate-600">No matching bank questions.</p>}
            </div>
            <div className="mt-5 flex justify-end gap-3">
              <button onClick={() => setShowImport(false)} className="btn-secondary">Cancel</button>
              <button onClick={importSelected} disabled={selected.length === 0} className="btn-primary">Import Selected</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
