import React, { createContext, useContext, useReducer } from 'react';

const RouteContext = createContext();

const initialState = {
  departure: null,       // { icao, iata, name, ... }
  destination: null,
  airline: null,
  departureTime: '',
  cruiseAltitudeFt: 35000,
  originalRoute: null,
  optimizedRoute: null,
  paretoFrontier: [],
  selectedParetoIndex: null,
  loading: false,
  error: null,
};

function routeReducer(state, action) {
  switch (action.type) {
    case 'SET_DEPARTURE':
      return { ...state, departure: action.payload, destination: null, airline: null, error: null };
    case 'SET_DESTINATION':
      return { ...state, destination: action.payload, airline: null, error: null };
    case 'SET_AIRLINE':
      return { ...state, airline: action.payload, error: null };
    case 'SET_DEPARTURE_TIME':
      return { ...state, departureTime: action.payload };
    case 'SET_CRUISE_ALTITUDE':
      return { ...state, cruiseAltitudeFt: action.payload };
    case 'SET_ORIGINAL_ROUTE':
      return { ...state, originalRoute: action.payload, optimizedRoute: null, paretoFrontier: [], error: null };
    case 'SET_OPTIMIZED_ROUTE':
      return {
        ...state,
        optimizedRoute: action.payload.route,
        paretoFrontier: action.payload.paretoFrontier || [],
      };
    case 'SELECT_PARETO':
      return { ...state, selectedParetoIndex: action.payload };
    case 'SET_LOADING':
      return { ...state, loading: action.payload };
    case 'SET_ERROR':
      return { ...state, error: action.payload, loading: false };
    case 'RESET':
      return initialState;
    default:
      return state;
  }
}

export function RouteProvider({ children }) {
  const [state, dispatch] = useReducer(routeReducer, initialState);
  return (
    <RouteContext.Provider value={{ state, dispatch }}>
      {children}
    </RouteContext.Provider>
  );
}

export function useRoute() {
  const context = useContext(RouteContext);
  if (!context) throw new Error('useRoute must be used within RouteProvider');
  return context;
}
