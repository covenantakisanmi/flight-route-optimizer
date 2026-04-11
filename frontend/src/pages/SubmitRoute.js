import React, { useState } from 'react';
import { Container, Form, Button, Card, Alert, Spinner, Row, Col } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { FaFileAlt, FaClock } from 'react-icons/fa';
import axios from 'axios';

const SubmitRoute = () => {
  const [routeString, setRouteString] = useState('');
  const [departureTime, setDepartureTime] = useState('');
  const [errorMessage, setErrorMessage] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrorMessage(null);

    if (!routeString.trim()) {
      setErrorMessage('Please enter a route string.');
      return;
    }

    if (!departureTime) {
      setErrorMessage('Please select a departure time.');
      return;
    }

    setIsLoading(true);
    try {
      const response = await axios.get('/fyp/route-string', {
        params: {
          routeString: routeString.trim(),
          departureTime
        }
      });

      if (response.data) {
        navigate('/view-route', {
          state: {
            routeDetails: response.data,
            departureTime
          }
        });
      } else {
        setErrorMessage('No route data returned. Please check your route string.');
      }
    } catch (error) {
      console.error('Error submitting route:', error);
      if (error.response?.status === 400) {
        setErrorMessage('Invalid route string format. Please check and try again.');
      } else {
        setErrorMessage('Failed to process route string. Please try again.');
      }
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <Container className="select-route-container">
      <Card className="p-4 shadow-lg">
        <Card.Body>
          <h2 className="text-center mb-4">Submit Route String</h2>

          {errorMessage && (
            <Alert variant="danger" dismissible onClose={() => setErrorMessage(null)}>
              {errorMessage}
            </Alert>
          )}

          <Alert variant="info" className="mb-3">
            <strong>Route String Format:</strong> Enter waypoints separated by spaces.
            <br />
            <small className="text-muted">
              Example: <code>KATL SHINE FETAL FRAWG KJFK</code> — use ICAO airport codes for departure/destination and fix names for intermediate waypoints.
            </small>
          </Alert>

          <Form onSubmit={handleSubmit}>
            <Row>
              <Col md={12}>
                <Form.Group controlId="routeString" className="mb-3">
                  <Form.Label><FaFileAlt className="me-2" />Route String</Form.Label>
                  <Form.Control
                    as="textarea"
                    rows={3}
                    value={routeString}
                    onChange={(e) => setRouteString(e.target.value)}
                    placeholder="e.g. KATL SHINE FETAL FRAWG KJFK"
                  />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="departureTime" className="mb-3">
                  <Form.Label><FaClock className="me-2" />Departure Time</Form.Label>
                  <Form.Control
                    type="time"
                    value={departureTime}
                    onChange={(e) => setDepartureTime(e.target.value)}
                  />
                </Form.Group>
              </Col>
            </Row>
            <Button variant="primary" type="submit" className="w-100" disabled={isLoading}>
              {isLoading ? (
                <>
                  Processing Route <Spinner animation="border" size="sm" className="ms-2" />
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

export default SubmitRoute;
