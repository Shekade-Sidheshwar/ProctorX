import Button from './Button';

export default function ErrorState({ title = 'Unable to load data', message, actionLabel = 'Retry', onRetry }) {
  return (
    <div className="error-state">
      <h3>{title}</h3>
      {message && <p>{message}</p>}
      {onRetry && <Button type="button" onClick={onRetry} variant="secondary" className="mt-4">{actionLabel}</Button>}
    </div>
  );
}
