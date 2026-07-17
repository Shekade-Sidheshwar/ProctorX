import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import ToastContextBase from '../context/ToastContext';
import ToastContainer from './ui/ToastContainer';

const ToastContext = createContext(null);

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const removeToast = useCallback((id) => {
    setToasts((current) => current.filter((toast) => toast.id !== id));
  }, []);

  const showToast = useCallback((type, message, maybeMessage) => {
    const id = `${Date.now()}-${Math.random()}`;
    const title = maybeMessage ? message : null;
    setToasts((current) => [...current, { id, type, title, message: maybeMessage || message }]);
    window.setTimeout(() => removeToast(id), 4000);
  }, [removeToast]);

  useEffect(() => {
    const onToast = (event) => {
      showToast(event.detail?.type || 'info', event.detail?.message || 'Something happened.');
    };
    window.addEventListener('proctorx:toast', onToast);
    return () => window.removeEventListener('proctorx:toast', onToast);
  }, [showToast]);

  const toast = useMemo(() => ({
    success: (title, message) => showToast('success', title, message),
    error: (title, message) => showToast('error', title, message),
    warning: (title, message) => showToast('warning', title, message),
    info: (title, message) => showToast('info', title, message),
  }), [showToast]);
  const value = useMemo(() => ({ showToast, toast }), [showToast, toast]);

  return (
    <ToastContext.Provider value={value}>
      <ToastContextBase.Provider value={value}>
        {children}
        <ToastContainer toasts={toasts} onClose={removeToast} />
      </ToastContextBase.Provider>
    </ToastContext.Provider>
  );
}

export function useToast() {
  return useContext(ToastContext);
}
