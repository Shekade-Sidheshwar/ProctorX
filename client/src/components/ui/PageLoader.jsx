import { SkeletonCard } from './Skeleton';

export default function PageLoader() {
  return (
    <div className="page page-fade">
      <div className="grid gap-4 md:grid-cols-3">
        <SkeletonCard />
        <SkeletonCard />
        <SkeletonCard />
      </div>
      <div className="mt-5 card-pad">
        <div className="ui-spinner-lg" />
      </div>
    </div>
  );
}
