export default function Input({ label, error, hint, prefix, suffix, className = '', ...props }) {
  return (
    <label className={`ui-field ${className}`}>
      {label && <span className="ui-label">{label}</span>}
      <span className={`ui-input-wrap ${error ? 'ui-input-error' : ''}`}>
        {prefix && <span className="ui-input-icon">{prefix}</span>}
        <input {...props} />
        {suffix && <span className="ui-input-icon">{suffix}</span>}
      </span>
      {error && <span className="ui-error">{error}</span>}
      {!error && hint && <span className="ui-hint">{hint}</span>}
    </label>
  );
}
