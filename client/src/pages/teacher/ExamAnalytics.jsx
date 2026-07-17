import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getExamAnalytics } from '../../services/teacherService';

function number(value, digits = 1) {
  return Number(value || 0).toFixed(digits);
}

function destroy(chartRef) {
  if (chartRef.current) {
    chartRef.current.destroy();
    chartRef.current = null;
  }
}

export default function ExamAnalytics() {
  const { examId } = useParams();
  const [analytics, setAnalytics] = useState(null);
  const [error, setError] = useState('');
  const passFailCanvas = useRef(null);
  const scoreCanvas = useRef(null);
  const warningCanvas = useRef(null);
  const topStudentsCanvas = useRef(null);
  const scoreSummaryCanvas = useRef(null);
  const passFailChart = useRef(null);
  const scoreChart = useRef(null);
  const warningChart = useRef(null);
  const topStudentsChart = useRef(null);
  const scoreSummaryChart = useRef(null);

  useEffect(() => {
    getExamAnalytics(examId)
      .then((data) => setAnalytics(data.analytics))
      .catch((err) => setError(err.message));
  }, [examId]);

  useEffect(() => {
    if (!analytics || !window.Chart) return undefined;

    destroy(passFailChart);
    destroy(scoreChart);
    destroy(warningChart);
    destroy(topStudentsChart);
    destroy(scoreSummaryChart);

    passFailChart.current = new window.Chart(passFailCanvas.current, {
      type: 'doughnut',
      data: {
        labels: ['Pass', 'Fail'],
        datasets: [{ data: [analytics.passCount, analytics.failCount], backgroundColor: ['#10b981', '#ef4444'] }],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: { legend: { position: 'bottom' } },
        cutout: '68%',
      },
    });

    scoreChart.current = new window.Chart(scoreCanvas.current, {
      type: 'bar',
      data: {
        labels: (analytics.scoreDistribution || []).map((bucket) => bucket.label),
        datasets: [
          {
            label: 'Students',
            data: (analytics.scoreDistribution || []).map((bucket) => bucket.count),
            backgroundColor: '#4f46e5',
            borderRadius: 8,
          },
        ],
      },
      options: { responsive: true, maintainAspectRatio: false, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } },
    });

    warningChart.current = new window.Chart(warningCanvas.current, {
      type: 'bar',
      data: {
        labels: ['0', '1', '2', '3+'],
        datasets: [
          {
            label: 'Attempts',
            data: [
              analytics.warningStats?.zero || 0,
              analytics.warningStats?.one || 0,
              analytics.warningStats?.two || 0,
              analytics.warningStats?.threePlus || 0,
            ],
            backgroundColor: ['#cbd5e1', '#fbbf24', '#fb923c', '#ef4444'],
            borderRadius: 8,
          },
        ],
      },
      options: { responsive: true, maintainAspectRatio: false, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } },
    });

    scoreSummaryChart.current = new window.Chart(scoreSummaryCanvas.current, {
      type: 'bar',
      data: {
        labels: ['Lowest', 'Average', 'Highest'],
        datasets: [
          {
            label: 'Score',
            data: [analytics.lowestScore || 0, analytics.averageScore || 0, analytics.highestScore || 0],
            backgroundColor: ['#94a3b8', '#4f46e5', '#10b981'],
            borderRadius: 8,
          },
        ],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: { legend: { display: false } },
        scales: { y: { beginAtZero: true, suggestedMax: analytics.exam?.totalMarks || undefined } },
      },
    });

    topStudentsChart.current = new window.Chart(topStudentsCanvas.current, {
      type: 'bar',
      data: {
        labels: (analytics.topStudents || []).map((student) => student.name),
        datasets: [
          {
            label: 'Score',
            data: (analytics.topStudents || []).map((student) => student.score),
            backgroundColor: '#06b6d4',
            borderRadius: 8,
          },
        ],
      },
      options: {
        indexAxis: 'y',
        responsive: true,
        maintainAspectRatio: false,
        plugins: { legend: { display: false } },
        scales: { x: { beginAtZero: true, suggestedMax: analytics.exam?.totalMarks || undefined } },
      },
    });

    return () => {
      destroy(passFailChart);
      destroy(scoreChart);
      destroy(warningChart);
      destroy(topStudentsChart);
      destroy(scoreSummaryChart);
    };
  }, [analytics]);

  if (error) {
    return <div className="rounded-md bg-red-50 px-4 py-3 text-red-700">{error}</div>;
  }

  if (!analytics) {
    return <div className="card-pad">Loading analytics...</div>;
  }

  const exam = analytics.exam || {};
  const cards = [
    ['Total Attempts', analytics.totalAttempts],
    ['Pass Rate', `${number(analytics.passRate)}%`],
    ['Average Score', number(analytics.averageScore)],
    ['Top Score', number(analytics.highestScore)],
  ];

  return (
    <div className="space-y-6">
      <div>
        <div className="text-sm text-slate-600">
          <Link to="/teacher/exams" className="text-indigo-700 hover:text-indigo-900">Exams</Link>
          <span className="mx-2">/</span>
          <span>{exam.title}</span>
          <span className="mx-2">/</span>
          <span>Analytics</span>
        </div>
        <h2 className="mt-2 page-title">Teacher Analytics</h2>
        <p className="page-subtitle">
          {exam.subjectName ? `${exam.subjectName} | ` : ''}Graphical performance, warnings, and student ranking for this exam.
        </p>
      </div>

      <section className="grid gap-4 md:grid-cols-4">
        {cards.map(([label, value]) => (
          <div key={label} className="stat-card">
            <div className="stat-label">{label}</div>
            <div className="stat-value">{value}</div>
          </div>
        ))}
      </section>

      <section className="grid gap-6 lg:grid-cols-2">
        <div className="card-pad">
          <h3 className="text-lg font-semibold">Pass vs Fail</h3>
          <div className="mt-4 h-72">
            <canvas ref={passFailCanvas} />
          </div>
        </div>
        <div className="card-pad">
          <h3 className="text-lg font-semibold">Warning Distribution</h3>
          <div className="mt-4 h-72">
            <canvas ref={warningCanvas} />
          </div>
        </div>
      </section>

      <section className="grid gap-6 lg:grid-cols-[1.3fr_0.7fr]">
        <div className="card-pad">
          <h3 className="text-lg font-semibold">Score Distribution</h3>
          <div className="mt-4 h-80">
            <canvas ref={scoreCanvas} />
          </div>
        </div>
        <div className="card-pad">
          <h3 className="text-lg font-semibold">Score Range</h3>
          <div className="mt-4 h-80">
            <canvas ref={scoreSummaryCanvas} />
          </div>
        </div>
      </section>

      <section className="grid gap-6 lg:grid-cols-2">
        <div className="card-pad">
          <h3 className="text-lg font-semibold">Top Students Graph</h3>
          <div className="mt-4 h-80">
            <canvas ref={topStudentsCanvas} />
          </div>
        </div>
        <div className="card-pad">
        <h3 className="text-lg font-semibold">Top 5 Students</h3>
        <div className="mt-4 overflow-x-auto">
          <table className="data-table">
            <thead>
              <tr>
                <th className="py-2 pr-4">Name</th>
                <th className="py-2 pr-4">Email</th>
                <th className="py-2 pr-4">Score</th>
                <th className="py-2">Result</th>
              </tr>
            </thead>
            <tbody>
              {(analytics.topStudents || []).map((student) => (
                <tr key={`${student.email}-${student.score}`}>
                  <td className="font-medium">{student.name}</td>
                  <td>{student.email}</td>
                  <td>{number(student.score)}</td>
                  <td>
                    <span className={`badge ${student.passFail === 'Pass' ? 'badge-green' : 'badge-red'}`}>
                      {student.passFail}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {(analytics.topStudents || []).length === 0 && <p className="py-6 text-center text-slate-600">No completed attempts yet.</p>}
        </div>
        </div>
      </section>

      <section className="card-pad">
        <h3 className="text-lg font-semibold">Suspicious Attempts</h3>
        <div className="mt-4 divide-y divide-slate-100">
          {(analytics.suspiciousAttempts || []).map((attempt) => (
            <div key={attempt.attemptId} className="flex flex-wrap items-center justify-between gap-3 py-3">
              <div>
                <p className="font-medium">{attempt.studentName || attempt.name}</p>
                <p className="text-sm text-slate-600">{attempt.studentEmail || attempt.email} | Warnings: {attempt.warningCount}</p>
              </div>
              <Link to={`/teacher/proctor-logs?attemptId=${attempt.attemptId}`} className="font-medium text-amber-700 hover:text-amber-900">
                View Proctor Log
              </Link>
            </div>
          ))}
          {(analytics.suspiciousAttempts || []).length === 0 && <p className="py-4 text-sm text-slate-600">No suspicious attempts with 2+ warnings.</p>}
        </div>
      </section>
    </div>
  );
}
