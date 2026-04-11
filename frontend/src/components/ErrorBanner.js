import React from 'react';
import { Alert } from 'react-bootstrap';

const ErrorBanner = ({ error, onDismiss }) => {
  if (!error) return null;
  return (
    <Alert variant="danger" dismissible onClose={onDismiss} className="m-3">
      {error}
    </Alert>
  );
};

export default ErrorBanner;
