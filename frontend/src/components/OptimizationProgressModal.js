import React from 'react';
import { Modal, ProgressBar, Spinner, Button } from 'react-bootstrap';
import { FaCheck, FaCircle } from 'react-icons/fa';

const StepIcon = ({ status }) => {
  if (status === 'complete') return <FaCheck className="text-success" size={18} />;
  if (status === 'active') return <Spinner animation="border" size="sm" variant="primary" />;
  return <FaCircle className="text-muted" size={10} style={{ opacity: 0.3 }} />;
};

const OptimizationProgressModal = ({ show, steps, onCancel }) => {
  const activeStep = steps.find(s => s.status === 'active');
  const completedCount = steps.filter(s => s.status === 'complete').length;
  const overallProgress = Math.round((completedCount / steps.length) * 100);

  return (
    <Modal show={show} backdrop="static" keyboard={false} centered size="lg">
      <Modal.Header>
        <Modal.Title>
          <Spinner animation="grow" size="sm" variant="primary" className="me-2" />
          Optimizing Route
        </Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <div className="mb-4">
          <ProgressBar
            now={overallProgress}
            label={`${overallProgress}%`}
            animated
            striped
            variant="primary"
            style={{ height: '24px' }}
          />
        </div>

        <div className="d-flex flex-column gap-3">
          {steps.map((step, index) => (
            <div
              key={step.phase}
              className={`d-flex align-items-start gap-3 p-2 rounded ${
                step.status === 'active' ? 'bg-light border border-primary' :
                step.status === 'complete' ? '' : ''
              }`}
              style={{
                opacity: step.status === 'pending' ? 0.4 : 1,
                transition: 'all 0.3s ease'
              }}
            >
              <div className="d-flex align-items-center justify-content-center"
                   style={{ width: 28, minWidth: 28, height: 28 }}>
                <StepIcon status={step.status} />
              </div>
              <div className="flex-grow-1">
                <div className={`fw-${step.status === 'active' ? 'bold' : 'normal'}`}>
                  {step.label}
                </div>
                {step.status === 'active' && step.detail && (
                  <small className="text-muted">{step.detail}</small>
                )}
                {step.status === 'active' && step.current > 0 && step.total > 0 && (
                  <div className="mt-1">
                    <ProgressBar
                      now={Math.round((step.current / step.total) * 100)}
                      label={`${step.current} / ${step.total}`}
                      variant="info"
                      style={{ height: '16px', fontSize: '0.7rem' }}
                    />
                  </div>
                )}
              </div>
            </div>
          ))}
        </div>

        <div className="text-center text-muted mt-3">
          <small>This may take up to 2 minutes depending on route complexity</small>
        </div>
      </Modal.Body>
      <Modal.Footer>
        <Button variant="outline-secondary" onClick={onCancel}>
          Cancel
        </Button>
      </Modal.Footer>
    </Modal>
  );
};

export default OptimizationProgressModal;
