import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import GoogleAuthButton from '../components/GoogleAuthButton';

export default function Login() {
  const { login, continueWithGoogle, loading, error } = useAuth();
  const [searchParams] = useSearchParams();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const notice = searchParams.get('message');

  const handleSubmit = async (event) => {
    event.preventDefault();
    await login(email, password);
  };

  return (
    <div className="auth-shell">
      <div className="w-full max-w-sm">
        <div className="mb-8 flex flex-col items-center text-center">
          <span className="brand-mark h-12 w-12 rounded-xl" aria-hidden="true" />
          <h1 className="mt-5 text-2xl font-semibold tracking-tight text-slate-950">Welcome to ProctorX</h1>
          <p className="mt-1 text-sm text-slate-500">Sign in to your account</p>
        </div>
      <div className="auth-card">
        {notice && <div className="mb-4 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-amber-900">{notice}</div>}
        {error && <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">{error}</div>}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm font-semibold text-slate-600">Email address</label>
            <input
              type="email"
              placeholder="you@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1 block w-full"
              required
            />
          </div>
          <div>
            <label className="block text-sm font-semibold text-slate-600">Password</label>
            <input
              type="password"
              placeholder="Password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1 block w-full"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="btn-primary w-full"
          >
            {loading ? 'Signing in...' : 'Sign in'}
          </button>
        </form>
        <div className="my-5 flex items-center gap-3">
          <span className="h-px flex-1 bg-slate-200" />
          <span className="text-xs font-semibold uppercase text-slate-400">or</span>
          <span className="h-px flex-1 bg-slate-200" />
        </div>
        <GoogleAuthButton
          label="signin_with"
          disabled={loading}
          onCredential={(credential) => continueWithGoogle(credential, 'login')}
        />
        <div className="mt-5 text-center text-sm">
          <span className="text-slate-500">Don't have an account? </span>
          <Link to="/register" className="font-medium text-indigo-700 hover:text-indigo-900">
            Register here
          </Link>
        </div>
        <Link to="/forgot-password" className="mt-4 inline-block text-sm font-medium text-indigo-700 hover:text-indigo-900">
          Forgot password?
        </Link>
      </div>
        <div className="mt-5 flex justify-center gap-2 text-xs font-semibold">
          <Link to="/register/teacher" className="rounded-full bg-sky-50 px-3 py-1 text-sky-700">Teacher</Link>
          <Link to="/register/student" className="rounded-full bg-slate-100 px-3 py-1 text-slate-600">Student</Link>
        </div>
      </div>
    </div>
  );
}
