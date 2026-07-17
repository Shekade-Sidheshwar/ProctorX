import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import GoogleAuthButton from '../components/GoogleAuthButton';

const signupDetails = {
  TEACHER: {
    title: 'Teacher signup',
    button: 'Submit for approval',
    description: 'Teacher accounts are reviewed by an admin before they can sign in.',
  },
  STUDENT: {
    title: 'Student signup',
    button: 'Create student account',
    description: 'Create your ProctorX account to continue.',
  },
};

export default function Register({ role }) {
  const { register, continueWithGoogle, loading, error } = useAuth();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const selectedRole = role || 'STUDENT';
  const details = signupDetails[selectedRole] || signupDetails.STUDENT;

  const handleSubmit = async (event) => {
    event.preventDefault();
    await register(name, email, password, selectedRole);
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div className="w-full max-w-md bg-white rounded-xl shadow-lg p-8">
        <h1 className="text-2xl font-semibold mb-2 text-slate-900">{details.title}</h1>
        <p className="mb-6 text-sm text-slate-600">{details.description}</p>
        {error && <div className="mb-4 text-red-600">{error}</div>}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">Name</label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="mt-1 block w-full"
              required
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Email</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1 block w-full"
              required
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Password</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1 block w-full"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full bg-sky-600 text-white py-2 rounded-md hover:bg-sky-700 disabled:opacity-70"
          >
            {loading ? 'Creating account...' : details.button}
          </button>
        </form>
        <div className="my-5 flex items-center gap-3">
          <span className="h-px flex-1 bg-slate-200" />
          <span className="text-xs font-semibold uppercase text-slate-400">or</span>
          <span className="h-px flex-1 bg-slate-200" />
        </div>
        <GoogleAuthButton
          label="signup_with"
          disabled={loading}
          onCredential={(credential) => continueWithGoogle(credential, 'signup', selectedRole)}
        />
        <div className="mt-5 flex items-center justify-between text-sm">
          <Link to="/login" className="text-sky-700 hover:text-sky-900">
            Back to login
          </Link>
          <Link
            to={selectedRole === 'TEACHER' ? '/register/student' : '/register/teacher'}
            className="text-sky-700 hover:text-sky-900"
          >
            {selectedRole === 'TEACHER' ? 'Student signup' : 'Teacher signup'}
          </Link>
        </div>
      </div>
    </div>
  );
}
