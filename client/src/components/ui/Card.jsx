export default function Card({ title, subtitle, icon, value, variant = 'neutral', children, className = '' }) {
  return (
    <section className={`ui-card ui-card-${variant} ${className}`}>
      {(title || icon || value) && (
        <div className="flex items-start justify-between gap-4">
          <div>
            {title && <p className="stat-label">{title}</p>}
            {value != null && <p className="stat-value">{value}</p>}
            {subtitle && <p className="page-subtitle">{subtitle}</p>}
          </div>
          {icon && <span className="ui-card-icon">{icon}</span>}
        </div>
      )}
      {children}
    </section>
  );
}
