import Button from './Button';

export default function EmptyState({ icon, title = 'Nothing here yet', description, action, actionLabel }) {
  return (
    <div className="empty-state">
      {icon && <div className="empty-state-icon">{icon}</div>}
      <h3>{title}</h3>
      {description && <p>{description}</p>}
      {action && <div className="mt-4">{actionLabel ? <Button onClick={action}>{actionLabel}</Button> : action}</div>}
    </div>
  );
}
