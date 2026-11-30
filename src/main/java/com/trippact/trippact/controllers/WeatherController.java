package com.trippact.trippact.controllers;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.weather.WeatherService;

import jakarta.servlet.http.HttpSession;

@RestController
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping("/rooms/{roomId}/weather")
    public ResponseEntity<?> getWeather(@PathVariable("roomId") Long roomId, HttpSession session) {
        var user = (UserView) session.getAttribute("user");
        try {
            return ResponseEntity.ok(weatherService.getForRoom(roomId, user));
        } catch (ResponseStatusException e) {
            String message = e.getReason() != null ? e.getReason() : "Request failed.";
            return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", message));
        }
    }
}