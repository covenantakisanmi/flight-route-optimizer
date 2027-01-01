# Flight Route Optimizer

This was my capstone project — a full-stack web app that takes a real airline flight route and tries to find a smoother alternative by avoiding areas of turbulence.

The idea is pretty simple: you pick a departure airport, destination, and airline, and the app pulls the actual flight plan from FlightAware. Then it grabs upper-air weather data along the route, calculates turbulence risk at each waypoint using Richardson number physics, and runs an optimization algorithm (NSGA-II) to suggest a route that trades off less turbulence for minimal extra distance.

## Tech Stack

**Backend**
- Java 17 / Spring Boot 3.2.5
- NSGA-II multi-objective optimizer + A* pathfinding
- Richardson number-based turbulence scoring from upper-air wind shear and temperature gradients

**Frontend**
- React 18 with React-Bootstrap
- Leaflet for interactive route maps
- Server-Sent Events for real-time optimization progress

**External APIs**
- [FlightAware AeroAPI](https://flightaware.com/aeroapi/) — real flight routes
- [Open-Meteo](https://open-meteo.com/) — upper-air weather forecasts (free tier)

**Data Sources**
- X-Plane `earth_fix.dat` — 113K+ global navigation waypoints
- OpenFlights — airline and route data for the search dropdowns
- OurAirports — airport database (5,200+ airports worldwide)

## Getting Started

### Prerequisites
- Java 17+
- Node.js 16+
- A FlightAware AeroAPI key ([sign up here](https://flightaware.com/aeroapi/))

### Setup

```bash
# Clone it
git clone https://github.com/covenantakisanmi/flight-route-optimizer.git
cd flight-route-optimizer

# Download the navigation data files (~15MB)
chmod +x download-data.sh
./download-data.sh

# Set up your API keys
cp backend/src/main/resources/application.properties.example backend/src/main/resources/application.properties
# Then edit application.properties and paste in your FlightAware key

# Start the backend (runs on port 8080)
cd backend
./mvnw spring-boot:run

# In a separate terminal, start the frontend (runs on port 3000)
cd frontend
npm install
npm start
```

Then open [http://localhost:3000](http://localhost:3000).

## How It Works

1. **Select a route** — search for airports by name or ICAO/IATA code, pick a destination from known airline routes, choose the airline and departure time
2. **View the route** — see the original flight plan plotted on a map with a table of waypoints, leg distances, and courses
3. **Optimize** — hit the optimize button and watch the progress as the system:
   - Builds a search corridor around the original route
   - Pulls in nearby navigation waypoints as alternatives
   - Fetches upper-air weather (wind, temperature, geopotential height at 250-300 hPa)
   - Scores each waypoint for Clear Air Turbulence probability
   - Runs NSGA-II to evolve a population of candidate routes across 50 generations
   - Returns a Pareto frontier balancing turbulence exposure vs. route distance
4. **Compare results** — view the original and optimized routes side by side, see turbulence scores per waypoint, and explore the Pareto trade-off chart

## Project Structure

```
backend/
  src/main/java/com/fyp/project/
    algorithm/       # NSGA-II, genetic algorithm, A*, boundary creation
    controller/      # REST API endpoints
    data/            # NavDataLoader, airport/airline data indexes
    dto/             # Request/response records
    model/           # Route, Waypoint, Airline, Airport
    service/         # Flight lookup, route parsing, weather, optimization orchestration
    util/            # Haversine, bearing calculations
  src/main/resources/
    data/            # Navigation data files (gitignored, downloaded via script)

frontend/
  src/
    components/      # RouteMap, OptimizationProgressModal, etc.
    context/         # React context for route state
    pages/           # SelectRoute, ViewRoute, OptimizedRoute
    services/        # API client with SSE support
```

## Some Notes

- The navigation data files (`earth_fix.dat`, `airports.csv`, etc.) aren't included in the repo because they're large — run `download-data.sh` to grab them
- FlightAware's free tier has limited API calls, so be mindful of that when testing
- Open-Meteo is free but rate-limited — the app batches requests and retries on 429s
- Optimization takes anywhere from 10-60 seconds depending on route length
- The app resolves waypoint coordinates using the X-Plane nav database when FlightAware returns incomplete data
