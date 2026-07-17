import { memo } from 'react';

const sizes = {
  sm: 'ui-spinner-sm',
  md: 'ui-spinner-md',
  lg: 'ui-spinner-lg',
};

function Spinner({ size = 'md', color = 'primary' }) {
  return <span className={`ui-spinner ${sizes[size] || sizes.md} ui-spinner-${color}`} aria-label="Loading" />;
}

export default memo(Spinner);
