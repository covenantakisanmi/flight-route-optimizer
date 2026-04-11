import React, { useState, useCallback, useEffect } from 'react';
import { Container, Form, Button, Row, Col, Card, Alert, Spinner } from 'react-bootstrap';
import Select from 'react-select';
import { useNavigate } from 'react-router-dom';
import { FaPlaneDeparture, FaPlaneArrival, FaPlane, FaClock } from 'react-icons/fa';
import { searchAirports, getDestinations, getAirlines, fetchRoute } from '../services/api';
import { useRoute } from '../context/RouteContext';
import './SelectRoute.css';

let debounceTimer = null;

const SelectRoute = () => {
  const { dispatch } = useRoute();
  const navigate = useNavigate();

  const [departureAirport, setDepartureAirport] = useState(null);
  const [destinationAirport, setDestinationAirport] = useState(null);
  const [airline, setAirline] = useState(null);
  const [departureTime, setDepartureTime] = useState('');
  const [cruiseAltitude, setCruiseAltitude] = useState(35000);

  const [airportOptions, setAirportOptions] = useState([]);
  const [destOptions, setDestOptions] = useState([]);
  const [airlineOptions, setAirlineOptions] = useState([]);

  const [loadingAirports, setLoadingAirports] = useState(false);
  const [loadingDest, setLoadingDest] = useState(false);
  const [loadingAirlines, setLoadingAirlines] = useState(false);

  const [errorMessage, setErrorMessage] = useState(null);
  const [isLoading, setIsLoading] = useState(false);

  // Debounced airport search
  const handleAirportSearch = useCallback((inputValue) => {
    clearTimeout(debounceTimer);
    if (!inputValue || inputValue.length < 2) {
      setAirportOptions([]);
      return;
    }
    debounceTimer = setTimeout(async () => {
      setLoadingAirports(true);
      try {
        const results = await searchAirports(inputValue);
        setAirportOptions(results.map(a => ({
          value: a.icao,
          label: `${a.name} (${a.icao}${a.iata ? '/' + a.iata : ''})`,
          data: a
        })));
      } catch (e) {
        console.error('Airport search failed:', e);
      } finally {
        setLoadingAirports(false);
      }
    }, 300);
  }, []);

  // Load destinations when departure changes
  useEffect(() => {
    if (!departureAirport) {
      setDestOptions([]);
      return;
    }
    setLoadingDest(true);
    getDestinations(departureAirport.value)
      .then(results => {
        setDestOptions(results.map(a => ({
          value: a.icao,
          label: `${a.name} (${a.icao}${a.iata ? '/' + a.iata : ''})`,
          data: a
        })));
      })
      .catch(e => console.error('Destinations fetch failed:', e))
      .finally(() => setLoadingDest(false));
  }, [departureAirport]);

  // Load airlines when both airports selected
  useEffect(() => {
    if (!departureAirport || !destinationAirport) {
      setAirlineOptions([]);
      return;
    }
    setLoadingAirlines(true);
    getAirlines(departureAirport.value, destinationAirport.value)
      .then(results => {
        setAirlineOptions(results.map(a => ({
          value: a.icao,
          label: `${a.name} (${a.icao}${a.iata ? '/' + a.iata : ''})`,
          data: a
        })));
      })
      .catch(e => console.error('Airlines fetch failed:', e))
      .finally(() => setLoadingAirlines(false));
  }, [departureAirport, destinationAirport]);

  const handleDepartureChange = (selected) => {
    setDepartureAirport(selected);
    setDestinationAirport(null);
    setAirline(null);
    dispatch({ type: 'SET_DEPARTURE', payload: selected?.data });
  };

  const handleDestinationChange = (selected) => {
    setDestinationAirport(selected);
    setAirline(null);
    dispatch({ type: 'SET_DESTINATION', payload: selected?.data });
  };

  const handleAirlineChange = (selected) => {
    setAirline(selected);
    dispatch({ type: 'SET_AIRLINE', payload: selected?.data });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrorMessage(null);

    if (!departureAirport || !destinationAirport || !airline || !departureTime) {
      setErrorMessage("Please fill in all fields.");
      return;
    }

    setIsLoading(true);
    dispatch({ type: 'SET_LOADING', payload: true });
    dispatch({ type: 'SET_CRUISE_ALTITUDE', payload: cruiseAltitude });
    dispatch({ type: 'SET_DEPARTURE_TIME', payload: departureTime });

    try {
      const routeData = await fetchRoute(
        departureAirport.value,
        destinationAirport.value,
        airline.value,
        departureTime
      );

      if (routeData) {
        dispatch({ type: 'SET_ORIGINAL_ROUTE', payload: routeData });
        navigate('/view-route', {
          state: {
            departureAirport: departureAirport.value,
            destinationAirport: destinationAirport.value,
            airline: airline.value,
            departureTime,
            cruiseAltitudeFt: cruiseAltitude,
            routeDetails: routeData
          }
        });
      } else {
        setErrorMessage("No route found for the selected airports and airline.");
      }
    } catch (error) {
      console.error("Error fetching flight data:", error);
      if (error.response?.status === 404) {
        setErrorMessage("No recent flights found for this airline on this route (checked last 7 days). Try a different airline.");
      } else if (error.response?.status === 502) {
        setErrorMessage("Flight data service temporarily unavailable. Please try again in a moment.");
      } else if (error.response?.status === 500) {
        setErrorMessage("Server error while fetching route. Please try again.");
      } else {
        setErrorMessage("Could not fetch route data. Please check your selection and try again.");
      }
    } finally {
      setIsLoading(false);
      dispatch({ type: 'SET_LOADING', payload: false });
    }
  };

  return (
    <Container className="select-route-container">
      <Card className="p-4 shadow-lg">
        <Card.Body>
          <h2 className="text-center mb-4">Select Route</h2>
          {errorMessage && <Alert variant="danger" dismissible onClose={() => setErrorMessage(null)}>{errorMessage}</Alert>}
          <Form onSubmit={handleSubmit}>
            <Row>
              <Col md={6}>
                <Form.Group controlId="departureAirport" className="mb-3">
                  <Form.Label><FaPlaneDeparture className="me-2"/>Departure Airport</Form.Label>
                  <Select
                    options={airportOptions}
                    value={departureAirport}
                    onChange={handleDepartureChange}
                    onInputChange={handleAirportSearch}
                    placeholder="Type to search airports..."
                    isSearchable
                    isLoading={loadingAirports}
                    noOptionsMessage={({ inputValue }) =>
                      inputValue.length < 2 ? 'Type at least 2 characters...' : 'No airports found'
                    }
                  />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="destinationAirport" className="mb-3">
                  <Form.Label><FaPlaneArrival className="me-2"/>Destination Airport</Form.Label>
                  <Select
                    options={destOptions}
                    value={destinationAirport}
                    onChange={handleDestinationChange}
                    placeholder={departureAirport ? "Select destination..." : "Select departure first"}
                    isSearchable
                    isDisabled={!departureAirport}
                    isLoading={loadingDest}
                    noOptionsMessage={() => loadingDest ? 'Loading...' : 'No destinations available'}
                  />
                </Form.Group>
              </Col>
              <Col md={4}>
                <Form.Group controlId="airline" className="mb-3">
                  <Form.Label><FaPlane className="me-2"/>Airline</Form.Label>
                  <Select
                    options={airlineOptions}
                    value={airline}
                    onChange={handleAirlineChange}
                    placeholder={destinationAirport ? "Select airline..." : "Select destination first"}
                    isDisabled={!destinationAirport}
                    isLoading={loadingAirlines}
                    noOptionsMessage={() => loadingAirlines ? 'Loading...' : 'No airlines on this route'}
                  />
                </Form.Group>
              </Col>
              <Col md={4}>
                <Form.Group controlId="departureTime" className="mb-3">
                  <Form.Label><FaClock className="me-2"/>Departure Time</Form.Label>
                  <Form.Control
                    type="time"
                    value={departureTime}
                    onChange={(e) => setDepartureTime(e.target.value)}
                  />
                </Form.Group>
              </Col>
              <Col md={4}>
                <Form.Group controlId="cruiseAltitude" className="mb-3">
                  <Form.Label>Cruise Altitude: {cruiseAltitude.toLocaleString()} ft</Form.Label>
                  <Form.Range
                    min={25000}
                    max={45000}
                    step={1000}
                    value={cruiseAltitude}
                    onChange={(e) => setCruiseAltitude(parseInt(e.target.value))}
                  />
                  <div className="d-flex justify-content-between">
                    <small className="text-muted">25,000 ft</small>
                    <small className="text-muted">45,000 ft</small>
                  </div>
                </Form.Group>
              </Col>
            </Row>
            <Button variant="primary" type="submit" className="w-100" disabled={isLoading}>
              {isLoading ? (
                <>
                  Fetching Route <Spinner animation="border" size="sm" className="ms-2" />
                </>
              ) : (
                'View Route'
              )}
            </Button>
          </Form>
        </Card.Body>
      </Card>
    </Container>
  );
};

export default SelectRoute;
