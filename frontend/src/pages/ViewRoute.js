import React, { useEffect, useState, useRef } from 'react';
import { Container, Card, Button, Table, Alert } from 'react-bootstrap';
import { useLocation, useNavigate } from 'react-router-dom';
import { optimizeRoute, optimizeRouteSSE } from '../services/api';
import RouteMap from '../components/RouteMap';
import OptimizationProgressModal from '../components/OptimizationProgressModal';

const INITIAL_STEPS = [
  { phase: 'CORRIDOR', label: 'Building route corridor...', status: 'pending' },
  { phase: 'FILTERING', label: 'Filtering exploration waypoints...', status: 'pending' },
  { phase: 'WEATHER', label: 'Fetching weather data...', status: 'pending' },
  { phase: 'OPTIMIZING', label: 'Running NSGA-II evolution...', status: 'pending' },
  { phase: 'PATHFINDING', label: 'Selecting optimal route...', status: 'pending' },
  { phase: 'COMPLETE', label: 'Optimization complete!', status: 'pending' },
];

const PHASE_ORDER = INITIAL_STEPS.map(s => s.phase);

const ViewRoute = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const { departureAirport, destinationAirport, airline, departureTime, cruiseAltitudeFt, routeDetails } = location.state || {};

  const [routeData, setRouteData] = useState([]);
  const [error, setError] = useState(null);
  const [showProgressModal, setShowProgressModal] = useState(false);
  const [progressSteps, setProgressSteps] = useState(INITIAL_STEPS);
  const abortControllerRef = useRef(null);

  useEffect(() => {
    if (routeDetails && routeDetails.fixes) {
      setRouteData(routeDetails.fixes);
    }
  }, [routeDetails]);

  if (!routeDetails) {
    return (
      <Container className="mt-4">
        <Alert variant="warning">
          No route data available. Please <Alert.Link onClick={() => navigate('/select-route')}>select a route</Alert.Link> first.
        </Alert>
      </Container>
    );
  }

  const updateSteps = (progressEvent) => {
    setProgressSteps(prev => prev.map(step => {
      const phaseIdx = PHASE_ORDER.indexOf(progressEvent.phase);
      const stepIdx = PHASE_ORDER.indexOf(step.phase);
      if (stepIdx < phaseIdx) {
        return { ...step, status: 'complete', detail: null, current: 0, total: 0 };
      }
      if (stepIdx === phaseIdx) {
        return {
          ...step,
          status: 'active',
          detail: progressEvent.message,
          current: progressEvent.current || 0,
          total: progressEvent.total || 0
        };
      }
      return { ...step, status: 'pending' };
    }));
  };

  const buildRequestBody = () => ({
    originalRoute: {
      routeDistance: routeDetails.route_distance,
      fixes: routeDetails.fixes.map(f => ({
        name: f.name,
        latitude: f.latitude,
        longitude: f.longitude,
        type: f.type || 'Fix',
        distanceThisLeg: f.distance_this_leg || 0,
        outboundCourse: f.outbound_course || 0,
        distanceFromOrigin: f.distance_from_origin || 0,
        distanceToDestination: f.distance_to_destination || 0,
        turbulenceSeverity: 0,
        richardsonNumber: null,
        windShearMs: null,
        scoringMethod: null
      })),
      departureAirport,
      destinationAirport
    },
    departureTime,
    cruiseAltitudeFt: cruiseAltitudeFt || 35000,
    algorithm: 'NSGA-II'
  });

  const navigateToResult = (optimizedData) => {
    navigate('/optimized-route', {
      state: {
        originalRoute: routeDetails,
        optimizedRoute: optimizedData,
        departureAirport,
        destinationAirport,
        airline,
        departureTime
      }
    });
  };

  const handleOptimize = () => {
    setError(null);
    setProgressSteps(INITIAL_STEPS.map(s => ({ ...s, status: 'pending' })));
    setShowProgressModal(true);

    const requestBody = buildRequestBody();

    // Try SSE first for real-time progress
    const controller = optimizeRouteSSE(
      requestBody,
      // onProgress
      (progressEvent) => {
        updateSteps(progressEvent);
      },
      // onResult
      (result) => {
        setShowProgressModal(false);
        navigateToResult(result);
      },
      // onError — fall back to synchronous POST
      (err) => {
        console.warn('SSE failed, falling back to synchronous optimization:', err.message);
        fallbackToSync(requestBody);
      }
    );

    abortControllerRef.current = controller;
  };

  const fallbackToSync = async (requestBody) => {
    // Show a generic "optimizing" state
    setProgressSteps(prev => prev.map((s, i) =>
      i === 0 ? { ...s, status: 'active', detail: 'Optimizing (progress updates unavailable)...' }
              : { ...s, status: 'pending' }
    ));

    try {
      const optimizedData = await optimizeRoute(
        requestBody.originalRoute,
        requestBody.departureTime,
        requestBody.cruiseAltitudeFt,
        requestBody.algorithm
      );
      setShowProgressModal(false);
      navigateToResult(optimizedData);
    } catch (fallbackErr) {
      console.error("Fallback optimization also failed:", fallbackErr);
      setShowProgressModal(false);
      if (fallbackErr.response?.data?.message) {
        setError(fallbackErr.response.data.message);
      } else {
        setError("Failed to optimize route. Please try again.");
      }
    }
  };

  const handleCancel = () => {
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
    }
    setShowProgressModal(false);
  };

  return (
    <Container className="mt-4 mb-4">
      <Card className="shadow">
        <Card.Body>
          <h3 className="mb-3">Route Details</h3>
          <div className="d-flex flex-wrap gap-3 mb-3">
            {departureAirport && <span className="badge bg-primary fs-6">From: {departureAirport}</span>}
            {destinationAirport && <span className="badge bg-primary fs-6">To: {destinationAirport}</span>}
            {airline && <span className="badge bg-secondary fs-6">Airline: {airline}</span>}
            {departureTime && <span className="badge bg-info fs-6">Departure: {departureTime}</span>}
            {routeDetails.route_distance && <span className="badge bg-dark fs-6">Distance: {routeDetails.route_distance}</span>}
          </div>

          <RouteMap fixes={routeData} />

          {error && <Alert variant="danger" dismissible onClose={() => setError(null)}>{error}</Alert>}

          <div className="table-responsive">
            <Table striped bordered hover size="sm">
              <thead className="table-dark">
                <tr>
                  <th>Name</th>
                  <th>Latitude</th>
                  <th>Longitude</th>
                  <th>Course</th>
                  <th>Leg Distance</th>
                  <th>Distance Remaining</th>
                  <th>Distance Flown</th>
                  <th>Type</th>
                </tr>
              </thead>
              <tbody>
                {routeData.map((fix, index) => (
                  <tr key={index}>
                    <td><strong>{fix.name}</strong></td>
                    <td>{fix.latitude?.toFixed(4)}</td>
                    <td>{fix.longitude?.toFixed(4)}</td>
                    <td>{fix.outbound_course?.toFixed(1)}</td>
                    <td>{fix.distance_this_leg?.toFixed(1)} km</td>
                    <td>{fix.distance_to_destination?.toFixed(1)} km</td>
                    <td>{fix.distance_from_origin?.toFixed(1)} km</td>
                    <td><span className="badge bg-secondary">{fix.type}</span></td>
                  </tr>
                ))}
              </tbody>
            </Table>
          </div>

          <Button
            variant="success"
            size="lg"
            className="w-100 mt-3"
            onClick={handleOptimize}
            disabled={showProgressModal}
          >
            Optimize for Turbulence Avoidance
          </Button>
        </Card.Body>
      </Card>

      <OptimizationProgressModal
        show={showProgressModal}
        steps={progressSteps}
        onCancel={handleCancel}
      />
    </Container>
  );
};

export default ViewRoute;
