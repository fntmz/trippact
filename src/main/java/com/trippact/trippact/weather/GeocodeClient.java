package com.trippact.trippact.weather;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class GeocodeClient {
    public record GeocodeCoord(BigDecimal latitude, BigDecimal longitude) {
    }

    public record GeocodeResponse(List<GeocodeCoord> results) {
    };

    private final RestClient geocodeClient;

    public GeocodeClient(RestClient.Builder builder) {
        this.geocodeClient = builder.clone().baseUrl("https://geocoding-api.open-meteo.com/v1").build();
    }

    public GeocodeCoord getCoord(String name) {
        GeocodeResponse geocodeResponse = geocodeClient.get()
                .uri(uriBuilder -> uriBuilder.path("/search").queryParam("name", name).queryParam("count", 1)
                        .queryParam("language", "en").queryParam("format", "json").build())
                .retrieve().body(GeocodeResponse.class);
        if (geocodeResponse == null || geocodeResponse.results() == null || geocodeResponse.results().isEmpty()) {
            throw new IllegalArgumentException("No location found for " + name);
        }
        GeocodeCoord temp = geocodeResponse.results().getFirst();
        return temp;
    }
}