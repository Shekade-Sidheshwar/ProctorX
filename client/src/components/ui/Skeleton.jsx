export default function Skeleton({ width, height, radius, count = 1, variant = 'line', className = '' }) {
  return (
    <>
      {Array.from({ length: count }).map((_, index) => (
        <span
          key={index}
          className={`skeleton-line skeleton-${variant} ${className}`}
          style={{ width, height, borderRadius: radius }}
        />
      ))}
    </>
  );
}

export function SkeletonLine({ className = '' }) {
  return <Skeleton className={className} />;
}

export function SkeletonCard() {
  return (
    <div className="card-pad">
      <SkeletonLine className="h-4 w-24" />
      <SkeletonLine className="mt-4 h-8 w-20" />
      <SkeletonLine className="mt-3 h-3 w-full" />
    </div>
  );
}

export function SkeletonTable({ rows = 5, columns = 5 }) {
  return (
    <div className="card overflow-hidden">
      {Array.from({ length: rows }).map((_, row) => (
        <div key={row} className="grid gap-4 border-b border-slate-100 p-4" style={{ gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))` }}>
          {Array.from({ length: columns }).map((__, column) => <SkeletonLine key={column} />)}
        </div>
      ))}
    </div>
  );
}
