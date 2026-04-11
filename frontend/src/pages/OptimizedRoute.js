import React, { useState } from 'react';
import { Container, Card, Table, Row, Col, Alert, Badge } from 'react-bootstrap';
import { useLocation, useNavigate } from 'react-router-dom';
import { ScatterChart, Scatter, XAxis, YAxis, CartesianGrid, Tooltip as RechartsTooltip, ResponsiveContainer, ZAxis } from 'recharts';
import RouteMap from '../components/RouteMap';
import WaypointDetail from '../components/WaypointDetail';

const MetricCard = ({ label, original, optimized, unit, lowerIsBetter = true }) => {
  const origNum = typeof original === 'number' ? original : parseFloat(original);
  const optNum = typeof optimized === 'number' ? optimized : parseFloat(optimized);
  const canCompare = !isNaN(origNum) && !isNaN(optNum);
  const improved = canCompare && (lowerIsBetter ? optNum < origNum : optNum > origNum);
  const variant = canCompare ? (improved ? 'success' : optNum === origNum ? 'secondary' : 'warning') : 'secondary';
  return (
    <Col md={4} className="mb-3">
      <Card className={`text-center border-${variant}`}>
        <Card.Body>
          <Card.Title className="fs-6 text-muted">{label}</Card.Title>
          <div className="d-flex justify-content-center align-items-center gap-3">
            <div>
              <small className="text-muted">Original</small>
              <div className="fs-5">{original}{unit}</div>
            </div>
            <div className="fs-4">&rarr;</div>
            <div>
              <small className="text-muted">Optimized</small>
              <div className={`fs-5 fw-bold text-${variant}`}>{optimized}{unit}</div>
            </div>
          </div>
        </Card.Body>
      </Card>
    </Col>
  );
};

