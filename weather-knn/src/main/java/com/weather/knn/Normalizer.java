package com.weather.knn;

import java.util.List;

public class Normalizer {
    public final double[] mean;
    public final double[] std;

    public Normalizer(int dim) {
        mean = new double[dim];
        std = new double[dim];
    }

    public static Normalizer fit(List<double[]> vectors) {
        if (vectors.isEmpty()) return new Normalizer(0);
        int dim = vectors.get(0).length;
        Normalizer n = new Normalizer(dim);
        int count = vectors.size();
        for (double[] v : vectors) {
            for (int i = 0; i < dim; i++) n.mean[i] += v[i];
        }
        for (int i = 0; i < dim; i++) n.mean[i] /= count;
        for (double[] v : vectors) {
            for (int i = 0; i < dim; i++) {
                double d = v[i] - n.mean[i];
                n.std[i] += d * d;
            }
        }
        for (int i = 0; i < dim; i++) {
            n.std[i] = Math.sqrt(n.std[i] / Math.max(1, count - 1));
            if (n.std[i] == 0) n.std[i] = 1;
        }
        return n;
    }
}
