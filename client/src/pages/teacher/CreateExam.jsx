import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { addTeacherQuestion, createTeacherExam, listSubjects, publishTeacherExam } from '../../services/teacherService';

const emptyQuestion = () => ({
  question_text: '',
  option_a: '',
  option_b: '',
  option_c: '',
  option_d: '',
  correct_option: 'A',
  marks: 1,
});

export default function CreateExam() {
  const navigate = useNavigate();
  const [step, setStep] = useState(1);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [subjects, setSubjects] = useState([]);
  const [subjectMode, setSubjectMode] = useState('');
  const [exam, setExam] = useState({
    title: '',
    description: '',
    subject_id: '',
    custom_subject_name: '',
    total_marks: 0,
    pass_marks: 0,
    shuffleQuestions: false,
    start_time: '',
    end_time: '',
  });
  const [questions, setQuestions] = useState([emptyQuestion()]);

  useEffect(() => {
    listSubjects()
      .then((data) => setSubjects(data.subjects || []))
      .catch((err) => setError(err.message));
  }, []);

  const updateExam = (field, value) => {
    setExam((current) => ({ ...current, [field]: value }));
  };

  const updateSubject = (value) => {
    setSubjectMode(value);
    if (value === 'OTHER') {
      setExam((current) => ({ ...current, subject_id: '', custom_subject_name: current.custom_subject_name }));
      return;
    }
    setExam((current) => ({ ...current, subject_id: value, custom_subject_name: '' }));
  };

  const subjectIsReady = () => {
    return subjectMode === 'OTHER' ? exam.custom_subject_name.trim() : Boolean(exam.subject_id);
  };

  const updateQuestion = (index, field, value) => {
    setQuestions((current) => current.map((question, i) => (i === index ? { ...question, [field]: value } : question)));
  };

  const removeQuestion = (index) => {
    setQuestions((current) => (current.length === 1 ? current : current.filter((_, i) => i !== index)));
  };

  const review = () => {
    const totalMarks = questions.reduce((sum, question) => sum + Number(question.marks || 0), 0);
    setExam((current) => ({ ...current, total_marks: totalMarks || current.total_marks }));
    setStep(3);
  };

  const createDraftAndImport = async () => {
    setSaving(true);
    setError('');
    try {
      const created = await createTeacherExam(exam);
      navigate(`/teacher/exams/${created.examId}/questions?import=1`);
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const saveAndPublish = async () => {
    setSaving(true);
    setError('');
    try {
      const created = await createTeacherExam(exam);
      await Promise.all(questions.map((question) => addTeacherQuestion(created.examId, question)));
      await publishTeacherExam(created.examId);
      navigate('/teacher/exams');
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h2 className="page-title">Create Exam</h2>
        <p className="page-subtitle">Step {step} of 3</p>
      </div>
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}

      {step === 1 && (
        <section className="card-pad">
          <div className="grid gap-4 md:grid-cols-2">
            <label className="md:col-span-2">
              <span className="block text-sm font-medium text-slate-700">Title</span>
              <input value={exam.title} onChange={(e) => updateExam('title', e.target.value)} className="mt-1 w-full" />
            </label>
            <label className="md:col-span-2">
              <span className="block text-sm font-medium text-slate-700">Description</span>
              <textarea
                value={exam.description}
                onChange={(e) => updateExam('description', e.target.value)}
                className="mt-1 min-h-24 w-full rounded-md border px-3 py-2 outline-none focus:ring-2 focus:ring-sky-500"
              />
            </label>
            <label>
              <span className="block text-sm font-medium text-slate-700">Subject</span>
              <select value={subjectMode} onChange={(e) => updateSubject(e.target.value)} className="mt-1 w-full">
                <option value="">Select subject</option>
                {subjects.map((subject) => (
                  <option key={subject.id} value={subject.id}>{subject.subjectName}</option>
                ))}
                <option value="OTHER">Other</option>
              </select>
            </label>
            {subjectMode === 'OTHER' && (
              <label>
                <span className="block text-sm font-medium text-slate-700">Custom subject name</span>
                <input
                  value={exam.custom_subject_name}
                  onChange={(e) => updateExam('custom_subject_name', e.target.value)}
                  className="mt-1 w-full"
                />
              </label>
            )}
            <label>
              <span className="block text-sm font-medium text-slate-700">Pass marks</span>
              <input type="number" value={exam.pass_marks} onChange={(e) => updateExam('pass_marks', Number(e.target.value))} className="mt-1 w-full" />
            </label>
            <div className="rounded-md border border-slate-200 bg-slate-50 p-4 md:col-span-2">
              <div className="flex items-center justify-between gap-4">
                <div>
                  <p className="text-sm font-medium text-slate-800">Shuffle Questions</p>
                  <p className="mt-1 text-sm text-slate-600">Each student sees questions in a different random order.</p>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={exam.shuffleQuestions}
                  onClick={() => updateExam('shuffleQuestions', !exam.shuffleQuestions)}
                  className={`relative h-7 w-12 shrink-0 rounded-full transition ${exam.shuffleQuestions ? 'bg-emerald-500' : 'bg-slate-300'}`}
                >
                  <span className={`absolute top-1 h-5 w-5 rounded-full bg-white shadow-sm transition ${exam.shuffleQuestions ? 'left-6' : 'left-1'}`} />
                </button>
              </div>
            </div>
            <label>
              <span className="block text-sm font-medium text-slate-700">Start time</span>
              <input type="datetime-local" value={exam.start_time} onChange={(e) => updateExam('start_time', e.target.value)} className="mt-1 w-full" />
            </label>
            <label>
              <span className="block text-sm font-medium text-slate-700">End time</span>
              <input type="datetime-local" value={exam.end_time} onChange={(e) => updateExam('end_time', e.target.value)} className="mt-1 w-full" />
            </label>
          </div>
          <div className="mt-5 flex flex-wrap justify-end gap-3">
            <button onClick={createDraftAndImport} disabled={saving || !exam.title.trim() || !subjectIsReady()} className="btn-secondary">
              {saving ? 'Creating...' : 'Create draft & import bank questions'}
            </button>
            <button onClick={() => setStep(2)} disabled={!exam.title.trim() || !subjectIsReady()} className="btn-primary">
              Continue
            </button>
          </div>
        </section>
      )}

      {step === 2 && (
        <section className="space-y-4">
          {questions.map((question, index) => (
            <div key={index} className="card-pad">
              <div className="mb-4 flex items-center justify-between">
                <h3 className="font-semibold">Question {index + 1}</h3>
                <button onClick={() => removeQuestion(index)} className="btn-danger">
                  Remove
                </button>
              </div>
              <div className="grid gap-4 md:grid-cols-2">
                <label className="md:col-span-2">
                  <span className="block text-sm font-medium text-slate-700">Question text</span>
                  <textarea
                    value={question.question_text}
                    onChange={(e) => updateQuestion(index, 'question_text', e.target.value)}
                    className="mt-1 min-h-20 w-full rounded-md border px-3 py-2 outline-none focus:ring-2 focus:ring-sky-500"
                  />
                </label>
                {['a', 'b', 'c', 'd'].map((option) => (
                  <label key={option}>
                    <span className="block text-sm font-medium text-slate-700">Option {option.toUpperCase()}</span>
                    <input
                      value={question[`option_${option}`]}
                      onChange={(e) => updateQuestion(index, `option_${option}`, e.target.value)}
                      className="mt-1 w-full"
                    />
                  </label>
                ))}
                <label>
                  <span className="block text-sm font-medium text-slate-700">Correct option</span>
                  <select value={question.correct_option} onChange={(e) => updateQuestion(index, 'correct_option', e.target.value)} className="mt-1 w-full">
                    <option value="A">A</option>
                    <option value="B">B</option>
                    <option value="C">C</option>
                    <option value="D">D</option>
                  </select>
                </label>
                <label>
                  <span className="block text-sm font-medium text-slate-700">Marks</span>
                  <input type="number" value={question.marks} onChange={(e) => updateQuestion(index, 'marks', Number(e.target.value))} className="mt-1 w-full" />
                </label>
              </div>
            </div>
          ))}
          <div className="flex flex-wrap items-center justify-between gap-3">
            <button onClick={() => setQuestions((current) => [...current, emptyQuestion()])} className="btn-secondary">
              Add question
            </button>
            <div className="space-x-3">
              <button onClick={() => setStep(1)} className="btn-secondary">
                Back
              </button>
              <button onClick={review} className="btn-primary">
                Review
              </button>
            </div>
          </div>
        </section>
      )}

      {step === 3 && (
        <section className="card-pad">
          <h3 className="text-lg font-semibold">{exam.title}</h3>
          <p className="mt-1 text-sm text-slate-600">{exam.description}</p>
          <p className="mt-2 text-sm font-medium text-slate-700">
            Subject: {subjectMode === 'OTHER'
              ? exam.custom_subject_name
              : subjects.find((subject) => String(subject.id) === String(exam.subject_id))?.subjectName}
          </p>
          <div className="mt-4 grid gap-3 text-sm md:grid-cols-4">
            <span>Total: {exam.total_marks}</span>
            <span>Pass: {exam.pass_marks}</span>
            <span>Shuffle: {exam.shuffleQuestions ? 'On' : 'Off'}</span>
            <span>Questions: {questions.length}</span>
          </div>
          <div className="mt-5 divide-y divide-slate-100">
            {questions.map((question, index) => (
              <div key={index} className="py-3">
                <p className="font-medium">{index + 1}. {question.question_text}</p>
                <p className="text-sm text-slate-600">Correct: {question.correct_option} | Marks: {question.marks}</p>
              </div>
            ))}
          </div>
          <div className="mt-5 flex justify-end gap-3">
            <button onClick={() => setStep(2)} className="btn-secondary">
              Back
            </button>
            <button onClick={saveAndPublish} disabled={saving} className="btn-primary">
              {saving ? 'Publishing...' : 'Publish exam'}
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
