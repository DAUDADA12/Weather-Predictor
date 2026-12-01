package com.weather.knn;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A single daily weather entry from the Mauritius dataset (or a live Open-Meteo observation).
 */
public class WeatherRecord {
    public String day;
    public String date;
    public String condition;
    public String min;          // e.g. "16°"
    public String max;          // e.g. "31°"
    public String wind;         // e.g. "SE25G50"
    @JsonProperty("sea condition")
    public String seaCondition; // "moderate" | "rough" | "very rough"
    public String probability;  // "High" | "Medium" | "Low"

    // Parsed features
    public double minTemp;
    public double maxTemp;
    public double windSpeed;
    public double windGust;
    public double windDirDeg;
    public int dayOfWeek;       // 0=Sun..6=Sat
    public int month;           // 1..12

    // Live-only extras (optional)
    public double currentTemp;
    public double humidity;
    public double pressure;
    public double precipitation;
    public boolean live;

    public WeatherRecord() {}

    @Override
    public String toString() {
        return day + " " + date + " " + condition + " min=" + min + " max=" + max + " wind=" + wind;
    }
}
