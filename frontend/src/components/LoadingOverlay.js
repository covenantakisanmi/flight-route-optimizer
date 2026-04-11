import React from 'react';
import { Spinner } from 'react-bootstrap';

const LoadingOverlay = ({ message = 'Loading...' }) => (
  <div
    style={{
      position: 'fixed',
      top: 0,
      left: 0,
      right: 0,
      bottom: 0,
      backgroundColor: 'rgba(0, 0, 0, 0.6)',
      display: 'flex',
      flexDirection: 'column',
      alignItems: 'center',
      justifyContent: 'center',
      zIndex: 9999,
    }}
  >
    <Spinner animation="border" variant="light" style={{ width: '3rem', height: '3rem' }} />
    <div className="text-white mt-3 fs-5">{message}</div>
  </div>
);

export default LoadingOverlay;
