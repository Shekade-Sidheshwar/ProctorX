import { memo } from 'react';
import { SkeletonLine } from './Skeleton';

function StatCard({ title, value, icon, color = 'primary', trend, loading = false }) {
  return (
    <section className="stat-card stat-card-modern">
      {loading ? (
        <>
          <SkeletonLine className="h-4 w-28" />
          <SkeletonLine className="mt-4 h-8 w-20" />
        </>
      ) : (
        <>
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className="stat-label">{title}</p>
              <p className="stat-value">{value ?? 0}</p>
            </div>
            {icon && <span className={`stat-icon stat-icon-${color}`}>{icon}</span>}
          </div>
          {trend && <p className={`stat-trend ${String(trend).startsWith('-') ? 'text-red-600' : 'text-emerald-600'}`}>{trend}</p>}
        </>
      )}
    </section>
  );
}

export default memo(StatCard);
