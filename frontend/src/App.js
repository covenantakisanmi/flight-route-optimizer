import React from 'react';
import { Route, Routes, useLocation } from 'react-router-dom';
import { RouteProvider } from './context/RouteContext';
import 'bootstrap/dist/css/bootstrap.min.css';
import './index.css';
import './pages/SelectRoute.css';
import Home from './pages/Home';
import SelectRoute from './pages/SelectRoute';
import SubmitRoute from './pages/SubmitRoute';
import ViewRoute from './pages/ViewRoute';
import OptimizedRoute from './pages/OptimizedRoute';
import NavBar from './components/NavBar';

const AppContent = () => {
  const location = useLocation();
  return (
    <div>
      {location.pathname !== "/" && <NavBar />}
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/home" element={<Home />} />
        <Route path="/select-route" element={<SelectRoute />} />
        <Route path="/submit-route" element={<SubmitRoute />} />
        <Route path="/view-route" element={<ViewRoute />} />
        <Route path="/optimized-route" element={<OptimizedRoute />} />
      </Routes>
    </div>
  );
};

const App = () => (
  <RouteProvider>
    <AppContent />
  </RouteProvider>
);

export default App;
