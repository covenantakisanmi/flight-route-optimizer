import React from 'react';
import { Card, Badge } from 'react-bootstrap';

const getSeverityColor = (score) => {
  if (score >= 80) return 'danger';
  if (score >= 50) return 'warning';
  if (score >= 20) return 'info';
  return 'success';
};

const getRiInterpretation = (ri) => {
  if (ri === null || ri === undefined) return null;
  if (ri < 0) return 'Convective instability — severe turbulence likely';
  if (ri < 0.25) return 'Ri < 0.25 indicates likely Clear Air Turbulence (CAT)';
  if (ri < 1.0) return 'Marginally stable — light turbulence possible';
  return 'Stable atmosphere — smooth air expected';
};

const WaypointDetail = ({ waypoint, onClose }) => {
  if (!waypoint) return null;

  const ri = waypoint.richardson_number ?? waypoint.richardsonNumber;
  const shear = waypoint.wind_shear_ms ?? waypoint.windShearMs;
  const method = waypoint.scoring_method ?? waypoint.scoringMethod;
  const severity = waypoint.turbulence_severity ?? waypoint.turbulenceSeverity ?? 0;
  const interpretation = getRiInterpretation(ri);

  return (
    <Card
      className="shadow-lg"
      style={{
        position: 'absolute',
        top: '10px',
        right: '10px',
        zIndex: 1000,
        minWidth: '280px',
        maxWidth: '350px',
      }}
    >
      <Card.Header className="d-flex justify-content-between align-items-center bg-dark text-white">
        <strong>{waypoint.name}</strong>
        <button
          className="btn btn-sm btn-outline-light"
          onClick={onClose}
          aria-label="Close"
        >
          &times;
        </button>
      </Card.Header>
      <Card.Body className="p-3">
        <div className="mb-2">
          <small className="text-muted">Turbulence Score</small>
          <div className="d-flex align-items-center gap-2">
            <span className="fs-4 fw-bold">{typeof severity === 'number' ? severity.toFixed(1) : severity}</span>
            <Badge bg={getSeverityColor(severity)}>
              {severity >= 80 ? 'Severe' : severity >= 50 ? 'Moderate' : severity >= 20 ? 'Light' : 'Smooth'}
            </Badge>
          </div>
        </div>

        {ri !== null && ri !== undefined && (
          <div className="mb-2">
            <small className="text-muted">Richardson Number</small>
            <div className="fw-bold">
              {typeof ri === 'number' ? (Math.abs(ri) > 100 ? '> 100' : ri.toFixed(3)) : ri}
            </div>
            {interpretation && (
              <small className={`text-${getSeverityColor(severity)}`}>{interpretation}</small>
            )}
          </div>
        )}

        {shear !== null && shear !== undefined && (
          <div className="mb-2">
            <small className="text-muted">Wind Shear</small>
            <div className="fw-bold">{typeof shear === 'number' ? shear.toFixed(1) : shear} m/s</div>
          </div>
        )}

        <div className="mb-2">
          <small className="text-muted">Position</small>
          <div>{waypoint.latitude?.toFixed(4)}, {waypoint.longitude?.toFixed(4)}</div>
        </div>

        {method && (
          <div>
            <small className="text-muted">Scoring Method</small>
            <div>
              <Badge bg={method === 'RICHARDSON' ? 'primary' : method === 'SURFACE_WEATHER' ? 'warning' : 'secondary'}>
                {method}
              </Badge>
              {method === 'SURFACE_WEATHER' && (
                <small className="text-warning ms-1">Fallback — upper-air data unavailable</small>
              )}
            </div>
          </div>
        )}
      </Card.Body>
    </Card>
  );
};

export default WaypointDetail;
