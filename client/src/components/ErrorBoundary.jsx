import React from 'react';
import ErrorState from './ui/ErrorState';

export default class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { error: null };
  }

  static getDerivedStateFromError(error) {
    return { error };
  }

  render() {
    if (this.state.error) {
      return (
        <div className="min-h-screen bg-app p-6">
          <ErrorState
            title="Something went wrong"
            message="The page hit an unexpected error. Refreshing usually fixes temporary UI issues."
            actionLabel="Reload page"
            onRetry={() => window.location.reload()}
          />
        </div>
      );
    }
    return this.props.children;
  }
}
