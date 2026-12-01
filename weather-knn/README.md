# Weather KNN Predictor (Java)

A Java implementation of a **K-Nearest Neighbours (KNN)** weather predictor for Mauritius.

## What it does
- Loads the Mauritius meteo daily dataset (`data/dataset.json`, derived from `mauritius-dataset-meteo-master`).
- Trains an in-memory KNN classifier on weather features.
- Predicts **condition** and **probability** (High/Medium/Low) for the current day.
- Pulls live data from **open-meteo.com** every **4 hours**.
- Writes each prediction to `output/prediction_<timestamp>.json` (and `output/latest_prediction.json`).

## Model overview

KNN is a lazy, instance-based classifier. No explicit training phase is performed beyond
storing the (normalized) training samples. At prediction time, the model finds the `k`
training samples closest to the query point in feature space and aggregates their labels.

### Features
Each daily record is converted into a feature vector `x ∈ R^8`:

| Index | Feature       | Source / parsing |
|-------|---------------|------------------|
| 0     | minTemp       | parsed from `"16°"` |
| 1     | maxTemp       | parsed from `"31°"` |
| 2     | windSpeed     | first number in wind string (e.g. `25` from `SE25G50`) |
| 3     | windGust      | number after `G` (or second number) |
| 4     | windDirSin    | sin of wind direction in radians |
| 5     | windDirCos    | cos of wind direction in radians |
| 6     | dayOfWeek     | 0=Sun … 6=Sat |
| 7     | month         | 1..12 |

Wind direction (compass point → degrees) uses the 16-point compass
(N=0°, NNE=22.5°, …, NNW=337.5°). Because direction is circular, it is encoded as
`(sin θ, cos θ)` instead of a raw angle.

### Normalization (z-score)
Before distance computation, every feature is standardized using the training set
statistics:

```
μ_j = (1/n) Σ_i x_{i,j}
σ_j = sqrt( (1/(n-1)) Σ_i (x_{i,j} - μ_j)^2 )
x'_{i,j} = (x_{i,j} - μ_j) / σ_j        (if σ_j = 0 then σ_j = 1)
```

### Distance metric (Euclidean)
For a query point `q` and a training point `p`:

```
d(q, p) = sqrt( Σ_j (q'_j - p'_j)^2 )
```

### Prediction (distance-weighted vote)
The `k` nearest neighbours are selected. Each neighbour `i` casts a vote for its label
with weight:

```
w_i = 1 / (d_i + ε),   ε = 1e-6
```

The predicted label is the one with the largest total weight:

```
score(label) = Σ_{i : label_i = label} w_i
ŷ = argmax_label score(label)
```

Confidence is reported as the winning score divided by the total weight:

```
confidence = score(ŷ) / Σ_i w_i
```

Separate votes are performed for `condition` and `probability`.

### Live data mapping (Open-Meteo)
For a live observation the same feature vector is built:
- `minTemp`, `maxTemp` from daily min/max
- `windSpeed`, `windGust`, `windDirDeg` from current wind
- `dayOfWeek`, `month` from the current date in `Indian/Mauritius`
- wind direction is converted to compass degrees then to sin/cos

The live vector is normalized with the **training** `μ, σ` and classified by the KNN model.

## Formulas summary

```
Feature vector:     x = [minTemp, maxTemp, windSpeed, windGust, sinθ, cosθ, dayOfWeek, month]
Z-score:            x' = (x - μ) / σ
Euclidean distance: d(q,p) = sqrt(Σ (q'_j - p'_j)^2)
Neighbour weight:   w_i = 1 / (d_i + 1e-6)
Label score:        score(c) = Σ_{i: y_i = c} w_i
Prediction:         ŷ = argmax_c score(c)
Confidence:         conf = score(ŷ) / Σ_i w_i
```

## Build
Requires Java 21+ and Maven.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64  # or your JDK
mvn package
```

## Run
```bash
# single prediction now
java -jar target/weather-knn-1.0.0.jar once

# train only / stats
java -jar target/weather-knn-1.0.0.jar train

# run scheduler (every 4h), runs once immediately
java -jar target/weather-knn-1.0.0.jar
```

Options (env or args):
- `DATA_DIR` / `--data=PATH`
- `OUTPUT_DIR` / `--out=PATH`
- `K` / `--k=N`
- `LAT`, `LON`

## Data conversion
The raw history files are Python `repr`. Convert them to JSON:
```bash
python3 convert_data.py ../mauritius-dataset-meteo-master/data data/dataset.json
```

## Server folder
Each run updates `../server/latest_prediction.json` and `../server/latest_weather_data.json`
(the `server/` folder at the workspace root) so a downstream service can read the newest
prediction and the latest received weather data. Override the location with `SERVER_DIR` or `--server=PATH`.
