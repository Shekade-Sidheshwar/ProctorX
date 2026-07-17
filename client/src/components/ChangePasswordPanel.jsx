import { useState } from 'react';
import { changePassword } from '../services/authService';

export default function ChangePasswordPanel() {
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const update = (field, value) => setForm((current) => ({ ...current, [field]: value }));

  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setMessage('');
    setError('');
    try {
      const response = await changePassword(form.currentPassword, form.newPassword, form.confirmPassword);
      setMessage(response.message || 'Password changed successfully.');
      setForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="rounded-md border border-slate-200 bg-white p-5 shadow-sm">
      <h3 className="text-lg font-semibold">Change Password</h3>
      {message && <div className="mt-3 rounded-md bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{message}</div>}
      {error && <div className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</div>}
      <form onSubmit={submit} className="mt-4 grid gap-4 md:grid-cols-3">
        <label>
          <span className="block text-sm font-medium text-slate-700">Current password</span>
          <input type="password" value={form.currentPassword} onChange={(e) => update('currentPassword', e.target.value)} className="mt-1 w-full" required />
        </label>
        <label>
          <span className="block text-sm font-medium text-slate-700">New password</span>
          <input type="password" minLength="8" value={form.newPassword} onChange={(e) => update('newPassword', e.target.value)} className="mt-1 w-full" required />
        </label>
        <label>
          <span className="block text-sm font-medium text-slate-700">Confirm password</span>
          <input type="password" minLength="8" value={form.confirmPassword} onChange={(e) => update('confirmPassword', e.target.value)} className="mt-1 w-full" required />
        </label>
        <div className="md:col-span-3">
          <button disabled={saving} className="bg-sky-600 text-white hover:bg-sky-700 disabled:opacity-60">
            {saving ? 'Changing...' : 'Change Password'}
          </button>
        </div>
      </form>
    </section>
  );
}
