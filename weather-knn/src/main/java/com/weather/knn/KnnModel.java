package com.weather.knn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class KnnModel {
    public static class Neighbor {
        public WeatherRecord record;
        public double distance;
        public Neighbor(WeatherRecord r, double d) { record = r; distance = d; }
    }

    public static class Prediction {
        public String condition;
        public String probability;
        public double confidence;          // 0..1
        public List<Neighbor> neighbors = new ArrayList<>();
        public Map<String, Double> conditionScores = new HashMap<>();
        public Map<String, Double> probabilityScores = new HashMap<>();
    }

    private final List<WeatherRecord> records = new ArrayList<>();
    private final List<double[]> normFeatures = new ArrayList<>();
    private Normalizer normalizer;
    private int k;

    public KnnModel(int k) { this.k = Math.max(1, k); }

    public void train(List<WeatherRecord> data) {
        records.clear();
        normFeatures.clear();
        List<double[]> raw = new ArrayList<>();
        for (WeatherRecord r : data) {
            if (Double.isNaN(r.minTemp) || Double.isNaN(r.maxTemp)) continue;
            records.add(r);
            raw.add(FeatureVector.from(r));
        }
        normalizer = Normalizer.fit(raw);
        for (double[] v : raw) {
            normFeatures.add(FeatureVector.normalize(v, normalizer.mean, normalizer.std));
        }
        System.out.println("Trained KNN with " + records.size() + " samples, k=" + k);
    }

    public Prediction predict(WeatherRecord query) {
        FeatureParser.populate(query);
        double[] qraw = FeatureVector.from(query);
        double[] qnorm = FeatureVector.normalize(qraw, normalizer.mean, normalizer.std);

        // distances
        List<int[]> idxDist = new ArrayList<>();
        List<Double> dists = new ArrayList<>();
        for (int i = 0; i < normFeatures.size(); i++) {
            double d = euclidean(qnorm, normFeatures.get(i));
            dists.add(d);
        }
        // sort indices
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < dists.size(); i++) order.add(i);
        order.sort(Comparator.comparingDouble(dists::get));

        Prediction pred = new Prediction();
        int take = Math.min(k, order.size());
        double totalWeight = 0;
        for (int t = 0; t < take; t++) {
            int idx = order.get(t);
            double dist = dists.get(idx);
            double w = 1.0 / (dist + 1e-6);
            totalWeight += w;
            WeatherRecord nr = records.get(idx);
            pred.neighbors.add(new Neighbor(nr, dist));
            pred.conditionScores.merge(nr.condition == null ? "Unknown" : nr.condition, w, Double::sum);
            pred.probabilityScores.merge(nr.probability == null ? "Unknown" : nr.probability, w, Double::sum);
        }
        // pick best
        pred.condition = argMax(pred.conditionScores);
        pred.probability = argMax(pred.probabilityScores);
        double bestCond = pred.conditionScores.getOrDefault(pred.condition, 0.0);
        pred.confidence = totalWeight == 0 ? 0 : bestCond / totalWeight;
        return pred;
    }

    private static String argMax(Map<String, Double> m) {
        String best = null; double bestV = -1;
        for (Map.Entry<String, Double> e : m.entrySet()) {
            if (e.getValue() > bestV) { bestV = e.getValue(); best = e.getKey(); }
        }
        return best == null ? "Unknown" : best;
    }

    private static double euclidean(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }

    public int size() { return records.size(); }
    public int getK() { return k; }
    public Normalizer getNormalizer() { return normalizer; }
}