const OptimizedRoute = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const { originalRoute, optimizedRoute, departureAirport, destinationAirport } = location.state || {};

  const [selectedWaypoint, setSelectedWaypoint] = useState(null);
  const [selectedParetoIndex, setSelectedParetoIndex] = useState(null);

  if (!optimizedRoute) {
    return (
      <Container className="mt-4">
        <Alert variant="warning">
          No optimized route data. Please <Alert.Link onClick={() => navigate('/select-route')}>select a route</Alert.Link> first.
        </Alert>
      </Container>
    );
  }

  const optimizedData = typeof optimizedRoute === 'string' ? JSON.parse(optimizedRoute) : optimizedRoute;
  const fixes = optimizedData.fixes || [];
  const paretoFrontier = optimizedData.paretoFrontier || [];
  const metrics = optimizedData.metrics || {};

  const originalFixes = originalRoute?.fixes || [];
  const originalDistance = originalRoute?.route_distance || 'N/A';
  const optimizedDistance = optimizedData.routeDistance || optimizedData.route_distance || 'N/A';

  // Build Pareto chart data
  const paretoData = paretoFrontier.map((p, i) => ({
    x: p.distanceNm || p.distance_nm,
    y: p.turbulence,
    z: p.waypointCount || p.waypoint_count || 5,
    recommended: p.recommended,
    index: i,
    name: p.recommended ? 'Recommended' : `Solution ${i + 1}`
  }));

  // If we have a Pareto solution selected, use its fixes
  const displayFixes = (selectedParetoIndex !== null && paretoFrontier[selectedParetoIndex]?.fixes)
    ? paretoFrontier[selectedParetoIndex].fixes
    : fixes;

  return (
    <Container className="mt-4 mb-4">
      {/* Comparison Metrics */}
      <Card className="shadow mb-4">
        <Card.Body>
          <h3 className="mb-3">
            Optimization Results
            <Badge bg="success" className="ms-2 fs-6">Complete</Badge>
            {metrics.algorithm && (
              <Badge bg="info" className="ms-2 fs-6">{metrics.algorithm}</Badge>
            )}
          </h3>

          <div className="d-flex flex-wrap gap-2 mb-3">
            {departureAirport && <Badge bg="primary" className="fs-6">From: {departureAirport}</Badge>}
            {destinationAirport && <Badge bg="primary" className="fs-6">To: {destinationAirport}</Badge>}
            {metrics.runtimeMs && <Badge bg="dark" className="fs-6">Runtime: {(metrics.runtimeMs / 1000).toFixed(1)}s</Badge>}
          </div>

          <Row>
            <MetricCard
              label="Waypoints"
              original={originalFixes.length}
              optimized={displayFixes.length}
              unit=""
              lowerIsBetter={false}
            />
            <MetricCard
              label="Severe Waypoints"
              original="--"
              optimized={optimizedData.severeWaypoints || optimizedData.amountOfSevereWaypoints || 0}
              unit=""
            />
            <MetricCard
              label="Avg Turbulence"
              original="--"
              optimized={typeof optimizedData.avgSeverity === 'number'
                ? optimizedData.avgSeverity.toFixed(1)
                : typeof optimizedData.averageSeverity === 'number'
                  ? optimizedData.averageSeverity.toFixed(1)
                  : '--'}
              unit="%"
            />
          </Row>

          <Row className="mt-2">
            <Col md={6}>
              <div className="p-2 bg-light rounded">
                <small className="text-muted">Original Distance:</small> <strong>{originalDistance}</strong>
              </div>
            </Col>
            <Col md={6}>
              <div className="p-2 bg-light rounded">
                <small className="text-muted">Optimized Distance:</small> <strong>{optimizedDistance}</strong>
              </div>
            </Col>
          </Row>
        </Card.Body>
      </Card>

      {/* Pareto Frontier Scatter Plot */}
      {paretoData.length > 0 && (
        <Card className="shadow mb-4">
          <Card.Body>
            <h5 className="mb-3">Pareto Frontier — Trade-off Analysis</h5>
            <p className="text-muted mb-3">
              Click a point to view that route alternative. Larger dots = more waypoints.
            </p>
            <ResponsiveContainer width="100%" height={350}>
              <ScatterChart margin={{ top: 10, right: 30, bottom: 20, left: 20 }}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="x" name="Distance (NM)" unit=" NM" type="number"
                  label={{ value: 'Distance (NM)', position: 'insideBottom', offset: -10 }} />
                <YAxis dataKey="y" name="Turbulence" unit="%" type="number"
                  label={{ value: 'Avg Turbulence (%)', angle: -90, position: 'insideLeft' }} />
                <ZAxis dataKey="z" range={[50, 400]} name="Waypoints" />
                <RechartsTooltip
                  content={({ payload }) => {
                    if (!payload || !payload[0]) return null;
                    const d = payload[0].payload;
                    return (
                      <div className="bg-white p-2 border rounded shadow-sm">
                        <strong>{d.name}</strong><br />
                        Distance: {d.x?.toFixed(0)} NM<br />
                        Turbulence: {d.y?.toFixed(1)}%<br />
                        Waypoints: {d.z}
                      </div>
                    );
                  }}
                />
                <Scatter
                  data={paretoData.filter(d => !d.recommended)}
                  fill="#0d6efd"
                  onClick={(data) => setSelectedParetoIndex(data.index)}
                  cursor="pointer"
                />
                <Scatter
                  data={paretoData.filter(d => d.recommended)}
                  fill="#198754"
                  shape="star"
                  onClick={(data) => setSelectedParetoIndex(data.index)}
                  cursor="pointer"
                />
              </ScatterChart>
            </ResponsiveContainer>
          </Card.Body>
        </Card>
      )}

      {/* Map with both routes */}
      <Card className="shadow mb-4">
        <Card.Body>
          <h5 className="mb-3">Route Comparison Map</h5>
          <div className="d-flex gap-3 mb-2">
            <span><span style={{color: '#dc3545'}}>---</span> Original Route</span>
            <span><span style={{color: '#198754'}}>---</span> Optimized Route</span>
          </div>
          <div style={{ position: 'relative' }}>
            <RouteMap
              fixes={originalFixes}
              optimizedFixes={displayFixes}
              height="500px"
              onWaypointClick={setSelectedWaypoint}
            />
            <WaypointDetail
              waypoint={selectedWaypoint}
              onClose={() => setSelectedWaypoint(null)}
            />
          </div>
        </Card.Body>
      </Card>

      {/* Optimized Route Table */}
      <Card className="shadow">
        <Card.Body>
          <h5 className="mb-3">Optimized Route Waypoints</h5>
          <div className="table-responsive">
            <Table striped bordered hover size="sm">
              <thead className="table-dark">
                <tr>
                  <th>Name</th>
                  <th>Latitude</th>
                  <th>Longitude</th>
                  <th>Turbulence</th>
                  <th>Ri</th>
                  <th>Scoring</th>
                  <th>Leg Distance</th>
                  <th>Type</th>
                </tr>
              </thead>
              <tbody>
                {displayFixes.map((fix, index) => {
                  const severity = fix.turbulence_severity ?? fix.turbulenceSeverity ?? 0;
                  const ri = fix.richardson_number ?? fix.richardsonNumber;
                  const method = fix.scoring_method ?? fix.scoringMethod;
                  const legDist = fix.distance_this_leg ?? fix.distanceThisLeg ?? 0;
                  return (
                    <tr
                      key={index}
                      onClick={() => setSelectedWaypoint(fix)}
                      style={{ cursor: 'pointer' }}
                      className={severity > 75 ? 'table-danger' : severity > 50 ? 'table-warning' : ''}
                    >
                      <td><strong>{fix.name}</strong></td>
                      <td>{fix.latitude?.toFixed(4)}</td>
                      <td>{fix.longitude?.toFixed(4)}</td>
                      <td>
                        <Badge bg={severity >= 80 ? 'danger' : severity >= 50 ? 'warning' : severity >= 20 ? 'info' : 'success'}>
                          {typeof severity === 'number' ? severity.toFixed(1) : severity}%
                        </Badge>
                      </td>
                      <td>{ri !== null && ri !== undefined ? (Math.abs(ri) > 100 ? '>100' : Number(ri).toFixed(3)) : '--'}</td>
                      <td>
                        {method && (
                          <Badge bg={method === 'RICHARDSON' ? 'primary' : 'secondary'} className="text-truncate" style={{maxWidth: '100px'}}>
                            {method}
                          </Badge>
                        )}
                      </td>
                      <td>{typeof legDist === 'number' ? legDist.toFixed(1) : legDist} km</td>
                      <td><Badge bg="secondary">{fix.type}</Badge></td>
                    </tr>
                  );
                })}
              </tbody>
            </Table>
          </div>
        </Card.Body>
      </Card>
    </Container>
  );
};

export default OptimizedRoute;
