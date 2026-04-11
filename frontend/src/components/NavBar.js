import React from 'react';
import { Navbar, Nav, Container } from 'react-bootstrap';
import { useNavigate, useLocation } from 'react-router-dom';
import { FaHome, FaRoute, FaPlaneDeparture, FaFileAlt } from 'react-icons/fa';

const NavBar = () => {
  const navigate = useNavigate();
  const location = useLocation();

  const isActive = (path) => location.pathname === path;

  const navItems = [
    { path: '/home', label: 'Home', icon: <FaHome className="me-1" /> },
    { path: '/select-route', label: 'Select Route', icon: <FaPlaneDeparture className="me-1" /> },
    { path: '/submit-route', label: 'Submit Route', icon: <FaFileAlt className="me-1" /> },
  ];

  return (
    <Navbar bg="dark" variant="dark" expand="lg" sticky="top">
      <Container>
        <Navbar.Brand
          style={{ cursor: 'pointer' }}
          onClick={() => navigate('/home')}
        >
          <FaRoute className="me-2" />
          Flight Route Optimizer
        </Navbar.Brand>
        <Navbar.Toggle aria-controls="main-navbar" />
        <Navbar.Collapse id="main-navbar">
          <Nav className="ms-auto">
            {navItems.map(({ path, label, icon }) => (
              <Nav.Link
                key={path}
                onClick={() => navigate(path)}
                active={isActive(path)}
                className="mx-1"
              >
                {icon}{label}
              </Nav.Link>
            ))}
          </Nav>
        </Navbar.Collapse>
      </Container>
    </Navbar>
  );
};

export default NavBar;
