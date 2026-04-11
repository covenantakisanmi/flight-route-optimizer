import React from 'react';
import { MapContainer, TileLayer, Polyline, CircleMarker, Tooltip } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

const getSeverityColor = (severity) => {
  if (severity >= 80) return '#dc3545';
  if (severity >= 50) return '#fd7e14';
  if (severity >= 20) return '#ffc107';
  return '#198754';
};

const hasValidCoords = (f) => f.latitude != null && f.longitude != null;

const RouteMap = ({ fixes, optimizedFixes, height = '450px', onWaypointClick }) => {
  if (!fixes || fixes.length === 0) return null;

  // Filter out waypoints with null coordinates (e.g. unresolved NAT track points)
  const validFixes = fixes.filter(hasValidCoords);
  const validOptimizedFixes = optimizedFixes ? optimizedFixes.filter(hasValidCoords) : null;

  if (validFixes.length === 0) return null;

  const positions = validFixes.map(f => [f.latitude, f.longitude]);

  const lats = validFixes.map(f => f.latitude);
  const lons = validFixes.map(f => f.longitude);

  if (validOptimizedFixes) {
    lats.push(...validOptimizedFixes.map(f => f.latitude));
    lons.push(...validOptimizedFixes.map(f => f.longitude));
  }

  const center = [
    (Math.min(...lats) + Math.max(...lats)) / 2,
    (Math.min(...lons) + Math.max(...lons)) / 2
  ];

  const optimizedPositions = validOptimizedFixes
    ? validOptimizedFixes.map(f => [f.latitude, f.longitude])
    : null;

  return (
    <div style={{ height, width: '100%', borderRadius: '8px', overflow: 'hidden', marginBottom: '1rem' }}>
      <MapContainer
        center={center}
        zoom={5}
        style={{ height: '100%', width: '100%' }}
        scrollWheelZoom={true}
      >
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />

        {/* Original route */}
        <Polyline
          positions={positions}
          pathOptions={{ color: optimizedPositions ? '#dc3545' : '#0d6efd', weight: 3, opacity: 0.8, dashArray: optimizedPositions ? '10 5' : null }}
        />
        {validFixes.map((fix, i) => (
          <CircleMarker
            key={`orig-${i}`}
            center={[fix.latitude, fix.longitude]}
            radius={fix.type?.includes('Airport') ? 8 : 5}
            pathOptions={{
              color: optimizedPositions ? '#dc3545' : '#0d6efd',
              fillColor: optimizedPositions ? '#dc3545' : '#0d6efd',
              fillOpacity: 0.8
            }}
            eventHandlers={onWaypointClick ? { click: () => onWaypointClick(fix) } : {}}
          >
            <Tooltip direction="top" offset={[0, -5]}>
              <strong>{fix.name}</strong><br />
              {fix.type}
              {fix.distance_this_leg > 0 && <><br />{fix.distance_this_leg} km</>}
            </Tooltip>
          </CircleMarker>
        ))}

        {/* Optimized route overlay */}
        {optimizedPositions && (
          <>
            <Polyline
              positions={optimizedPositions}
              pathOptions={{ color: '#198754', weight: 3, opacity: 0.9 }}
            />
            {validOptimizedFixes.map((fix, i) => {
              const severity = fix.turbulence_severity ?? fix.turbulenceSeverity ?? 0;
              const hasTurbData = severity > 0;
              return (
                <CircleMarker
                  key={`opt-${i}`}
                  center={[fix.latitude, fix.longitude]}
                  radius={fix.type?.includes('Airport') ? 8 : 5}
                  pathOptions={{
                    color: hasTurbData ? getSeverityColor(severity) : '#198754',
                    fillColor: hasTurbData ? getSeverityColor(severity) : '#198754',
                    fillOpacity: 0.8
                  }}
                  eventHandlers={onWaypointClick ? { click: () => onWaypointClick(fix) } : {}}
                >
                  <Tooltip direction="top" offset={[0, -5]}>
                    <strong>{fix.name}</strong><br />
                    {fix.type}
                    {hasTurbData && <><br />Turbulence: {severity.toFixed(1)}%</>}
                    {(fix.distance_this_leg || fix.distanceThisLeg) > 0 && (
                      <><br />{(fix.distance_this_leg || fix.distanceThisLeg).toFixed(1)} km</>
                    )}
                  </Tooltip>
                </CircleMarker>
              );
            })}
          </>
        )}
      </MapContainer>
    </div>
  );
};

export default RouteMap;
