const icons = {
  success: '✓',
  error: '!',
  warning: '!',
  info: 'i',
};

export default function ToastContainer({ toasts, onClose }) {
  return (
    <div className="toast-stack" role="status" aria-live="polite">
      {toasts.map((toast) => (
        <div key={toast.id} className={`toast toast-${toast.type || 'info'}`}>
          <span className="toast-icon">{icons[toast.type] || icons.info}</span>
          <span className="toast-content">
            <strong>{toast.title || toast.message}</strong>
            {toast.title && toast.message && <small>{toast.message}</small>}
          </span>
          <button type="button" onClick={() => onClose(toast.id)} className="toast-close" aria-label="Close toast">x</button>
          <span className="toast-progress" />
        </div>
      ))}
    </div>
  );
}
