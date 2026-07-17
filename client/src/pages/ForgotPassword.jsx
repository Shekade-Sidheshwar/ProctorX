import { useState } from 'react';
import { Link } from 'react-router-dom';
import { forgotPassword } from '../services/authService';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const submit = async (event) => {
    event.preventDefault();
    setMessage('');
    setError('');
    try {
      const response = await forgotPassword(email);
      setMessage(response.message);
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div className="w-full max-w-md rounded-xl bg-white p-8 shadow-lg">
        <h1 className="text-2xl font-semibold text-slate-900">Forgot password</h1>
        <p className="mt-2 text-sm text-slate-600">Enter your email and we will send a reset link plus Gmail OTP.</p>
        {message && <div className="mt-4 rounded-md bg-emerald-50 px-3 py-2 text-emerald-700">{message}</div>}
        {error && <div className="mt-4 rounded-md bg-red-50 px-3 py-2 text-red-700">{error}</div>}
        <form onSubmit={submit} className="mt-5 space-y-4">
          <label className="block">
            <span className="block text-sm font-medium text-slate-700">Email</span>
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} className="mt-1 w-full" required />
          </label>
          <button className="w-full bg-sky-600 text-white hover:bg-sky-700">Send reset link</button>
        </form>
        <Link to="/login" className="mt-5 inline-block text-sm text-sky-700 hover:text-sky-900">Back to login</Link>
      </div>
    </div>
  );
}
