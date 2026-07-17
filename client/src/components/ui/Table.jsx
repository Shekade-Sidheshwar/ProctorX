import { memo, useMemo, useState } from 'react';
import useDebouncedValue from '../../hooks/useDebouncedValue';
import { SkeletonTable } from './Skeleton';
import EmptyState from './EmptyState';

function Table({
  columns,
  rows,
  data,
  loading = false,
  searchable = true,
  searchPlaceholder = 'Search',
  emptyMessage,
  pageSize = 10,
  emptyTitle = 'No records found',
}) {
  const sourceRows = rows || data || [];
  const [search, setSearch] = useState('');
  const [sort, setSort] = useState(null);
  const [page, setPage] = useState(1);
  const debouncedSearch = useDebouncedValue(search, 300);

  const visibleRows = useMemo(() => {
    const needle = debouncedSearch.trim().toLowerCase();
    let next = needle
      ? sourceRows.filter((row) => JSON.stringify(row).toLowerCase().includes(needle))
      : [...sourceRows];
    if (sort) {
      next.sort((a, b) => String(a[sort.key] ?? '').localeCompare(String(b[sort.key] ?? '')));
      if (sort.direction === 'desc') next.reverse();
    }
    return next;
  }, [sourceRows, debouncedSearch, sort]);

  const totalPages = Math.max(1, Math.ceil(visibleRows.length / pageSize));
  const pageRows = visibleRows.slice((page - 1) * pageSize, page * pageSize);
  const start = visibleRows.length === 0 ? 0 : (page - 1) * pageSize + 1;
  const end = Math.min(page * pageSize, visibleRows.length);

  if (loading) return <SkeletonTable rows={5} columns={columns.length} />;

  return (
    <div className="card overflow-hidden">
      {searchable && <div className="border-b border-slate-200 p-4">
        <input value={search} onChange={(event) => { setSearch(event.target.value); setPage(1); }} placeholder={searchPlaceholder} className="w-full max-w-sm" />
      </div>}
      <div className="overflow-x-auto">
        <table className="data-table">
          <thead>
            <tr>
              {columns.map((column) => (
                <th key={column.key}>
                  <button
                    type="button"
                    className="border-0 bg-transparent p-0 text-left"
                    onClick={() => column.sortable && setSort((current) => ({
                      key: column.key,
                      direction: current?.key === column.key && current.direction === 'asc' ? 'desc' : 'asc',
                    }))}
                  >
                    {column.header || column.label}
                    {sort?.key === column.key && <span className="ml-1">{sort.direction === 'asc' ? '↑' : '↓'}</span>}
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {pageRows.map((row, index) => (
              <tr key={row.id || index}>
                {columns.map((column) => <td key={column.key}>{column.render ? column.render(row) : row[column.key]}</td>)}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {visibleRows.length === 0 && <EmptyState title={emptyMessage || emptyTitle} />}
      <div className="flex items-center justify-between gap-3 border-t border-slate-200 p-4 text-sm">
        <span>Showing {start}-{end} of {visibleRows.length}</span>
        <div className="flex gap-2">
          <button className="btn-secondary px-3 py-2" disabled={page === 1} onClick={() => setPage((value) => value - 1)}>Prev</button>
          <button className="btn-secondary px-3 py-2" disabled={page === totalPages} onClick={() => setPage((value) => value + 1)}>Next</button>
        </div>
      </div>
    </div>
  );
}

export default memo(Table);
