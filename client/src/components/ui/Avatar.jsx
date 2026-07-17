const palette = ['primary', 'success', 'warning', 'info', 'danger'];

function colorFor(name) {
  const total = String(name || '').split('').reduce((sum, char) => sum + char.charCodeAt(0), 0);
  return palette[total % palette.length];
}

export default function Avatar({ name = '', size = 'md', color }) {
  const initials = name
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase() || 'PX';
  return <span className={`avatar avatar-${size} avatar-${color || colorFor(name)}`}>{initials}</span>;
}
