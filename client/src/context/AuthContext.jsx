import { createContext, useContext, useCallback, useEffect, useMemo, useState } from 'react';
import {
  googleAuth as googleAuthRequest,
  login as loginRequest,
  logout as logoutRequest,
  me as meRequest,
  register as registerRequest,
} from '../services/authService';
import { useNavigate } from 'react-router-dom';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const navigate = useNavigate();
  const [user, setUser] = useState(() => {
    const stored = localStorage.getItem('proctorx_user');
    return stored ? JSON.parse(stored) : null;
  });
  const [loading, setLoading] = useState(false);
  const [checkingSession, setCheckingSession] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (user) {
      localStorage.setItem('proctorx_user', JSON.stringify(user));
    } else {
      localStorage.removeItem('proctorx_user');
    }
  }, [user]);

  useEffect(() => {
    let active = true;
    meRequest()
      .then((response) => {
        if (!active) return;
        if (response.success) {
          setUser({ name: response.name, role: String(response.role || '').trim().toUpperCase() });
        }
      })
      .catch(() => {
        if (active) {
          setUser(null);
        }
      })
      .finally(() => {
        if (active) {
          setCheckingSession(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (email, password) => {
    setLoading(true);
    setError(null);
    try {
      const response = await loginRequest(email, password);
      if (response.success) {
        const nextUser = { name: response.name, role: String(response.role || '').trim().toUpperCase() };
        setUser(nextUser);
        navigate(`/${nextUser.role.toLowerCase()}/dashboard`);
        return true;
      }
      setError(response.message || 'Login failed.');
    } catch (error) {
      setError(error.message || 'Login failed.');
    } finally {
      setLoading(false);
    }
    return false;
  }, [navigate]);

  const register = useCallback(async (name, email, password, role) => {
    setLoading(true);
    setError(null);
    try {
      const response = await registerRequest(name, email, password, role);
      if (response.success) {
        navigate(`/login?message=${encodeURIComponent(response.message || 'Registration successful.')}`);
        return true;
      }
      setError(response.message || 'Registration failed.');
    } catch (error) {
      setError(error.message || 'Registration failed.');
    } finally {
      setLoading(false);
    }
    return false;
  }, [navigate]);

  const continueWithGoogle = useCallback(async (credential, mode = 'login', role = 'STUDENT') => {
    setLoading(true);
    setError(null);
    try {
      const response = await googleAuthRequest(credential, mode, role);
      if (response.success && response.role) {
        const nextUser = { name: response.name, role: String(response.role || '').trim().toUpperCase() };
        setUser(nextUser);
        navigate(`/${nextUser.role.toLowerCase()}/dashboard`);
        return true;
      }
      if (response.success) {
        navigate(`/login?message=${encodeURIComponent(response.message || 'Registration successful.')}`);
        return true;
      }
      setError(response.message || 'Google authentication failed.');
    } catch (error) {
      setError(error.message || 'Google authentication failed.');
    } finally {
      setLoading(false);
    }
    return false;
  }, [navigate]);

  const logout = useCallback(async () => {
    try {
      await logoutRequest();
    } catch (error) {
      // Local logout should still happen if the server session already expired.
    }
    setUser(null);
    navigate('/login');
  }, [navigate]);

  const value = useMemo(() => ({ user, loading, checkingSession, error, login, register, continueWithGoogle, logout }), [
    user,
    loading,
    checkingSession,
    error,
    login,
    register,
    continueWithGoogle,
    logout,
  ]);

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
