import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import Button from '../../components/ui/Button';
import ConfirmModal from '../../components/ui/ConfirmModal';
import EmptyState from '../../components/ui/EmptyState';
import ErrorState from '../../components/ui/ErrorState';
import Modal from '../../components/ui/Modal';
import { SkeletonTable } from '../../components/ui/Skeleton';
import {
  getTeacherExam,
  grantReattempt,
  listMissedStudents,
  listReattemptGrants,
  revokeReattemptGrant,
} from '../../services/teacherService';

function toast(type, message) {
  window.dispatchEvent(new CustomEvent('proctorx:toast', { detail: { type, message } }));
}

function formatDate(value) {
  if (!value || value === 'null') return '-';
  return new Date(value).toLocaleString();
}

function toApiDateTime(value) {
  return value ? `${value}:00` : '';
}

function attemptBadge(status) {
  if (status === 'INCOMPLETE') {
    return <span className="badge badge-amber">Incomplete</span>;
  }
  return <span className="badge badge-gray">Never Started</span>;
}

function grantStatusBadge(status) {
  if (status === 'ACTIVE') return <span className="badge badge-green">ACTIVE</span>;
  if (status === 'USED') return <span className="badge badge-info">USED</span>;
  return <span className="badge badge-gray">REVOKED</span>;
}

