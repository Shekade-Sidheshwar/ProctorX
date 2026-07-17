import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { listTeacherExams, publishTeacherExam, updateTeacherExamMarks, updateTeacherExamSettings } from '../../services/teacherService';

function formatDate(value) {
  if (!value || value === 'null') return 'Not set';
  return new Date(value).toLocaleString();
}

function exportUrl(examId, format) {
  return `/export/results?examId=${encodeURIComponent(examId)}&format=${format}`;
}

function hasEnded(exam) {
  return exam.endTime && exam.endTime !== 'null' && new Date(exam.endTime).getTime() < Date.now();
}

export default function ExamList() {
  const [exams, setExams] = useState([]);
  const [error, setError] = useState('');
  const [subjectFilter, setSubjectFilter] = useState('');
  const [editingMarks, setEditingMarks] = useState(null);
  const [markForm, setMarkForm] = useState({ total_marks: 0, pass_marks: 0 });

  const loadExams = () => {
    listTeacherExams()
      .then((data) => setExams(data.exams || []))
      .catch((err) => setError(err.message));
  };

  useEffect(loadExams, []);

  const subjects = Array.from(new Set(exams.map((exam) => exam.subjectName).filter(Boolean))).sort();
  const filteredExams = subjectFilter
    ? exams.filter((exam) => exam.subjectName === subjectFilter)
    : exams;

  const publish = async (examId) => {
    setError('');
    try {
      await publishTeacherExam(examId);
      loadExams();
    } catch (err) {
      setError(err.message);
    }
  };

  const startEditMarks = (exam) => {
    setEditingMarks(exam.id);
    setMarkForm({
      total_marks: Number(exam.totalMarks || 0),
      pass_marks: Number(exam.passMarks || 0),
    });
  };

  const saveMarks = async (examId) => {
    setError('');
    try {
      await updateTeacherExamMarks(examId, markForm);
      setEditingMarks(null);
      loadExams();
    } catch (err) {
      setError(err.message);
    }
  };

  const toggleShuffle = async (exam) => {
    setError('');
    try {
      await updateTeacherExamSettings(exam.id, { shuffleQuestions: !exam.shuffleQuestions });
      loadExams();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="page-title">My exams</h2>
          <p className="page-subtitle">Manage exams, publishing, questions, and results.</p>
        </div>
        <Link to="/teacher/exams/create" className="btn-secondary">
          + Create exam
        </Link>
      </div>
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}
      <div className="grid gap-4 md:grid-cols-3">
        <div className="stat-card">
          <div className="stat-label">Total exams</div>
          <div className="stat-value">{filteredExams.length}</div>
        </div>
        <div className="stat-card">
          <div className="stat-label">Published</div>
          <div className="stat-value">{filteredExams.filter((exam) => exam.published).length}</div>
        </div>
        <div className="stat-card">
          <div className="stat-label">Drafts</div>
          <div className="stat-value">{filteredExams.filter((exam) => !exam.published).length}</div>
        </div>
      </div>
      <div className="card overflow-x-auto">
        <div className="flex items-center justify-between border-b border-slate-200 p-4">
          <h3 className="font-semibold">All exams</h3>
          <div className="flex gap-2">
            <select value={subjectFilter} onChange={(e) => setSubjectFilter(e.target.value)} className="bg-white">
              <option value="">All subjects</option>
              {subjects.map((subject) => (
                <option key={subject} value={subject}>{subject}</option>
              ))}
            </select>
            <button className="btn-secondary">Export CSV</button>
          </div>
        </div>
        <table className="data-table">
          <thead>
            <tr>
              <th>Title</th>
              <th>Subject</th>
              <th>Window</th>
              <th>Marks</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {filteredExams.map((exam) => (
              <tr key={exam.id}>
                <td className="font-semibold">
                  <span className="inline-flex items-center gap-2">
                    {exam.title}
                    {exam.shuffleQuestions && (
                      <span title="Question shuffling is enabled" className="text-sm font-semibold text-slate-400">⇄</span>
                    )}
                  </span>
                </td>
                <td>{exam.subjectName || 'Unassigned'}</td>
                <td className="text-slate-600">
                  {formatDate(exam.startTime)}<br />
                  {formatDate(exam.endTime)}
                </td>
                <td>
                  {editingMarks === exam.id ? (
                    <div className="flex flex-wrap items-center gap-2">
                      <input
                        type="number"
                        min="0"
                        value={markForm.total_marks}
                        onChange={(event) => setMarkForm((current) => ({ ...current, total_marks: Number(event.target.value) }))}
                        className="w-20"
                        aria-label="Total marks"
                      />
                      <span className="text-slate-400">/</span>
                      <input
                        type="number"
                        min="0"
                        value={markForm.pass_marks}
                        onChange={(event) => setMarkForm((current) => ({ ...current, pass_marks: Number(event.target.value) }))}
                        className="w-20"
                        aria-label="Pass marks"
                      />
                      <button onClick={() => saveMarks(exam.id)} className="btn-secondary px-3 py-2">Save</button>
                      <button onClick={() => setEditingMarks(null)} className="btn-secondary px-3 py-2">Cancel</button>
                    </div>
                  ) : (
                    <div className="flex flex-wrap items-center gap-2">
                      <span>{exam.totalMarks}</span>
                      <span className="text-xs text-slate-500">Pass {exam.passMarks}</span>
                      {!exam.published && (
                        <button onClick={() => startEditMarks(exam)} className="font-medium text-indigo-700 hover:text-indigo-900">
                          Edit
                        </button>
                      )}
                      <button
                        type="button"
                        role="switch"
                        aria-checked={Boolean(exam.shuffleQuestions)}
                        title="Changes apply to new attempts only."
                        onClick={() => toggleShuffle(exam)}
                        className={`relative ml-1 h-6 w-11 rounded-full transition ${exam.shuffleQuestions ? 'bg-emerald-500' : 'bg-slate-300'}`}
                      >
                        <span className={`absolute top-1 h-4 w-4 rounded-full bg-white shadow-sm transition ${exam.shuffleQuestions ? 'left-6' : 'left-1'}`} />
                      </button>
                    </div>
                  )}
                </td>
                <td>
                  <span className={`badge ${exam.published ? 'badge-green' : 'badge-amber'}`}>
                    {exam.published ? 'Published' : 'Draft'}
                  </span>
                </td>
                <td>
                  <div className="flex flex-wrap items-center gap-3">
                  {!exam.published && (
                    <button onClick={() => publish(exam.id)} className="btn-primary px-3 py-2">
                      Publish
                    </button>
                  )}
                  <Link to={`/teacher/exams/${exam.id}/results`} className="font-medium text-indigo-700 hover:text-indigo-900">
                    Results
                  </Link>
                  <Link to={`/teacher/exams/${exam.id}/questions`} className="font-medium text-slate-700 hover:text-slate-950">
                    Questions
                  </Link>
                  {exam.published && (
                    <Link to={`/teacher/exams/${exam.id}/analytics`} className="font-medium text-indigo-700 hover:text-indigo-900">
                      Analytics
                    </Link>
                  )}
                  {exam.published && hasEnded(exam) && (
                    <Link
                      to={`/teacher/exams/${exam.id}/missed-students`}
                      state={{ exam }}
                      className="font-medium text-amber-700 hover:text-amber-900"
                    >
                      Missed Students
                      {Number(exam.missedCount || 0) > 0 && (
                        <span className="badge badge-amber ml-2">{exam.missedCount} missed</span>
                      )}
                    </Link>
                  )}
                  <select
                    defaultValue=""
                    onChange={(event) => {
                      if (event.target.value) {
                        window.location.href = exportUrl(exam.id, event.target.value);
                        event.target.value = '';
                      }
                    }}
                    className="bg-white"
                    title="Export results"
                  >
                    <option value="" disabled>Export</option>
                    <option value="csv">CSV</option>
                    <option value="pdf">PDF</option>
                  </select>
                  </div>
                </td>
              </tr>
            ))}
            {filteredExams.length === 0 && (
              <tr>
                <td colSpan="6" className="px-4 py-8 text-center text-slate-600">
                  No exams created yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
