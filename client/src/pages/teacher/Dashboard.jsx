import { useEffect, useState } from 'react';
import { getTeacherDashboard } from '../../services/teacherService';
import ChangePasswordPanel from '../../components/ChangePasswordPanel';

export default function Dashboard() {
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    getTeacherDashboard()
      .then((data) => setDashboard(data.dashboard))
      .catch((err) => setError(err.message));
  }, []);

  const stats = [
    { label: 'Total Exams', value: dashboard?.totalExams ?? 0 },
    { label: 'Students Tested', value: dashboard?.totalStudentsTested ?? 0 },
    { label: 'Average Score', value: Number(dashboard?.avgScore ?? 0).toFixed(1) },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h2 className="page-title">Dashboard overview</h2>
        <p className="page-subtitle">Track exam activity and student performance.</p>
      </div>
      {error && <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>}
      <div className="grid gap-4 md:grid-cols-3">
        {stats.map((stat) => (
          <div key={stat.label} className="stat-card">
            <p className="stat-label">{stat.label}</p>
            <p className="stat-value">{stat.value}</p>
          </div>
        ))}
      </div>
      <section className="card-pad">
        <h3 className="text-lg font-semibold">Top Students</h3>
        <div className="mt-4 divide-y divide-slate-100">
          {(dashboard?.topStudents || []).length === 0 && (
            <p className="text-sm text-slate-600">No student results yet.</p>
          )}
          {(dashboard?.topStudents || []).map((student) => (
            <div key={student.name} className="flex items-center justify-between py-3">
              <span>{student.name}</span>
              <span className="font-semibold">{Number(student.score).toFixed(1)}</span>
            </div>
          ))}
        </div>
      </section>
      <ChangePasswordPanel />
    </div>
  );
}
