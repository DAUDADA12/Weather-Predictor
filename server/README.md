# Weather Data Server (Java)

A small HTTP server that exposes the latest weather prediction and the latest received
weather data produced by `weather-knn`.

## Endpoints
- `GET /getweather` — combined JSON: `{ "prediction": ..., "weatherData": ... }`
- `GET /getprediction` — latest prediction JSON
- `GET /getweatherdata` — latest received weather data JSON
- `GET /health` — `{ "status": "ok" }`

## Build & Run
```bash
mvn package
java -jar target/weather-server-1.0.0.jar            # port 8080
java -jar target/weather-server-1.0.0.jar --port=8099 --train-data=../weather-knn/data --out=./data
```
Env: `PORT`, `TRAIN_DATA_DIR`, `OUTPUT_DIR`, `K`, `LAT`, `LON`.

The server now pulls live data from Open-Meteo itself, trains/uses the KNN model in-process,
caches the latest prediction + weather data, and serves them. It also writes the latest
files to the output dir (`./data` by default) for persistence. Pulls every 4 hours.
