# Data Sources

This directory contains aviation datasets loaded at application startup.
These files are **not committed to the repository** (too large). Run `./download-data.sh` from the project root to fetch them.

## Files

| File | Source | License | Size | Description |
|------|--------|---------|------|-------------|
| `earth_fix.dat` | [X-Plane Nav Data](https://gateway.x-plane.com/) | Redistributable | ~4.5 MB | Global enroute waypoints/fixes (~100K entries) |
| `earth_nav.dat` | [X-Plane Nav Data](https://gateway.x-plane.com/) | Redistributable | ~12 MB | VORs, NDBs, ILS, and other navaids |
| `airports.csv` | [OurAirports](https://ourairports.com/data/) | Public domain | ~10 MB | Worldwide airports with ICAO, IATA, coordinates, country |
| `routes.dat` | [OpenFlights](https://openflights.org/data.html) | Open Database License | ~2 MB | Airline-operated route pairs (airline, source, destination) |
| `airlines.dat` | [OpenFlights](https://openflights.org/data.html) | Open Database License | ~500 KB | Airline directory (name, ICAO, IATA, country, active flag) |

## Refreshing Data

```bash
# From the project root:
./download-data.sh --force
```

## Format Notes

- **earth_fix.dat**: X-Plane 11 fixed-width format. Lines: `latitude longitude ident region_code airport_ident waypoint_type`. Header lines start with `I` or a version number; EOF is `99`.
- **earth_nav.dat**: X-Plane 11 navaid format. Multiple record types (2=NDB, 3=VOR, etc.). Header/EOF same as fix file.
- **airports.csv**: Standard CSV with header row. Key columns: `ident` (ICAO), `iata_code`, `name`, `latitude_deg`, `longitude_deg`, `type`, `iso_country`.
- **routes.dat**: No header. Comma-separated: `airline_code, airline_id, source_airport, source_airport_id, dest_airport, dest_airport_id, codeshare, stops, equipment`.
- **airlines.dat**: No header. Comma-separated: `airline_id, name, alias, iata, icao, callsign, country, active (Y/N)`.

Last downloaded: Run `./download-data.sh` to populate.
