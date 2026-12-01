package com.weather.knn;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

public class OpenMeteoClient {
    private static final String BASE = "https://api.open-meteo.com/v1/forecast";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final double lat;
    private final double lon;

    public OpenMeteoClient(double lat, double lon) {
        this.lat = lat;
        this.lon = lon;
    }

    public static class LiveObservation {
        public WeatherRecord record;
        public Map<String, Object> raw = new HashMap<>();
        public String fetchedAt;
    }

    public LiveObservation fetch() throws Exception {
        String url = BASE
            + "?latitude=" + lat
            + "&longitude=" + lon
            + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,pressure_msl"
            + "&daily=temperature_2m_max,temperature_2m_min"
            + "&timezone=Indian%2FMauritius&forecast_days=1";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(30)).GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) throw new RuntimeException("Open-Meteo HTTP " + resp.statusCode() + ": " + resp.body());
        JsonNode root = mapper.readTree(resp.body());

        ZoneId zone = ZoneId.of("Indian/Mauritius");
        LocalDate today = LocalDate.now(zone);

        double curTemp = root.path("current").path("temperature_2m").asDouble();
        double humidity = root.path("current").path("relative_humidity_2m").asDouble();
        double precip = root.path("current").path("precipitation").asDouble();
        double wmo = root.path("current").path("weather_code").asDouble();
        double windSpeed = root.path("current").path("wind_speed_10m").asDouble();
        double windDir = root.path("current").path("wind_direction_10m").asDouble();
        double windGust = root.path("current").path("wind_gusts_10m").asDouble();
        double pressure = root.path("current").path("pressure_msl").asDouble();

        double tmax = root.path("daily").path("temperature_2m_max").get(0).asDouble();
        double tmin = root.path("daily").path("temperature_2m_min").get(0).asDouble();

        WeatherRecord r = new WeatherRecord();
        r.live = true;
        r.day = today.getDayOfWeek().name().substring(0, 3); // not exact case; map later
        // convert DayOfWeek to Sun..Sat abbreviation
        r.day = dayAbbr(today.getDayOfWeek().getValue());
        r.date = today.getMonth().name().substring(0, 3) + " " + today.getDayOfMonth(); // not standard month abbr; fix below
        r.date = monthAbbr(today.getMonthValue()) + " " + today.getDayOfMonth();
        r.min = (int) Math.round(tmin) + "°";
        r.max = (int) Math.round(tmax) + "°";
        r.wind = windDirToCompass(windDir) + (int) Math.round(windSpeed) + "G" + (int) Math.round(windGust);
        // simpler wind string parse expects direction letters then speed; rebuild as "E15" style
        r.wind = windDirToCompass(windDir) + (int) Math.round(windSpeed);
        if (windGust > windSpeed + 1) r.wind += "G" + (int) Math.round(windGust);
        r.seaCondition = "";
        r.condition = "WMO " + (int) wmo;
        r.probability = "Unknown";
        r.minTemp = tmin;
        r.maxTemp = tmax;
        r.windSpeed = windSpeed;
        r.windGust = windGust;
        r.windDirDeg = windDir;
        r.dayOfWeek = dayIndexFromJava(today.getDayOfWeek().getValue());
        r.month = today.getMonthValue();
        r.currentTemp = curTemp;
        r.humidity = humidity;
        r.pressure = pressure;
        r.precipitation = precip;

        LiveObservation obs = new LiveObservation();
        obs.record = r;
        obs.fetchedAt = java.time.ZonedDateTime.now(zone).toString();
        obs.raw.put("latitude", root.path("latitude").asDouble());
        obs.raw.put("longitude", root.path("longitude").asDouble());
        obs.raw.put("current", root.path("current"));
        obs.raw.put("daily", root.path("daily"));
        obs.raw.put("weather_code", (int) wmo);
        obs.raw.put("wmo_description", wmoDescription((int) wmo));
        return obs;
    }

    private static int dayIndexFromJava(int javaDayOfWeek) {
        // java: 1=Monday..7=Sunday -> our 0=Sunday..6=Saturday
        if (javaDayOfWeek == 7) return 0; // Sunday
        return javaDayOfWeek; // Monday=1..Saturday=6
    }

    private static String dayAbbr(int javaDayOfWeek) {
        String[] names = {"", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        return names[javaDayOfWeek];
    }

    private static String monthAbbr(int m) {
        String[] ms = {"", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        return ms[m];
    }

    private static String windDirToCompass(double deg) {
        String[] dirs = {"N","NNE","NE","ENE","E","ESE","SE","SSE","S","SSW","SW","WSW","W","WNW","NW","NNW"};
        int idx = (int) Math.round(deg / 22.5) % 16;
        if (idx < 0) idx += 16;
        return dirs[idx];
    }

    // Minimal WMO weather code description
    public static String wmoDescription(int code) {
        switch (code) {
            case 0: return "Clear sky";
            case 1: return "Mainly clear";
            case 2: return "Partly cloudy";
            case 3: return "Overcast";
            case 45: case 48: return "Fog";
            case 51: case 53: case 55: return "Drizzle";
            case 56: case 57: return "Freezing drizzle";
            case 61: case 63: case 65: return "Rain";
            case 66: case 67: return "Freezing rain";
            case 71: case 73: case 75: return "Snow";
            case 77: return "Snow grains";
            case 80: case 81: case 82: return "Rain showers";
            case 85: case 86: return "Snow showers";
            case 95: return "Thunderstorm";
            case 96: case 99: return "Thunderstorm with hail";
            default: return "Unknown";
        }
    }
}
