import axios from 'axios';

const api = axios.create({
  timeout: 180000, // 3 minutes — fallback for synchronous optimization
});

// --- Lookup endpoints ---

export const searchAirports = async (query) => {
  if (!query || query.length < 2) return [];
  const response = await api.get('/fyp/lookup/airports', {
    params: { query, limit: 20 }
  });
  return response.data;
};

export const getDestinations = async (originIcao) => {
  const response = await api.get('/fyp/lookup/destinations', {
    params: { origin: originIcao }
  });
  return response.data;
};

export const getAirlines = async (originIcao, destIcao) => {
  const response = await api.get('/fyp/lookup/airlines', {
    params: { origin: originIcao, destination: destIcao }
  });
  return response.data;
};

// --- Route endpoints ---

export const fetchRoute = async (departureAirport, destinationAirport, airline, departureTime) => {
  const response = await api.get('/fyp/route', {
    params: { departureAirport, destinationAirport, airline, departureTime }
  });
  return response.data;
};

/**
 * Synchronous optimization (fallback when SSE fails).
 */
export const optimizeRoute = async (originalRoute, departureTime, cruiseAltitudeFt = 35000, algorithm = 'NSGA-II') => {
  const response = await api.post('/fyp/routes/optimize', {
    originalRoute,
    departureTime,
    cruiseAltitudeFt,
    algorithm
  });
  return response.data;
};

/**
 * SSE streaming optimization — sends progress events in real-time.
 * Returns an AbortController for cancellation.
 *
 * @param {Object} requestBody - { originalRoute, departureTime, cruiseAltitudeFt, algorithm }
 * @param {Function} onProgress - Called with { phase, message, current, total }
 * @param {Function} onResult - Called with the final OptimizeResponse
 * @param {Function} onError - Called on error
 * @returns {AbortController} - Call .abort() to cancel
 */
export const optimizeRouteSSE = (requestBody, onProgress, onResult, onError) => {
  const controller = new AbortController();

  fetch('/fyp/routes/optimize/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(requestBody),
    signal: controller.signal
  })
    .then(async (response) => {
      if (!response.ok) {
        throw new Error(`Server returned HTTP ${response.status}`);
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });

        // Parse SSE events: "event: name\ndata: json\n\n"
        const parts = buffer.split('\n\n');
        buffer = parts.pop(); // keep incomplete part

        for (const part of parts) {
          if (!part.trim()) continue;
          const lines = part.split('\n');
          let eventName = '';
          let data = '';

          for (const line of lines) {
            if (line.startsWith('event:')) {
              eventName = line.slice(6).trim();
            } else if (line.startsWith('data:')) {
              data = line.slice(5).trim();
            }
          }

          if (!data) continue;

          try {
            const parsed = JSON.parse(data);
            if (eventName === 'progress') {
              onProgress(parsed);
            } else if (eventName === 'result') {
              onResult(parsed);
            } else if (eventName === 'error') {
              onError(new Error(parsed.message || 'Optimization failed'));
            }
          } catch (parseErr) {
            console.warn('Failed to parse SSE data:', data, parseErr);
          }
        }
      }
    })
    .catch((err) => {
      if (err.name !== 'AbortError') {
        onError(err);
      }
    });

  return controller;
};

export default api;
