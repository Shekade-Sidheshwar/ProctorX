import { useEffect, useMemo, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../components/ThemeProvider';
import Avatar from '../components/ui/Avatar';
import ChangePasswordPanel from '../components/ChangePasswordPanel';
import {
  getAdminDashboard,
  getAdminSettings,
  saveAdminSettings,
  testAdminEmail,
  getEmailLogs,
  clearEmailLogs,
  getAdminCertificates,
  verifyAdminCertificate,
  getAdminUsers,
  getAdminExams,
  getAdminSubjects,
  saveAdminSubject,
  updateAdminUser,
} from '../services/adminService';

const booleanSettings = [
  { key: 'result_email_enabled', label: 'Result emails' },
  { key: 'certificate_enabled', label: 'Certificates' },
  { key: 'certificate_email_enabled', label: 'Certificate emails' },
  { key: 'result_visible', label: 'Student result visibility' },
  { key: 'camera_enabled', label: 'Camera proctoring' },
  { key: 'auto_submit_enabled', label: 'Auto-submit on warnings' },
];

export default function AdminDashboard() {
  // Admin dashboard state is grouped by feature: summary cards, settings, users,
  // exams, certificates, subjects, and logs. This makes each dashboard section
  // update independently after an admin action.
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [dashboard, setDashboard] = useState({});
  const [settings, setSettings] = useState({});
  const [logs, setLogs] = useState([]);
  const [certificates, setCertificates] = useState([]);
  const [users, setUsers] = useState([]);
  const [exams, setExams] = useState([]);
  const [subjects, setSubjects] = useState([]);
  const [subjectForm, setSubjectForm] = useState({ subjectName: '' });
  const [editingSubjectId, setEditingSubjectId] = useState(null);
  const [examSubjectFilter, setExamSubjectFilter] = useState('');
  const [examSearch, setExamSearch] = useState('');
  const [userSearch, setUserSearch] = useState('');
  const [userRoleFilter, setUserRoleFilter] = useState('ALL');
  const [certificateSearch, setCertificateSearch] = useState('');
  const [verifyId, setVerifyId] = useState('');
  const [verification, setVerification] = useState(null);
  const [saving, setSaving] = useState(false);
  const [testingEmail, setTestingEmail] = useState(false);
  const [message, setMessage] = useState('');
  const [toast, setToast] = useState(null);

  const settingList = useMemo(
    () => Object.entries(settings).map(([key, value]) => ({ key, value: String(value) })),
    [settings]
  );

  useEffect(() => {
    // Load all admin dashboard data together when the page opens so the admin
    // can manage the system from one screen.
    Promise.all([
      getAdminDashboard(),
      getAdminSettings(),
      getEmailLogs(),
      getAdminCertificates(),
      getAdminUsers(),
      getAdminExams(),
      getAdminSubjects(),
    ])
      .then(([dashboardData, settingsData, logsData, certificatesData, usersData, examsData, subjectsData]) => {
        setDashboard(dashboardData.dashboard || {});
        setSettings(
          (settingsData.settings || []).reduce((next, item) => {
            next[item.key] = item.value;
            return next;
          }, {})
        );
        setLogs(logsData.logs || []);
        setCertificates(certificatesData.certificates || []);
        setUsers(usersData.users || []);
        setExams(examsData.exams || []);
        setSubjects(subjectsData.subjects || []);
      })
      .catch((error) => setMessage(error.message));
  }, []);

  const updateSetting = (key, value) => {
    setSettings((current) => ({ ...current, [key]: value }));
  };

  const saveSettings = async () => {
    setSaving(true);
    setMessage('');
    try {
      const data = await saveAdminSettings(settingList);
      setSettings(
        (data.settings || []).reduce((next, item) => {
          next[item.key] = item.value;
          return next;
        }, {})
      );
      setMessage('Settings saved.');
    } catch (error) {
      setMessage(error.message);
    } finally {
      setSaving(false);
    }
  };

  const sendTestEmail = async () => {
    setTestingEmail(true);
    try {
      const data = await testAdminEmail();
      if (data.success) {
        showToast('success', `Test email sent to ${data.adminEmail || 'your admin email'}`);
        getEmailLogs().then((logsData) => setLogs(logsData.logs || [])).catch(() => {});
      } else {
        showToast('error', `Failed: ${data.message || 'Unable to send test email.'}`);
      }
    } catch (error) {
      showToast('error', `Failed: ${error.message}`);
    } finally {
      setTestingEmail(false);
    }
  };

  const showToast = (type, text) => {
    setToast({ type, text });
    window.setTimeout(() => setToast(null), 3500);
  };

  const patchUser = (id, patch) => {
    setUsers((current) => current.map((account) => (account.id === id ? { ...account, ...patch } : account)));
  };

  const runUserAction = async (payload, onSuccess) => {
    // Shared helper for activate/deactivate, role change, and delete actions.
    // It calls the backend and then updates the UI only after success.
    try {
      const data = await updateAdminUser(payload);
      onSuccess?.(data);
      showToast('success', data.message || 'User updated.');
    } catch (error) {
      showToast('error', error.message);
    }
  };

  const toggleActive = (account) => {
    const nextActive = !account.active;
    runUserAction(
      { id: account.id, action: nextActive ? 'activate' : 'deactivate' },
      () => patchUser(account.id, { active: nextActive })
    );
  };

  const statusLabel = (account) => {
    if (account.active) {
      return 'Active';
    }
    return account.role === 'TEACHER' ? 'Pending approval' : 'Inactive';
  };

  const changeRole = (account) => {
    runUserAction({ id: account.id, action: 'changeRole', newRole: account.role });
  };

  const deleteUser = (account) => {
    // Admin delete removes the user from the UI after the backend deletes the
    // account and any related exam attempt data.
    const activeAttemptText = account.hasActiveAttempts
      ? ' Any in-progress exam attempt for this user will also be removed.'
      : '';
    if (!window.confirm(`Delete ${account.name}? This cannot be undone.${activeAttemptText}`)) {
      return;
    }
    runUserAction(
      { id: account.id, action: 'delete' },
      () => setUsers((current) => current.filter((item) => item.id !== account.id))
    );
  };

  const removeEmailLog = async (id) => {
    try {
      const data = await clearEmailLogs(id);
      setLogs(data.logs || []);
      showToast('success', data.message || 'Email log removed.');
    } catch (error) {
      showToast('error', error.message);
    }
  };

  const removeAllEmailLogs = async () => {
    if (!window.confirm('Remove all email logs?')) {
      return;
    }
    try {
      const data = await clearEmailLogs();
      setLogs(data.logs || []);
      setDashboard((current) => ({ ...current, failedEmails: 0 }));
      showToast('success', data.message || 'Email logs removed.');
    } catch (error) {
      showToast('error', error.message);
    }
  };

  const verifyCertificate = async (event) => {
    event.preventDefault();
    setVerification(null);
    try {
      const data = await verifyAdminCertificate(verifyId.trim());
      setVerification({ type: 'success', certificate: data.certificate });
    } catch (error) {
      setVerification({ type: 'error', message: error.message });
    }
  };

  const resetSubjectForm = () => {
    setSubjectForm({ subjectName: '' });
    setEditingSubjectId(null);
  };

  const submitSubject = async (event) => {
    event.preventDefault();
    try {
      const payload = editingSubjectId
        ? { action: 'update', id: editingSubjectId, subjectName: subjectForm.subjectName, status: subjectForm.status || 'ACTIVE' }
        : { action: 'add', subjectName: subjectForm.subjectName };
      const data = await saveAdminSubject(payload);
      setSubjects(data.subjects || []);
      resetSubjectForm();
      showToast('success', data.message || 'Subject saved.');
    } catch (error) {
      showToast('error', error.message);
    }
  };

  const editSubject = (subject) => {
    setEditingSubjectId(subject.id);
    setSubjectForm({ subjectName: subject.subjectName, status: subject.status });
  };

  const deactivateSubject = async (subject) => {
    try {
      const data = await saveAdminSubject({ action: 'deactivate', id: subject.id });
      setSubjects(data.subjects || []);
      showToast('success', data.message || 'Subject deactivated.');
    } catch (error) {
      showToast('error', error.message);
    }
  };

  const exportUrl = (examId, format) => `/export/results?examId=${encodeURIComponent(examId)}&format=${format}`;
  const examSubjects = Array.from(new Set(exams.map((exam) => exam.subjectName).filter(Boolean))).sort();
  const normalizedExamSearch = examSearch.trim().toLowerCase();
  const filteredExams = exams.filter((exam) => {
    const matchesSubject = !examSubjectFilter || exam.subjectName === examSubjectFilter;
    const matchesSearch = !normalizedExamSearch
      || `${exam.title} ${exam.subjectName || ''} ${exam.teacherName || ''} ${exam.createdAt || ''}`
        .toLowerCase()
        .includes(normalizedExamSearch);
    return matchesSubject && matchesSearch;
  });
  const normalizedUserSearch = userSearch.trim().toLowerCase();
  const filteredUsers = users.filter((account) => {
    const matchesRole = userRoleFilter === 'ALL' || account.role === userRoleFilter;
    const matchesSearch = !normalizedUserSearch
      || `${account.name} ${account.email} ${account.role}`.toLowerCase().includes(normalizedUserSearch);
    return matchesRole && matchesSearch;
  });
  const normalizedCertificateSearch = certificateSearch.trim().toLowerCase();
  const filteredCertificates = certificates.filter((certificate) => {
    if (!normalizedCertificateSearch) {
      return true;
    }
    return `${certificate.id} ${certificate.studentName} ${certificate.studentEmail} ${certificate.examTitle} ${certificate.teacherName || ''}`
      .toLowerCase()
      .includes(normalizedCertificateSearch);
  });
  const roleGraph = [
    { label: 'Admins', value: users.filter((account) => account.role === 'ADMIN').length, color: 'bg-slate-700' },
    { label: 'Teachers', value: users.filter((account) => account.role === 'TEACHER').length, color: 'bg-indigo-600' },
    { label: 'Students', value: users.filter((account) => account.role === 'STUDENT').length, color: 'bg-emerald-600' },
  ];
  const activityGraph = [
    { label: 'Attempts', value: dashboard.attempts ?? 0, color: 'bg-sky-600' },
    { label: 'Certificates', value: dashboard.certificates ?? 0, color: 'bg-emerald-600' },
    { label: 'Failed emails', value: dashboard.failedEmails ?? 0, color: 'bg-red-500' },
  ];
  const maxGraphValue = Math.max(1, ...roleGraph.map((item) => item.value), ...activityGraph.map((item) => item.value));

  return (
    <div className="app-shell">
      <aside className="app-sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <div>
            <h1 className="font-semibold">ProctorX</h1>
            <p className="text-xs font-medium uppercase tracking-wide text-slate-400">Admin</p>
          </div>
        </div>
        <nav className="side-nav">
          {['Dashboard', 'Users', 'Subjects', 'Exams', 'Certificates', 'Email logs', 'Settings'].map((item) => (
            <a key={item} href={`#${item.toLowerCase().replace(/\s+/g, '-')}`} className="side-nav-link">
              {item}
            </a>
          ))}
          <button onClick={logout} className="side-nav-link border-0 text-left text-slate-400">
            Logout
          </button>
        </nav>
      </aside>

      <main className="flex-1">
        <header className="topbar">
          <div className="page flex items-center justify-between py-4">
            <div>
              <h1 className="page-title">Dashboard overview</h1>
              <p className="page-subtitle">Welcome back, {user?.name}</p>
            </div>
            <div className="flex items-center gap-3">
              <button type="button" onClick={toggleTheme} className="btn-secondary px-3 py-2">
                {theme === 'dark' ? 'Light' : 'Dark'}
              </button>
              <Avatar name={user?.name || 'Admin'} />
            </div>
          </div>
        </header>

      <div className="page">
        {toast && (
          <div
            className={`fixed right-6 top-6 z-10 rounded-md px-4 py-3 text-sm shadow-lg ${
              toast.type === 'success'
                ? 'border border-emerald-200 bg-emerald-50 text-emerald-900'
                : 'border border-red-200 bg-red-50 text-red-900'
            }`}
          >
            {toast.text}
          </div>
        )}
        {message && (
          <div className="mb-5 rounded-md border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-900">
            {message}
          </div>
        )}

        <section id="dashboard" className="grid gap-4 md:grid-cols-4">
          {[
            ['Users', dashboard.users],
            ['Teachers', dashboard.teachers],
            ['Students', dashboard.students],
            ['Completed attempts', dashboard.attempts],
            ['Exams', dashboard.exams],
            ['Certificates', dashboard.certificates],
            ['Failed emails', dashboard.failedEmails],
          ].map(([label, value]) => (
            <div key={label} className="stat-card">
              <div className="stat-label">{label}</div>
              <div className="stat-value">{value ?? 0}</div>
            </div>
          ))}
        </section>

        <section className="mt-6 grid gap-6 lg:grid-cols-2">
          <div className="card-pad">
            <div className="flex items-center justify-between gap-3">
              <h2 className="text-lg font-semibold">User mix</h2>
              <span className="text-sm font-medium text-slate-500">{users.length} accounts</span>
            </div>
            <div className="mt-5 space-y-4">
              {roleGraph.map((item) => (
                <div key={item.label}>
                  <div className="mb-1 flex items-center justify-between text-sm">
                    <span className="font-medium text-slate-700">{item.label}</span>
                    <span className="font-semibold text-slate-950">{item.value}</span>
                  </div>
                  <div className="h-3 overflow-hidden rounded-full bg-slate-100">
                    <div className={`h-full rounded-full ${item.color}`} style={{ width: `${(item.value / maxGraphValue) * 100}%` }} />
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="card-pad">
            <div className="flex items-center justify-between gap-3">
              <h2 className="text-lg font-semibold">Admin activity</h2>
              <span className="text-sm font-medium text-slate-500">Attempts, certificates, mails</span>
            </div>
            <div className="mt-5 flex h-44 items-end gap-4">
              {activityGraph.map((item) => (
                <div key={item.label} className="flex min-w-0 flex-1 flex-col items-center gap-2">
                  <div className="flex h-32 w-full items-end rounded-md bg-slate-100 px-2">
                    <div
                      className={`w-full rounded-t-md ${item.color}`}
                      style={{ height: `${Math.max(8, (item.value / maxGraphValue) * 100)}%` }}
                    />
                  </div>
                  <div className="text-center">
                    <div className="text-sm font-semibold text-slate-950">{item.value}</div>
                    <div className="text-xs font-medium text-slate-500">{item.label}</div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section id="subjects" className="mt-6 grid gap-6 lg:grid-cols-[360px_1fr]">
          <form onSubmit={submitSubject} className="card-pad">
            <h2 className="text-lg font-semibold">{editingSubjectId ? 'Edit Subject' : 'Add Subject'}</h2>
            <label className="mt-4 block">
              <span className="block text-sm font-medium text-slate-700">Subject name</span>
              <input
                value={subjectForm.subjectName}
                onChange={(event) => setSubjectForm((current) => ({ ...current, subjectName: event.target.value }))}
                className="mt-1 w-full"
                required
              />
            </label>
            {editingSubjectId && (
              <label className="mt-4 block">
                <span className="block text-sm font-medium text-slate-700">Status</span>
                <select
                  value={subjectForm.status || 'ACTIVE'}
                  onChange={(event) => setSubjectForm((current) => ({ ...current, status: event.target.value }))}
                  className="mt-1 w-full"
                >
                  <option value="ACTIVE">Active</option>
                  <option value="INACTIVE">Inactive</option>
                </select>
              </label>
            )}
            <div className="mt-5 flex gap-2">
              <button type="submit" className="btn-primary">
                {editingSubjectId ? 'Save subject' : 'Add subject'}
              </button>
              {editingSubjectId && (
                <button type="button" onClick={resetSubjectForm} className="btn-secondary">
                  Cancel
                </button>
              )}
            </div>
          </form>

          <div className="card-pad overflow-x-auto">
            <h2 className="text-lg font-semibold">Subjects</h2>
            <table className="data-table mt-4">
              <thead>
                <tr>
                  <th className="py-2 pr-4">Subject</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2 pr-4">Created</th>
                  <th className="py-2">Actions</th>
                </tr>
              </thead>
              <tbody>
                {subjects.map((subject) => (
                  <tr key={subject.id}>
                    <td className="font-medium">{subject.subjectName}</td>
                    <td>
                      <span className={`badge ${subject.status === 'ACTIVE' ? 'badge-green' : 'badge-red'}`}>
                        {subject.status}
                      </span>
                    </td>
                    <td>{subject.createdAt}</td>
                    <td>
                      <div className="flex flex-wrap gap-2">
                        <button onClick={() => editSubject(subject)} className="btn-secondary px-3 py-2">
                          Edit
                        </button>
                        <button
                          onClick={() => deactivateSubject(subject)}
                          disabled={subject.status !== 'ACTIVE'}
                          className="btn-secondary px-3 py-2 text-amber-800 disabled:opacity-50"
                        >
                          Deactivate
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {subjects.length === 0 && <p className="py-6 text-center text-slate-600">No subjects added yet.</p>}
          </div>
        </section>

        <section className="mt-6 grid gap-6 lg:grid-cols-[minmax(0,500px)_1fr]">
          <div id="settings" className="card-pad">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-lg font-semibold">System Settings</h2>
              <button onClick={saveSettings} disabled={saving} className="btn-secondary">
                {saving ? 'Saving...' : 'Save changes'}
              </button>
            </div>

            <div className="divide-y divide-slate-200 rounded-lg border border-slate-200 px-4">
              {booleanSettings.map((item) => (
                <div key={item.key} className="flex items-center justify-between gap-4 py-4">
                  <div>
                    <span className="text-sm font-semibold text-slate-800">{item.label}</span>
                    <p className="mt-0.5 text-xs text-slate-500">
                      {item.key === 'result_email_enabled'
                        ? 'Email scores to students after submission'
                        : item.key === 'camera_enabled'
                          ? 'Enable webcam during exams'
                          : item.key === 'auto_submit_enabled'
                            ? 'Submit exam when max warnings are reached'
                            : item.key === 'certificate_enabled'
                              ? 'Auto-generate PDFs on pass'
                              : item.key === 'certificate_email_enabled'
                                ? 'Email certificates after generation'
                                : 'Students can see scores immediately'}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {item.key === 'result_email_enabled' && (
                      <button
                        type="button"
                        onClick={sendTestEmail}
                        disabled={testingEmail}
                        className="btn-secondary"
                      >
                        {testingEmail ? 'Sending...' : 'Test SMTP'}
                      </button>
                    )}
                    <input
                      type="checkbox"
                      checked={settings[item.key] === 'true'}
                      onChange={(event) => updateSetting(item.key, event.target.checked ? 'true' : 'false')}
                      className="h-5 w-5 accent-indigo-600"
                    />
                  </div>
                </div>
              ))}
              <label className="flex items-center justify-between gap-4 py-4">
                <div>
                  <span className="text-sm font-semibold text-slate-800">Max warnings</span>
                  <p className="mt-0.5 text-xs text-slate-500">Triggers auto-submit after this count</p>
                </div>
                <input
                  type="number"
                  min="1"
                  value={settings.max_warnings || 3}
                  onChange={(event) => updateSetting('max_warnings', event.target.value)}
                  className="w-24 text-center"
                />
              </label>
            </div>
          </div>

          <div id="email-logs" className="card-pad">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="text-lg font-semibold">Email Logs</h2>
                <p className="mt-1 text-sm text-slate-500">Result, SMTP, and certificate mail attempts.</p>
              </div>
              <button onClick={removeAllEmailLogs} disabled={logs.length === 0} className="btn-danger">
                Clear logs
              </button>
            </div>
            <div className="mt-4 overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th className="py-2 pr-4">Student</th>
                    <th className="py-2 pr-4">Type</th>
                    <th className="py-2 pr-4">Status</th>
                    <th className="py-2 pr-4">Sent</th>
                    <th className="py-2">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map((log) => (
                    <tr key={log.id}>
                      <td>
                        <div className="font-medium">{log.studentName}</div>
                        <div className="text-slate-600">{log.studentEmail}</div>
                      </td>
                      <td>{log.emailType}</td>
                      <td>
                        <span className={`badge ${log.status === 'SENT' ? 'badge-green' : 'badge-red'}`}>
                          {log.status}
                        </span>
                      </td>
                      <td>{log.sentAt}</td>
                      <td>
                        <button onClick={() => removeEmailLog(log.id)} className="btn-secondary px-3 py-2 text-red-700">
                          Remove
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {logs.length === 0 && <p className="py-6 text-center text-slate-600">No email attempts yet.</p>}
            </div>
          </div>
        </section>

        <section id="certificates" className="mt-6 grid gap-6 lg:grid-cols-[360px_1fr]">
          <form onSubmit={verifyCertificate} className="card-pad">
            <h2 className="text-lg font-semibold">Certificate Verify</h2>
            <label className="mt-4 block">
              <span className="block text-sm font-medium text-slate-700">Certificate ID</span>
              <input
                value={verifyId}
                onChange={(event) => setVerifyId(event.target.value)}
                placeholder="Example: 12"
                className="mt-1 w-full"
                required
              />
            </label>
            <button type="submit" className="btn-primary mt-4 w-full">
              Verify certificate
            </button>
            {verification?.type === 'success' && (
              <div className="mt-4 rounded-md border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-950">
                <div className="font-semibold">Valid certificate</div>
                <div className="mt-2">{verification.certificate.studentName}</div>
                <div>{verification.certificate.examTitle}</div>
                <div>Issued {verification.certificate.issuedAt}</div>
              </div>
            )}
            {verification?.type === 'error' && (
              <div className="mt-4 rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-900">
                {verification.message}
              </div>
            )}
          </form>

          <div className="card-pad">
            <div className="flex flex-wrap items-end justify-between gap-3">
              <div>
                <h2 className="text-lg font-semibold">Certificates</h2>
                <p className="mt-1 text-sm text-slate-500">Students who received certificates and the teacher/exam behind them.</p>
              </div>
              <input
                value={certificateSearch}
                onChange={(event) => setCertificateSearch(event.target.value)}
                placeholder="Search certificates"
                className="w-60"
              />
            </div>
            <div className="mt-4 overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th className="py-2 pr-4">Certificate</th>
                    <th className="py-2 pr-4">Student</th>
                    <th className="py-2 pr-4">Exam</th>
                    <th className="py-2 pr-4">Teacher</th>
                    <th className="py-2 pr-4">Score</th>
                    <th className="py-2">Issued</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredCertificates.map((certificate) => (
                    <tr key={certificate.id}>
                      <td className="font-semibold">#{certificate.id}</td>
                      <td>
                        <div className="font-medium">{certificate.studentName}</div>
                        <div className="text-slate-600">{certificate.studentEmail}</div>
                      </td>
                      <td>{certificate.examTitle}</td>
                      <td>{certificate.teacherName || 'Unassigned'}</td>
                      <td>
                        <span className="badge badge-green whitespace-nowrap">
                          {certificate.score} / {certificate.totalMarks}
                        </span>
                      </td>
                      <td>{certificate.issuedAt}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {filteredCertificates.length === 0 && <p className="py-6 text-center text-slate-600">No certificates found.</p>}
            </div>
          </div>
        </section>

        <section id="users" className="mt-6 card-pad">
          {/* User management lets the admin approve teachers, activate/deactivate accounts,
              change roles, and delete users. */}
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold">User Management</h2>
              <p className="mt-1 text-sm text-slate-500">Search by name or email and filter admins, teachers, or students.</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <input
                value={userSearch}
                onChange={(event) => setUserSearch(event.target.value)}
                placeholder="Search users"
                className="w-56"
              />
              <select value={userRoleFilter} onChange={(event) => setUserRoleFilter(event.target.value)}>
                <option value="ALL">All roles</option>
                <option value="ADMIN">Admins</option>
                <option value="TEACHER">Teachers</option>
                <option value="STUDENT">Students</option>
              </select>
            </div>
          </div>
          <div className="mt-4 overflow-x-auto">
            <table className="data-table">
              <thead>
                <tr>
                  <th className="py-2 pr-4">Name</th>
                  <th className="py-2 pr-4">Email</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2 pr-4">Role</th>
                  <th className="py-2 pr-4">Joined</th>
                  <th className="py-2">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredUsers.map((account) => (
                  <tr key={account.id}>
                    <td className="font-medium">{account.name}</td>
                    <td>{account.email}</td>
                    <td>
                      <span className={`badge ${account.active ? 'badge-green' : 'badge-red'}`}>
                        {statusLabel(account)}
                      </span>
                    </td>
                    <td>
                      <div className="flex items-center gap-2">
                        <select
                          value={account.role}
                          onChange={(event) => patchUser(account.id, { role: event.target.value })}
                          className="min-w-28"
                        >
                          <option value="ADMIN">admin</option>
                          <option value="TEACHER">teacher</option>
                          <option value="STUDENT">student</option>
                        </select>
                        <button onClick={() => changeRole(account)} className="btn-secondary px-3 py-2">
                          Save
                        </button>
                      </div>
                    </td>
                    <td>{account.createdAt}</td>
                    <td>
                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          onClick={() => toggleActive(account)}
                          className={account.active ? 'btn-secondary px-3 py-2 text-amber-800' : 'btn-secondary px-3 py-2 text-emerald-800'}
                        >
                          {account.active ? 'Deactivate' : account.role === 'TEACHER' ? 'Approve' : 'Activate'}
                        </button>
                        <button
                          onClick={() => deleteUser(account)}
                          title={account.hasActiveAttempts ? 'Delete user and remove active attempts' : 'Delete user'}
                          className="btn-danger px-3 py-2"
                        >
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {filteredUsers.length === 0 && <p className="py-6 text-center text-slate-600">No users found.</p>}
          </div>
        </section>

        <section id="exams" className="mt-6 card-pad">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold">Exam Exports</h2>
              <p className="mt-1 text-sm text-slate-500">Search exams by title, subject, teacher, or creation date.</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <input
                value={examSearch}
                onChange={(event) => setExamSearch(event.target.value)}
                placeholder="Search exams"
                className="w-60"
              />
              <select value={examSubjectFilter} onChange={(event) => setExamSubjectFilter(event.target.value)} className="bg-white">
                <option value="">All subjects</option>
                {examSubjects.map((subject) => (
                  <option key={subject} value={subject}>{subject}</option>
                ))}
              </select>
            </div>
          </div>
          <div className="mt-4 overflow-x-auto">
            <table className="data-table">
              <thead>
                <tr>
                  <th className="py-2 pr-4">Exam</th>
                  <th className="py-2 pr-4">Subject</th>
                  <th className="py-2 pr-4">Teacher</th>
                  <th className="py-2 pr-4">Created</th>
                  <th className="py-2 pr-4">Attempts</th>
                  <th className="py-2 pr-4">Marks</th>
                  <th className="py-2">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredExams.map((exam) => (
                  <tr key={exam.id}>
                    <td className="font-medium">{exam.title}</td>
                    <td>{exam.subjectName || 'Unassigned'}</td>
                    <td>{exam.teacherName || 'Unassigned'}</td>
                    <td>{exam.createdAt || 'Not recorded'}</td>
                    <td>{exam.completedAttempts}</td>
                    <td>{exam.totalMarks}</td>
                    <td>
                      <div className="flex flex-wrap gap-2">
                        <a href={`/admin/exams/${exam.id}/missed-students`} className="btn-secondary px-3 py-2 text-amber-700">
                          Re-attempts
                        </a>
                        <a href={exportUrl(exam.id, 'csv')} className="btn-secondary px-3 py-2 text-indigo-700">
                          CSV
                        </a>
                        <a href={exportUrl(exam.id, 'pdf')} className="btn-secondary px-3 py-2 text-indigo-700">
                          PDF
                        </a>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {filteredExams.length === 0 && <p className="py-6 text-center text-slate-600">No exams found.</p>}
          </div>
        </section>

        <div className="mt-6">
          <ChangePasswordPanel />
        </div>
      </div>
      </main>
    </div>
  );
}
