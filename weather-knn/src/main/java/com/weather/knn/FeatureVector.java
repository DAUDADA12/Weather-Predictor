package com.weather.knn;

import java.util.Arrays;

public class FeatureVector {
    public static final String[] NAMES = {
        "minTemp", "maxTemp", "windSpeed", "windGust",
        "windDirSin", "windDirCos", "dayOfWeek", "month"
    };

    public static double[] from(WeatherRecord r) {
        double[] f = new double[NAMES.length];
        f[0] = r.minTemp;
        f[1] = r.maxTemp;
        f[2] = r.windSpeed;
        f[3] = r.windGust;
        double rad = Math.toRadians(r.windDirDeg);
        f[4] = Math.sin(rad);
        f[5] = Math.cos(rad);
        f[6] = r.dayOfWeek;
        f[7] = r.month;
        return f;
    }

    public static double[] normalize(double[] f, double[] mean, double[] std) {
        double[] out = new double[f.length];
        for (int i = 0; i < f.length; i++) {
            double s = std[i] == 0 ? 1 : std[i];
            out[i] = (f[i] - mean[i]) / s;
        }
        return out;
    }

    public static String toString(double[] f) {
        return Arrays.toString(f);
    }
}
