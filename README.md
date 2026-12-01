<img width="1920" height="858" alt="image" src="https://github.com/user-attachments/assets/6886ec00-e941-47dc-9547-d5b71c5d1756" />

# Weather Predictor

A full-stack weather prediction system for Mauritius:

- **Java KNN model** (`weather-knn/`) — trains on the Mauritius meteo dataset and predicts condition + probability.
- **Java server** (`server/`) — pulls live data from Open-Meteo, runs the model in-process, and serves results over HTTP.
- **React client** (`client/`) — stylish, responsive UI with dynamic weather backgrounds.

## Project structure

```
Weather Predictor/
├── mauritius-dataset-meteo-master/   # raw dataset (history/*.json, latest.json)
├── weather-knn/                      # Java KNN model (library + optional standalone)
│   ├── data/dataset.json             # consolidated training data
│   ├── src/main/java/com/weather/knn/
│   ├── convert_data.py
│   └── README.md
├── server/                           # Java HTTP server (pulls data + serves)
│   ├── data/                         # latest_prediction.json, latest_weather_data.json
│   ├── src/main/java/com/weather/server/
│   └── README.md
├── client/                           # React + Ant Design + anime.js frontend
│   ├── src/
│   └── README.md
├── start_all.sh                      # launches the server
└── README.md
```

## Data flow

1. `server` loads the training dataset from `weather-knn/data/dataset.json`.
2. On startup (and every 4 hours) it fetches live weather from Open-Meteo for Mauritius.
3. It builds the feature vector, runs KNN, and caches the prediction + weather data.
4. It serves them at `GET /getweather` (plus `/getprediction`, `/getweatherdata`, `/health`).
5. It also writes `latest_prediction.json` and `latest_weather_data.json` to `server/data/`.
6. The React client polls `/api/getweather` and renders prediction + live weather with animated backgrounds.

## KNN model

### Features (per daily record)
`x = [minTemp, maxTemp, windSpeed, windGust, sinθ, cosθ, dayOfWeek, month]`

- `minTemp`, `maxTemp` parsed from `"16°"` style strings.
- `windSpeed` = first number in wind string (e.g. `25` from `SE25G50`).
- `windGust` = number after `G` (or second number).
- Wind direction (16-point compass → degrees) encoded as `(sin θ, cos θ)` for circularity.
- `dayOfWeek` = 0 (Sun) … 6 (Sat).
- `month` = 1 … 12.

### Normalization (z-score)
```
μ_j = (1/n) Σ_i x_{i,j}
σ_j = sqrt( (1/(n-1)) Σ_i (x_{i,j} - μ_j)^2 )   (σ_j = 1 if 0)
x'_{i,j} = (x_{i,j} - μ_j) / σ_j
```

### Distance (Euclidean)
```
d(q, p) = sqrt( Σ_j (q'_j - p'_j)^2 )
```

### Prediction (distance-weighted vote)
```
w_i = 1 / (d_i + 1e-6)
score(label) = Σ_{i : label_i = label} w_i
ŷ = argmax_label score(label)
confidence = score(ŷ) / Σ_i w_i
```
Separate votes for `condition` and `probability`. Default `k = 5`.

## Components

### weather-knn (Java)
- Maven project, Java 21, Jackson.
- `DatasetLoader` reads `data/dataset.json` (or scans JSON files).
- `FeatureParser` parses temps, wind, dates.
- `KnnModel` implements KNN.
- `OpenMeteoClient` fetches live Mauritius data.
- `OutputWriter` writes JSON output.
- `Main` supports `once`, `train`, or scheduled mode.

Build & run:
```bash
cd weather-knn
mvn package
java -jar target/weather-knn-1.0.0.jar once     # single prediction
java -jar target/weather-knn-1.0.0.jar train    # train/stats only
```
Env/args: `DATA_DIR`/`--data=`, `OUTPUT_DIR`/`--out=`, `K`/`--k=`, `LAT`, `LON`.

Data conversion (raw history files are Python `repr`):
```bash
python3 convert_data.py ../mauritius-dataset-meteo-master/data data/dataset.json
```

### server (Java)
- Maven project, Java 21, built-in `HttpServer` (no extra deps).
- Depends on `weather-knn` jar.
- Pulls live data, trains model, caches results, serves HTTP, refreshes every 4h.

Endpoints:
- `GET /getweather` — `{ prediction, weatherData }`
- `GET /getprediction` — latest prediction JSON
- `GET /getweatherdata` — latest weather data JSON
- `GET /health` — `{ "status": "ok" }`

Build & run:
```bash
cd server
mvn package
java -jar target/weather-server-1.0.0.jar              # port 8080
java -jar target/weather-server-1.0.0.jar --port=8099 --train-data=../weather-knn/data --out=./data
```
Env: `PORT`, `TRAIN_DATA_DIR`, `OUTPUT_DIR`, `K`, `LAT`, `LON`.

### client (React)
- React 18 + Vite 4 + Ant Design 6 + anime.js 4.
- Polls `/api/getweather` every 60s.
- Responsive layout (mobile/tablet/desktop).
- Dynamic backgrounds: rain, storm, sunny, night, cloudy (based on prediction + Mauritius time).

Run:
```bash
cd client
npm install
npm run dev          # dev server (proxies /api -> localhost:8080)
npm run build        # production build -> dist/
```
> Do not run `npm audit fix --force` (upgrades Vite to an incompatible major version).

## Build everything (Java)
From the project root (builds weather-knn then server in order):
```bash
mvn package
```

## Launch everything
```bash
./start_all.sh
```
Starts the server (which pulls data + runs model + serves). Then run the client separately:
```bash
cd client && npm run dev
```

## Notes
- Mauritius timezone: `Indian/Mauritius` (UTC+4).
- Training data: ~11,900 daily records.
- Output JSON is stored in `server/data/`.
- All Java code targets Java 21.
