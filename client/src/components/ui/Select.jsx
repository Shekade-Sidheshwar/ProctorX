import Spinner from './Spinner';

export default function Select({
  label,
  loading = false,
  emptyMessage = 'No options available',
  placeholder,
  error,
  options = [],
  className = '',
  ...props
}) {
  return (
    <label className={`ui-field ${className}`}>
      {label && <span className="ui-label">{label}</span>}
      <span className={`ui-select-wrap ${error ? 'ui-input-error' : ''}`}>
        <select {...props} disabled={loading || props.disabled}>
          {placeholder && <option value="">{placeholder}</option>}
          {loading ? (
            <option>Loading...</option>
          ) : options.length === 0 ? (
            <option value="">{emptyMessage}</option>
          ) : (
            options.map((option) => (
              <option key={option.value} value={option.value}>{option.label}</option>
            ))
          )}
        </select>
        {loading ? <span className="ui-select-addon"><Spinner size="sm" /></span> : <span className="ui-select-addon">⌄</span>}
      </span>
      {error && <span className="ui-error">{error}</span>}
    </label>
  );
}
