package com.weather.knn;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.File;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class OutputWriter {
    private final ObjectMapper mapper = new ObjectMapper();

    public File write(KnnModel.Prediction pred, OpenMeteoClient.LiveObservation obs, File outDir) throws Exception {
        if (!outDir.exists()) outDir.mkdirs();
        String ts = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        File f = new File(outDir, "prediction_" + ts + ".json");
        ObjectNode root = buildPredictionNode(pred, obs);
        mapper.writerWithDefaultPrettyPrinter().writeValue(f, root);
        // also write latest_prediction.json
        File latest = new File(outDir, "latest_prediction.json");
        mapper.writerWithDefaultPrettyPrinter().writeValue(latest, root);
        return f;
    }

    public File writeLatestWeatherData(OpenMeteoClient.LiveObservation obs, File serverDir) throws Exception {
        if (!serverDir.exists()) serverDir.mkdirs();
        ObjectNode root = mapper.createObjectNode();
        root.put("receivedAt", obs.fetchedAt);
        root.put("source", "open-meteo.com");
        WeatherRecord r = obs.record;
        ObjectNode loc = root.putObject("location");
        loc.put("latitude", (Double) obs.raw.get("latitude"));
        loc.put("longitude", (Double) obs.raw.get("longitude"));
        ObjectNode cur = root.putObject("current");
        cur.put("temperature_2m", r.currentTemp);
        cur.put("relative_humidity_2m", r.humidity);
        cur.put("pressure_msl", r.pressure);
        cur.put("precipitation", r.precipitation);
        cur.put("wind_speed_10m", r.windSpeed);
        cur.put("wind_direction_10m", r.windDirDeg);
        cur.put("wind_gusts_10m", r.windGust);
        cur.put("weather_code", Integer.parseInt(obs.raw.get("weather_code").toString()));
        cur.put("wmo_description", obs.raw.get("wmo_description").toString());
        ObjectNode daily = root.putObject("daily");
        daily.put("temperature_2m_min", r.minTemp);
        daily.put("temperature_2m_max", r.maxTemp);
        ObjectNode parsed = root.putObject("parsedFeatures");
        parsed.put("minTemp", r.minTemp);
        parsed.put("maxTemp", r.maxTemp);
        parsed.put("windSpeed", r.windSpeed);
        parsed.put("windGust", r.windGust);
        parsed.put("windDirectionDeg", r.windDirDeg);
        parsed.put("day", r.day);
        parsed.put("date", r.date);
        parsed.put("month", r.month);
        // include raw current node if present
        if (obs.raw.get("current") instanceof com.fasterxml.jackson.databind.JsonNode) {
            root.set("rawCurrent", (com.fasterxml.jackson.databind.JsonNode) obs.raw.get("current"));
        }
        File f = new File(serverDir, "latest_weather_data.json");
        mapper.writerWithDefaultPrettyPrinter().writeValue(f, root);
        return f;
    }

    public File writeLatestPrediction(KnnModel.Prediction pred, OpenMeteoClient.LiveObservation obs, File serverDir) throws Exception {
        if (!serverDir.exists()) serverDir.mkdirs();
        ObjectNode root = buildPredictionNode(pred, obs);
        File f = new File(serverDir, "latest_prediction.json");
        mapper.writerWithDefaultPrettyPrinter().writeValue(f, root);
        return f;
    }

    private ObjectNode buildPredictionNode(KnnModel.Prediction pred, OpenMeteoClient.LiveObservation obs) {
        ObjectNode root = mapper.createObjectNode();
        root.put("generatedAt", ZonedDateTime.now().toString());
        root.put("source", "open-meteo.com");
        root.put("location", "Mauritius");
        root.put("latitude", (Double) obs.raw.get("latitude"));
        root.put("longitude", (Double) obs.raw.get("longitude"));
        root.put("k", pred.neighbors.size());

        WeatherRecord r = obs.record;
        ObjectNode lf = root.putObject("liveFeatures");
        lf.put("currentTemp", r.currentTemp);
        lf.put("minTemp", r.minTemp);
        lf.put("maxTemp", r.maxTemp);
        lf.put("windSpeed", r.windSpeed);
        lf.put("windGust", r.windGust);
        lf.put("windDirectionDeg", r.windDirDeg);
        lf.put("humidity", r.humidity);
        lf.put("pressure", r.pressure);
        lf.put("precipitation", r.precipitation);
        lf.put("weatherCode", obs.raw.get("weather_code").toString());
        lf.put("wmoDescription", obs.raw.get("wmo_description").toString());
        lf.put("day", r.day);
        lf.put("date", r.date);
        lf.put("month", r.month);

        ObjectNode p = root.putObject("prediction");
        p.put("condition", pred.condition);
        p.put("probability", pred.probability);
        p.put("confidence", pred.confidence);

        ObjectNode cs = p.putObject("conditionScores");
        pred.conditionScores.forEach(cs::put);
        ObjectNode ps = p.putObject("probabilityScores");
        pred.probabilityScores.forEach(ps::put);

        ArrayNode neighbors = root.putArray("neighbors");
        for (KnnModel.Neighbor n : pred.neighbors) {
            ObjectNode no = neighbors.addObject();
            no.put("distance", n.distance);
            WeatherRecord nr = n.record;
            no.put("condition", nr.condition);
            no.put("probability", nr.probability);
            no.put("day", nr.day);
            no.put("date", nr.date);
            no.put("min", nr.min);
            no.put("max", nr.max);
            no.put("wind", nr.wind);
            no.put("seaCondition", nr.seaCondition);
        }
        return root;
    }
}
