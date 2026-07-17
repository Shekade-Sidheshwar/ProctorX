import { memo } from 'react';

const variants = {
  success: 'badge-green',
  warning: 'badge-amber',
  danger: 'badge-red',
  info: 'badge-info',
  neutral: 'badge-gray',
  primary: 'badge-primary',
};

function Badge({ children, label, variant = 'neutral', dot = false, pulse = false }) {
  return (
    <span className={`badge ${variants[variant] || variants.neutral}`}>
      {dot && <span className={`badge-dot ${pulse ? 'badge-pulse' : ''}`} />}
      {label || children}
    </span>
  );
}

export default memo(Badge);
