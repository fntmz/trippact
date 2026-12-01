package com.trippact.trippact.weather;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final RoomRepository roomRepo;
    private final GeocodeClient geocodeClient;
    private final WeatherClient weatherClient;

    public WeatherService(RoomRepository roomRepo, GeocodeClient geocodeClient, WeatherClient weatherClient) {
        this.roomRepo = roomRepo;
        this.geocodeClient = geocodeClient;
        this.weatherClient = weatherClient;
    }

    public WeatherClient.Weather getForRoom(Long roomId, UserView user) {
        Room room = requireMember(roomId, user);

        String destination = room.getDestination() == null ? "" : room.getDestination().strip();
        if (destination.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This room has no destination.");
        }

        GeocodeClient.GeocodeCoord coord = locate(destination);
        return forecast(coord);
    }

    private GeocodeClient.GeocodeCoord locate(String destination) {
        GeocodeClient.GeocodeCoord coord;
        try {
            coord = geocodeClient.getCoord(destination);
        } catch (IllegalArgumentException e) {
            throw noLocation(destination);
        } catch (RestClientException e) {
            log.warn("Open-Meteo city lookup failed", e);
            throw unavailable();
        }

        if (coord == null || coord.latitude() == null || coord.longitude() == null) {
            throw noLocation(destination);
        }
        return coord;
    }

    private WeatherClient.Weather forecast(GeocodeClient.GeocodeCoord coord) {
        WeatherClient.Weather weather;
        try {
            weather = weatherClient.getWeather(
                    coord.latitude().toPlainString(), coord.longitude().toPlainString());
        } catch (RestClientException e) {
            log.warn("Open-Meteo forecast request failed", e);
            throw unavailable();
        }

        if (weather == null || weather.daily() == null || weather.hourly() == null) {
            log.warn("Open-Meteo returned an incomplete forecast");
            throw unavailable();
        }
        return weather;
    }

    private Room requireMember(Long roomId, UserView user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in required.");
        }

        Room room = roomRepo.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found."));

        boolean isOwner = user.id().equals(room.getOwnerId());
        boolean isMember = room.getMembers().contains(user.email());

        if (!isOwner && !isMember) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this room.");
        }
        return room;
    }

    private ResponseStatusException noLocation(String destination) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No location found for " + destination + ".");
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Weather is currently unavailable.");
    }
}
