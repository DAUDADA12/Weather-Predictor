package com.weather.knn;

import java.io.File;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) throws Exception {
        String dataDir = DatasetLoader.resolveDataDir(args);
        String outDirPath = "output";
        String serverDirPath = new File("../mauritius-dataset-meteo-master").exists() ? "../server/data" : "server/data";
        for (String a : args) {
            if (a.startsWith("--out=")) outDirPath = a.substring("--out=".length());
            if (a.startsWith("--server=")) serverDirPath = a.substring("--server=".length());
            if (a.startsWith("--k=")) System.setProperty("k", a.substring("--k=".length()));
        }
        String envServer = System.getenv("SERVER_DIR");
        if (envServer != null && !envServer.isEmpty()) serverDirPath = envServer;
        String envOut = System.getenv("OUTPUT_DIR");
        if (envOut != null && !envOut.isEmpty()) outDirPath = envOut;

        int k = 5;
        String kProp = System.getProperty("k");
        if (kProp != null) {
            try { k = Integer.parseInt(kProp); } catch (Exception ignored) {}
        }
        String envK = System.getenv("K");
        if (envK != null) {
            try { k = Integer.parseInt(envK); } catch (Exception ignored) {}
        }

        double lat = -20.3484;
        double lon = 57.5522;
        String envLat = System.getenv("LAT"); if (envLat != null) lat = Double.parseDouble(envLat);
        String envLon = System.getenv("LON"); if (envLon != null) lon = Double.parseDouble(envLon);

        System.out.println("Data dir: " + dataDir);
        System.out.println("Output dir: " + outDirPath);
        System.out.println("k=" + k);

        DatasetLoader loader = new DatasetLoader();
        List<WeatherRecord> data = loader.load(dataDir);
        if (data.isEmpty()) {
            System.err.println("No training data loaded. Exiting.");
            return;
        }
        KnnModel model = new KnnModel(k);
        model.train(data);

        OpenMeteoClient client = new OpenMeteoClient(lat, lon);
        OutputWriter writer = new OutputWriter();
        File outDir = new File(outDirPath);
        File serverDir = new File(serverDirPath);

        Runnable job = () -> {
            try {
                System.out.println("[" + java.time.ZonedDateTime.now() + "] Fetching live data...");
                OpenMeteoClient.LiveObservation obs = client.fetch();
                KnnModel.Prediction pred = model.predict(obs.record);
                File f = writer.write(pred, obs, outDir);
                File sf = writer.writeLatestPrediction(pred, obs, serverDir);
                File wf = writer.writeLatestWeatherData(obs, serverDir);
                System.out.println("Prediction: condition=" + pred.condition
                    + " probability=" + pred.probability
                    + " confidence=" + String.format("%.2f", pred.confidence));
                System.out.println("Written: " + f.getAbsolutePath());
                System.out.println("Server prediction: " + sf.getAbsolutePath());
                System.out.println("Server weather data: " + wf.getAbsolutePath());
            } catch (Exception e) {
                System.err.println("Job failed: " + e);
                e.printStackTrace();
            }
        };

        boolean schedule = true;
        for (String a : args) {
            if (a.equals("once")) schedule = false;
            if (a.equals("train")) { schedule = false; System.out.println("Training done. Samples=" + model.size()); return; }
        }

        // run once immediately
        job.run();

        if (!schedule) return;

        ScheduledExecutorService sched = Executors.newSingleThreadScheduledExecutor();
        sched.scheduleAtFixedRate(job, 4, 4, TimeUnit.HOURS);
        System.out.println("Scheduler started: every 4 hours. Press Ctrl+C to stop.");
        // keep JVM alive
        Thread.currentThread().join();
    }
}
