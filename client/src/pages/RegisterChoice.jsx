import { Link } from 'react-router-dom';

export default function RegisterChoice() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div className="w-full max-w-md bg-white rounded-xl shadow-lg p-8">
        <h1 className="text-2xl font-semibold mb-2 text-slate-900">Create an account</h1>
        <p className="mb-6 text-sm text-slate-600">Choose the account type you want to create.</p>
        <div className="grid gap-3">
          <Link
            to="/register/teacher"
            className="rounded-md border border-slate-200 px-4 py-3 text-slate-900 hover:border-sky-500 hover:bg-sky-50"
          >
            Teacher signup
          </Link>
          <Link
            to="/register/student"
            className="rounded-md border border-slate-200 px-4 py-3 text-slate-900 hover:border-sky-500 hover:bg-sky-50"
          >
            Student signup
          </Link>
        </div>
        <Link to="/login" className="mt-5 inline-block text-sm text-sky-700 hover:text-sky-900">
          Back to login
        </Link>
      </div>
    </div>
  );
}
