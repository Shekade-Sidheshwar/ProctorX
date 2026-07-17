export default function Textarea({
  label,
  placeholder,
  error,
  rows = 4,
  maxLength,
  value = '',
  onChange,
  className = '',
  ...props
}) {
  return (
    <label className={`ui-field ${className}`}>
      {label && <span className="ui-label">{label}</span>}
      <textarea
        className={`ui-textarea ${error ? 'ui-input-error' : ''}`}
        placeholder={placeholder}
        rows={rows}
        maxLength={maxLength}
        value={value}
        onChange={onChange}
        {...props}
      />
      <span className="flex items-center justify-between gap-3">
        {error ? <span className="ui-error">{error}</span> : <span />}
        {maxLength && <span className="ui-hint">{String(value || '').length}/{maxLength}</span>}
      </span>
    </label>
  );
}