export default function MissedStudentsPage() {
  const { examId } = useParams();
  const location = useLocation();
  const backPath = location.pathname.startsWith('/admin') ? '/admin/dashboard#exams' : '/teacher/exams';
  const [exam, setExam] = useState(location.state?.exam || null);
  const [missedStudents, setMissedStudents] = useState([]);
  const [grants, setGrants] = useState([]);
  const [activeTab, setActiveTab] = useState('missed');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedStudent, setSelectedStudent] = useState(null);
  const [form, setForm] = useState({ newStartTime: '', newEndTime: '', reason: '' });
  const [formErrors, setFormErrors] = useState({});
  const [saving, setSaving] = useState(false);
  const [grantToRevoke, setGrantToRevoke] = useState(null);
  const [revoking, setRevoking] = useState(false);

  const loadPage = async () => {
    setLoading(true);
    setError('');
    try {
      const missedData = await listMissedStudents(examId);
      setMissedStudents(missedData.students || []);

      getTeacherExam(examId)
        .then((examData) => setExam(examData.exam))
        .catch(() => setExam((current) => current || { id: examId, title: `Exam #${examId}` }));

      listReattemptGrants(examId)
        .then((grantsData) => setGrants(grantsData.grants || []))
        .catch((err) => toast('error', err.message));
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadPage();
  }, [examId]);

  const selectedStudentName = useMemo(() => selectedStudent?.name || '', [selectedStudent]);

  const openGrantModal = (student) => {
    setSelectedStudent(student);
    setForm({ newStartTime: '', newEndTime: '', reason: '' });
    setFormErrors({});
  };

  const validate = () => {
    const nextErrors = {};
    if (!form.newStartTime) nextErrors.newStartTime = 'New start time is required.';
    if (!form.newEndTime) nextErrors.newEndTime = 'New end time is required.';
    if (form.newStartTime && form.newEndTime && new Date(form.newEndTime) <= new Date(form.newStartTime)) {
      nextErrors.newEndTime = 'New end time must be after new start time.';
    }
    if (form.reason.length > 500) nextErrors.reason = 'Reason must be 500 characters or less.';
    setFormErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  const submitGrant = async () => {
    if (!selectedStudent || !validate()) return;
    setSaving(true);
    try {
      await grantReattempt(examId, {
        studentId: selectedStudent.studentId,
        newStartTime: toApiDateTime(form.newStartTime),
        newEndTime: toApiDateTime(form.newEndTime),
        reason: form.reason.trim(),
      });
      toast('success', 'Re-attempt granted successfully');
      setSelectedStudent(null);
      await loadPage();
      setActiveTab('grants');
    } catch (err) {
      toast('error', err.message);
    } finally {
      setSaving(false);
    }
  };

  const confirmRevoke = async () => {
    if (!grantToRevoke) return;
    setRevoking(true);
    try {
      await revokeReattemptGrant(grantToRevoke.grantId);
      toast('success', 'Re-attempt grant revoked.');
      setGrantToRevoke(null);
      await loadPage();
    } catch (err) {
      toast('error', err.message);
    } finally {
      setRevoking(false);
    }
  };

  if (loading) {
    return (
      <div className="space-y-5">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="page-title">Missed Students</h2>
            <p className="page-subtitle">Loading exam and student data...</p>
          </div>
          <Link to={backPath} className="btn-secondary">Back</Link>
        </div>
        <SkeletonTable rows={6} columns={4} />
      </div>
    );
  }

  if (error) {
    return <ErrorState message={error} onRetry={loadPage} />;
  }

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="page-title">Missed Students - {exam?.title}</h2>
          <p className="page-subtitle">Grant personal re-attempt windows without changing the original exam schedule.</p>
        </div>
        <Link to={backPath} className="btn-secondary">Back to exam list</Link>
      </div>

      <div className="flex gap-2 border-b border-slate-200">
        <button
          type="button"
          onClick={() => setActiveTab('missed')}
          className={`px-4 py-3 text-sm font-semibold ${activeTab === 'missed' ? 'border-b-2 border-indigo-600 text-indigo-700' : 'text-slate-600'}`}
        >
          Missed Students
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('grants')}
          className={`px-4 py-3 text-sm font-semibold ${activeTab === 'grants' ? 'border-b-2 border-indigo-600 text-indigo-700' : 'text-slate-600'}`}
        >
          Re-attempt Grants
        </button>
      </div>

      {activeTab === 'missed' && (
        <section className="card overflow-x-auto">
          {missedStudents.length === 0 ? (
            <EmptyState title="All students attempted this exam." />
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>Student Name</th>
                  <th>Email</th>
                  <th>Attempt Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {missedStudents.map((student) => (
                  <tr key={student.studentId}>
                    <td className="font-semibold">{student.name}</td>
                    <td>{student.email}</td>
                    <td>{attemptBadge(student.attemptStatus)}</td>
                    <td>
                      <Button size="sm" onClick={() => openGrantModal(student)}>Grant Re-attempt</Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}

      {activeTab === 'grants' && (
        <section className="card overflow-x-auto">
          {grants.length === 0 ? (
            <EmptyState title="No re-attempt grants for this exam." />
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>Student Name</th>
                  <th>Email</th>
                  <th>New Start</th>
                  <th>New End</th>
                  <th>Reason</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {grants.map((grant) => (
                  <tr key={grant.grantId}>
                    <td className="font-semibold">{grant.studentName}</td>
                    <td>{grant.studentEmail}</td>
                    <td>{formatDate(grant.newStartTime)}</td>
                    <td>{formatDate(grant.newEndTime)}</td>
                    <td className="max-w-xs whitespace-normal">{grant.reason && grant.reason !== 'null' ? grant.reason : '-'}</td>
                    <td>{grantStatusBadge(grant.status)}</td>
                    <td>
                      {grant.status === 'ACTIVE' ? (
                        <Button size="sm" variant="danger" onClick={() => setGrantToRevoke(grant)}>Revoke</Button>
                      ) : (
                        <span className="text-slate-400">-</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}

      <Modal
        open={Boolean(selectedStudent)}
        title={`Grant Re-attempt - ${selectedStudentName}`}
        onClose={() => setSelectedStudent(null)}
        footer={(
          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={() => setSelectedStudent(null)}>Cancel</Button>
            <Button onClick={submitGrant} loading={saving}>Grant Re-attempt</Button>
          </div>
        )}
      >
        <div className="space-y-4">
          <label className="block text-sm font-medium text-slate-700">
            New Start Time
            <input
              type="datetime-local"
              required
              value={form.newStartTime}
              onChange={(event) => setForm((current) => ({ ...current, newStartTime: event.target.value }))}
              className="mt-1 w-full"
            />
            {formErrors.newStartTime && <span className="mt-1 block text-xs text-red-600">{formErrors.newStartTime}</span>}
          </label>
          <label className="block text-sm font-medium text-slate-700">
            New End Time
            <input
              type="datetime-local"
              required
              value={form.newEndTime}
              onChange={(event) => setForm((current) => ({ ...current, newEndTime: event.target.value }))}
              className="mt-1 w-full"
            />
            {formErrors.newEndTime && <span className="mt-1 block text-xs text-red-600">{formErrors.newEndTime}</span>}
          </label>
          <label className="block text-sm font-medium text-slate-700">
            Reason / Note
            <textarea
              maxLength={500}
              value={form.reason}
              onChange={(event) => setForm((current) => ({ ...current, reason: event.target.value }))}
              className="mt-1 min-h-24 w-full"
            />
            <span className="mt-1 block text-xs text-slate-500">{form.reason.length}/500</span>
            {formErrors.reason && <span className="mt-1 block text-xs text-red-600">{formErrors.reason}</span>}
          </label>
        </div>
      </Modal>

      <ConfirmModal
        open={Boolean(grantToRevoke)}
        title="Revoke re-attempt grant"
        message={`Are you sure you want to revoke this re-attempt grant for ${grantToRevoke?.studentName || 'this student'}?`}
        confirmLabel={revoking ? 'Revoking...' : 'Revoke'}
        danger
        onConfirm={confirmRevoke}
        onClose={() => setGrantToRevoke(null)}
      />
    </div>
  );
}
