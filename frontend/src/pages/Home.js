import React from 'react';
import { Container, Row, Col, Card, Button } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { FaPlaneDeparture, FaRoute } from 'react-icons/fa';
import "./Home.css"

const HomePage = () => {
  const navigate = useNavigate();

  return (
    <div className="container-custom">
      <Container>
        <div className="jumbotron-custom mt-5 p-5">
          <h1>Flight Route Optimization Engine</h1>
          <p><i>Prioritizing Passenger Comfort</i></p>
        </div>
        <Row className="mt-4">
          <Col md={6} className="mb-4">
            <Card className="card-custom">
              <Card.Body>
                <Card.Title>
                  <FaPlaneDeparture className="me-2" />
                  Select Route
                </Card.Title>
                <Card.Text>
                  Select a predefined route by a specific airline to be optimized for turbulence avoidance.
                </Card.Text>
                <Button variant="primary" className="button-custom w-100" onClick={() => navigate('/select-route')}>
                  Select Route
                </Button>
              </Card.Body>
            </Card>
          </Col>
          <Col md={6} className="mb-4">
            <Card className="card-custom">
              <Card.Body>
                <Card.Title>
                  <FaRoute className="me-2" />
                  Submit Route String
                </Card.Title>
                <Card.Text>
                  Have a route string? Submit it directly to optimize for adverse weather conditions.
                </Card.Text>
                <Button variant="primary" className="button-custom w-100" onClick={() => navigate('/submit-route')}>
                  Submit Route
                </Button>
              </Card.Body>
            </Card>
          </Col>
        </Row>
      </Container>
    </div>
  );
};

export default HomePage;
