package com.weather.knn;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class DatasetLoader {
    private final ObjectMapper mapper = new ObjectMapper();

    public List<WeatherRecord> load(String dataDir) {
        List<WeatherRecord> records = new ArrayList<>();
        File dir = new File(dataDir);
        if (!dir.exists()) {
            System.err.println("Data dir not found: " + dataDir);
            return records;
        }

        // Prefer consolidated dataset.json
        File consolidated = new File(dir, "dataset.json");
        if (consolidated.exists()) {
            loadFile(consolidated, records);
            if (!records.isEmpty()) {
                System.out.println("Loaded " + records.size() + " records from " + consolidated);
                return records;
            }
        }

        // Otherwise scan recursively
        scan(dir, records);
        System.out.println("Loaded " + records.size() + " records from " + dataDir);
        return records;
    }

    private void scan(File dir, List<WeatherRecord> records) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                scan(f, records);
            } else if (f.getName().toLowerCase().endsWith(".json")) {
                loadFile(f, records);
            }
        }
    }

    private void loadFile(File f, List<WeatherRecord> records) {
        try {
            JsonNode root = mapper.readTree(f);
            if (root == null || !root.isArray()) return;
            for (JsonNode n : root) {
                WeatherRecord r = mapper.treeToValue(n, WeatherRecord.class);
                if (r != null) {
                    FeatureParser.populate(r);
                    records.add(r);
                }
            }
        } catch (Exception e) {
            // skip non-JSON (e.g. python repr history files)
            // System.err.println("Skip (not JSON array): " + f.getName());
        }
    }

    public static String resolveDataDir(String[] args) {
        // args may contain --data=...
        for (String a : args) {
            if (a.startsWith("--data=")) return a.substring("--data=".length());
        }
        String env = System.getenv("DATA_DIR");
        if (env != null && !env.isEmpty()) return env;
        // candidates
        String[] cands = {
            "data",
            "../mauritius-dataset-meteo-master/data",
            "/mnt/MainDrive/PROJECTS/Weather Predictor/mauritius-dataset-meteo-master/data",
            "/mnt/MainDrive/PROJECTS/Weather Predictor/weather-knn/data"
        };
        for (String c : cands) {
            File d = new File(c);
            if (d.exists() && d.isDirectory()) return c;
        }
        return "data";
    }
}
