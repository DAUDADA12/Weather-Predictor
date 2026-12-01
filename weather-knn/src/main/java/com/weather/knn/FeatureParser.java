package com.weather.knn;

import java.util.HashMap;
import java.util.Map;

public final class FeatureParser {
    private FeatureParser() {}

    private static final Map<String, Integer> MONTHS = new HashMap<>();
    static {
        String[] ms = {"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        for (int i = 0; i < ms.length; i++) MONTHS.put(ms[i], i + 1);
    }

    private static final Map<String, Integer> DAY_INDEX = new HashMap<>();
    static {
        String[] ds = {"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};
        for (int i = 0; i < ds.length; i++) DAY_INDEX.put(ds[i], i);
    }

    public static int dayIndex(String day) {
        if (day == null) return 0;
        Integer v = DAY_INDEX.get(day.trim());
        return v == null ? 0 : v;
    }

    public static int monthFromDateString(String date) {
        // "Oct 25"
        if (date == null) return 1;
        String[] parts = date.trim().split("\\s+");
        if (parts.length == 0) return 1;
        Integer m = MONTHS.get(parts[0]);
        return m == null ? 1 : m;
    }

    public static double parseTemp(String s) {
        if (s == null) return Double.NaN;
        String t = s.replace("°", "").replace("C", "").trim();
        try { return Double.parseDouble(t); } catch (Exception e) { return Double.NaN; }
    }

    /**
     * Parse wind string like "SE25G50", "E15", "VRB10", "L/V".
     * Returns double[3] = {speed, gust, directionDegrees}
     */
    public static double[] parseWind(String wind) {
        double speed = 0, gust = 0, dir = 0;
        if (wind == null) return new double[]{speed, gust, dir};
        String w = wind.trim();
        if (w.equalsIgnoreCase("L/V") || w.equalsIgnoreCase("CALM") || w.equalsIgnoreCase("LIGHT")) {
            return new double[]{0, 0, 0};
        }
        // find compass direction token anywhere in the string
        String upper = w.toUpperCase();
        String[] pts = {"NNE","NE","ENE","ESE","SE","SSE","SSW","SW","WSW","WNW","NW","NNW","N","E","S","W"};
        String dirStr = "";
        for (String p : pts) {
            if (upper.contains(p)) { dirStr = p; break; } // pts ordered longest-ish? ensure longest first
        }
        // ensure longest match: try all and pick longest contained
        String bestDir = "";
        for (String p : pts) {
            if (upper.contains(p) && p.length() > bestDir.length()) bestDir = p;
        }
        if (!bestDir.isEmpty()) dirStr = bestDir;
        if (upper.contains("VRB") || upper.contains("VARIABLE")) dirStr = "VRB";
        dir = compassToDegrees(dirStr);
        if (dirStr.equals("VRB")) dir = 0;

        // collect all numbers
        java.util.List<Double> nums = new java.util.ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(w);
        while (m.find()) {
            try { nums.add(Double.parseDouble(m.group(1))); } catch (Exception ignored) {}
        }
        // gust if 'G' present
        int gIdx = upper.indexOf('G');
        if (gIdx >= 0) {
            java.util.regex.Matcher mg = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(w.substring(gIdx));
            if (mg.find()) {
                try { gust = Double.parseDouble(mg.group(1)); } catch (Exception ignored) { gust = 0; }
            }
        }
        if (nums.size() > 0) speed = nums.get(0);
        if (gust == 0) {
            if (nums.size() > 1) gust = nums.get(1); else gust = speed;
        }
        if (speed == 0 && gust == 0) gust = 0;
        return new double[]{speed, gust, dir};
    }

    public static double compassToDegrees(String d) {
        if (d == null || d.isEmpty()) return 0;
        Map<String, Double> map = new HashMap<>();
        // 16-point compass
        String[] pts = {"N","NNE","NE","ENE","E","ESE","SE","SSE","S","SSW","SW","WSW","W","WNW","NW","NNW"};
        for (int i = 0; i < pts.length; i++) map.put(pts[i], i * 22.5);
        Double v = map.get(d);
        if (v != null) return v;
        // 8-point fallback
        Map<String, Double> m8 = new HashMap<>();
        m8.put("N",0.0); m8.put("NE",45.0); m8.put("E",90.0); m8.put("SE",135.0);
        m8.put("S",180.0); m8.put("SW",225.0); m8.put("W",270.0); m8.put("NW",315.0);
        v = m8.get(d);
        return v == null ? 0 : v;
    }

    public static int seaConditionCode(String s) {
        if (s == null) return 0;
        String t = s.trim().toLowerCase();
        if (t.contains("very")) return 2;
        if (t.contains("rough")) return 1;
        return 0; // moderate
    }

    public static void populate(WeatherRecord r) {
        r.minTemp = parseTemp(r.min);
        r.maxTemp = parseTemp(r.max);
        double[] w = parseWind(r.wind);
        r.windSpeed = w[0];
        r.windGust = w[1];
        r.windDirDeg = w[2];
        r.dayOfWeek = dayIndex(r.day);
        r.month = monthFromDateString(r.date);
        if (r.seaCondition == null) r.seaCondition = "";
    }
}
