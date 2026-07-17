import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { resetPassword, validateResetToken } from '../services/authService';

export default function ResetPassword() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [validating, setValidating] = useState(true);
  const [valid, setValid] = useState(false);
  const [form, setForm] = useState({ otpCode: '', newPassword: '', confirmPassword: '' });
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    validateResetToken(token)
      .then(() => setValid(true))
      .catch((err) => setError(err.message))
      .finally(() => setValidating(false));
  }, [token]);

  const update = (field, value) => setForm((current) => ({ ...current, [field]: value }));

  const submit = async (event) => {
    event.preventDefault();
    setMessage('');
    setError('');
    try {
      const response = await resetPassword(token, form.otpCode, form.newPassword, form.confirmPassword);
      setMessage(response.message || 'Password reset successful.');
      setForm({ otpCode: '', newPassword: '', confirmPassword: '' });
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div className="w-full max-w-md rounded-xl bg-white p-8 shadow-lg">
        <h1 className="text-2xl font-semibold text-slate-900">Reset password</h1>
        {validating && <p className="mt-4 text-slate-600">Checking reset link...</p>}
        {error && <div className="mt-4 rounded-md bg-red-50 px-3 py-2 text-red-700">{error}</div>}
        {message && <div className="mt-4 rounded-md bg-emerald-50 px-3 py-2 text-emerald-700">{message}</div>}
        {valid && !message && (
          <form onSubmit={submit} className="mt-5 space-y-4">
            <label className="block">
              <span className="block text-sm font-medium text-slate-700">Gmail OTP code</span>
              <input value={form.otpCode} onChange={(e) => update('otpCode', e.target.value)} className="mt-1 w-full" required />
            </label>
            <label className="block">
              <span className="block text-sm font-medium text-slate-700">New password</span>
              <input type="password" minLength="8" value={form.newPassword} onChange={(e) => update('newPassword', e.target.value)} className="mt-1 w-full" required />
            </label>
            <label className="block">
              <span className="block text-sm font-medium text-slate-700">Confirm password</span>
              <input type="password" minLength="8" value={form.confirmPassword} onChange={(e) => update('confirmPassword', e.target.value)} className="mt-1 w-full" required />
            </label>
            <button className="w-full bg-sky-600 text-white hover:bg-sky-700">Reset password</button>
          </form>
        )}
        <Link to="/login" className="mt-5 inline-block text-sm text-sky-700 hover:text-sky-900">Back to login</Link>
      </div>
    </div>
  );
}
