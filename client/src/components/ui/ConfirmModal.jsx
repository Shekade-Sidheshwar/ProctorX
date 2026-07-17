import { useEffect } from 'react';
import Button from './Button';

export default function ConfirmModal({
  open,
  isOpen,
  title,
  message,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  danger = false,
  variant = 'default',
  loading = false,
  onConfirm,
  onClose,
}) {
  const visible = open ?? isOpen;
  const tone = danger ? 'danger' : variant;
  useEffect(() => {
    if (!visible) return undefined;
    const onKey = (event) => {
      if (event.key === 'Escape') onClose?.();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [visible, onClose]);

  if (!visible) return null;

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-sm" onClick={(event) => event.stopPropagation()}>
        <div className="modal-header justify-start">
          <span className={`confirm-icon confirm-icon-${tone}`}>!</span>
          <h3>{title}</h3>
        </div>
        <p>{message}</p>
        <div className="mt-5 flex justify-end gap-3">
          <Button variant="ghost" onClick={onClose}>{cancelLabel}</Button>
          <Button
            variant={tone === 'danger' ? 'danger' : tone === 'warning' ? 'secondary' : 'primary'}
            loading={loading}
            onClick={onConfirm}
          >
            {confirmLabel}
          </Button>
        </div>
      </div>
    </div>
  );
}
