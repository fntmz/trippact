package com.trippact.trippact.weather;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.trippact.trippact.weather.WeatherClient.Weather;

@Component
public class WeatherClient {
    public record Weather(Daily daily, Hourly hourly) {
    }

    public record Daily(
            List<Integer> weather_code,
            List<BigDecimal> precipitation_probability_max,
            List<BigDecimal> temperature_2m_max,
            List<BigDecimal> temperature_2m_min,
            List<String> time) {
    }

    public record Hourly(
            List<BigDecimal> temperature_2m,
            List<BigDecimal> precipitation_probability) {
    }

    private final RestClient weatherClient;

    public WeatherClient(RestClient.Builder builder) {
        this.weatherClient = builder.clone().baseUrl("https://api.open-meteo.com/v1").build();
    }

    public Weather getWeather(String lat, String lon) {
        return weatherClient.get().uri(uriBuilder -> uriBuilder.path("/forecast").queryParam("latitude", lat)
                .queryParam("longitude", lon)
                .queryParam("daily", "weather_code,precipitation_probability_max,temperature_2m_max,temperature_2m_min")
                .queryParam("hourly", "temperature_2m,precipitation_probability").queryParam("timezone", "auto")
                .build())
                .retrieve().body(Weather.class);
    }
}