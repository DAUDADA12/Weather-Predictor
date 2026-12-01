package com.weather.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.weather.knn.DatasetLoader;
import com.weather.knn.KnnModel;
import com.weather.knn.OpenMeteoClient;
import com.weather.knn.OutputWriter;
import com.weather.knn.WeatherRecord;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WeatherServer {
    private static volatile String latestPredictionJson = "{\"status\":\"no prediction yet\"}";
    private static volatile String latestWeatherJson = "{\"status\":\"no weather data yet\"}";

    public static void main(String[] args) throws Exception {
        int port = 8080;
        String trainDataDir = "data";
        if (new File("../weather-knn/data").exists()) trainDataDir = "../weather-knn/data";
        else if (new File("weather-knn/data").exists()) trainDataDir = "weather-knn/data";
        String outDirPath = "data";
        if (new File("server/data").exists()) outDirPath = "server/data";
        else if (new File("../server/data").exists()) outDirPath = "../server/data";
        int k = 5;
        double lat = -20.3484;
        double lon = 57.5522;

        for (String a : args) {
            if (a.startsWith("--port=")) port = Integer.parseInt(a.substring("--port=".length()));
            if (a.startsWith("--train-data=")) trainDataDir = a.substring("--train-data=".length());
            if (a.startsWith("--data=")) trainDataDir = a.substring("--data=".length());
            if (a.startsWith("--out=")) outDirPath = a.substring("--out=".length());
            if (a.startsWith("--k=")) k = Integer.parseInt(a.substring("--k=".length()));
        }
        String envPort = System.getenv("PORT"); if (envPort != null) port = Integer.parseInt(envPort);
        String envTrain = System.getenv("TRAIN_DATA_DIR"); if (envTrain != null && !envTrain.isEmpty()) trainDataDir = envTrain;
        String envOut = System.getenv("OUTPUT_DIR"); if (envOut != null && !envOut.isEmpty()) outDirPath = envOut;
        String envK = System.getenv("K"); if (envK != null) k = Integer.parseInt(envK);
        String envLat = System.getenv("LAT"); if (envLat != null) lat = Double.parseDouble(envLat);
        String envLon = System.getenv("LON"); if (envLon != null) lon = Double.parseDouble(envLon);

        File trainDirFile = new File(trainDataDir);
        if (!trainDirFile.exists()) trainDirFile.mkdirs();
        File outDir = new File(outDirPath);
        if (!outDir.exists()) outDir.mkdirs();

        // Train model
        System.out.println("Loading dataset from " + trainDataDir);
        DatasetLoader loader = new DatasetLoader();
        List<WeatherRecord> data = loader.load(trainDataDir);
        if (data.isEmpty()) {
            System.err.println("No training data loaded.");
        }
        KnnModel model = new KnnModel(k);
        if (!data.isEmpty()) model.train(data);

        OpenMeteoClient client = new OpenMeteoClient(lat, lon);
        OutputWriter writer = new OutputWriter();

        Runnable job = () -> {
            try {
                System.out.println("[" + java.time.ZonedDateTime.now() + "] Fetching live data...");
                OpenMeteoClient.LiveObservation obs = client.fetch();
                // build weather json
                writer.writeLatestWeatherData(obs, outDir);
                latestWeatherJson = Files.readString(new File(outDir, "latest_weather_data.json").toPath(), StandardCharsets.UTF_8);
                if (!data.isEmpty()) {
                    KnnModel.Prediction pred = model.predict(obs.record);
                    writer.writeLatestPrediction(pred, obs, outDir);
                    writer.write(pred, obs, outDir);
                    latestPredictionJson = Files.readString(new File(outDir, "latest_prediction.json").toPath(), StandardCharsets.UTF_8);
                    System.out.println("Prediction: condition=" + pred.condition
                        + " probability=" + pred.probability
                        + " confidence=" + String.format("%.2f", pred.confidence));
                }
                // persist combined cache to files already done
            } catch (Exception e) {
                System.err.println("Job failed: " + e);
                e.printStackTrace();
            }
        };

        // run once
        job.run();

        // schedule every 4 hours
        ScheduledExecutorService sched = Executors.newSingleThreadScheduledExecutor();
        sched.scheduleAtFixedRate(job, 4, 4, TimeUnit.HOURS);

        // HTTP server
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/getweather", ex -> handleCombined(ex));
        server.createContext("/getprediction", ex -> handleText(ex, latestPredictionJson));
        server.createContext("/getweatherdata", ex -> handleText(ex, latestWeatherJson));
        server.createContext("/health", ex -> respond(ex, 200, "{\"status\":\"ok\"}"));
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("Weather server running on http://localhost:" + port);
        System.out.println("Endpoints: /getweather, /getprediction, /getweatherdata, /health");
        // keep alive
        Thread.currentThread().join();
    }

    private static void handleCombined(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            respond(ex, 405, "{\"error\":\"method not allowed\"}");
            return;
        }
        String body = "{\"prediction\":" + latestPredictionJson + ",\"weatherData\":" + latestWeatherJson + "}";
        respond(ex, 200, body);
    }

    private static void handleText(HttpExchange ex, String text) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            respond(ex, 405, "{\"error\":\"method not allowed\"}");
            return;
        }
        respond(ex, 200, text);
    }

    private static void respond(HttpExchange ex, int code, String body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    // Build compact JSON strings from obs for cache
    private static String buildWeatherJson(OpenMeteoClient.LiveObservation obs) {
        try {
            // reuse OutputWriter? Just read file
            File f = new File("data/latest_weather_data.json");
            // data dir may vary; fallback to provided? We'll read from default data
            if (f.exists()) return Files.readString(f.toPath(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
        return "{}";
    }

    private static String buildPredictionJson(KnnModel.Prediction pred, OpenMeteoClient.LiveObservation obs) {
        try {
            File f = new File("data/latest_prediction.json");
            if (f.exists()) return Files.readString(f.toPath(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
        return "{}";
    }
}
