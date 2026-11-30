package com.trippact.trippact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.weather.GeocodeClient;
import com.trippact.trippact.weather.WeatherClient;
import com.trippact.trippact.weather.WeatherService;

@ExtendWith(MockitoExtension.class)
class WeatherServiceTests {

    private static final long OWNER_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final long OUTSIDER_ID = 3L;
    private static final long ROOM_ID = 42L;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String MEMBER_EMAIL = "member@example.com";
    private static final String OUTSIDER_EMAIL = "outsider@example.com";

    private static final GeocodeClient.GeocodeCoord VANCOUVER = new GeocodeClient.GeocodeCoord(
            new BigDecimal("49.2827"), new BigDecimal("-123.1207"));

    @Mock
    private RoomRepository roomRepo;
    @Mock
    private GeocodeClient geocodeClient;
    @Mock
    private WeatherClient weatherClient;

    private WeatherService service;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView member = user(MEMBER_ID, MEMBER_EMAIL);
    private final UserView outsider = user(OUTSIDER_ID, OUTSIDER_EMAIL);

    @BeforeEach
    void setUp() {
        service = new WeatherService(roomRepo, geocodeClient, weatherClient);
    }

    private static UserView user(long id, String email) {
        return new UserView(id, "Display " + id, email, AccountRole.USER);
    }

    private Room roomWith(String destination, String... memberEmails) {
        Room room = new Room(OWNER_ID, "Trip", destination, "abc123", new ArrayList<>(List.of(memberEmails)));
        room.setId(ROOM_ID);
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));
        return room;
    }

    private static WeatherClient.Weather weather() {
        List<BigDecimal> days = IntStream.range(0, 7).mapToObj(i -> BigDecimal.valueOf(i)).toList();
        List<BigDecimal> hours = IntStream.range(0, 168).mapToObj(i -> BigDecimal.valueOf(i)).toList();
        WeatherClient.Daily daily = new WeatherClient.Daily(
                List.of(0, 1, 2, 3, 45, 61, 95), days, days, days,
                List.of("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
                        "2026-12-05", "2026-12-06", "2026-12-07"));
        WeatherClient.Hourly hourly = new WeatherClient.Hourly(hours, hours);
        return new WeatherClient.Weather(daily, hourly);
    }

    private static void assertFails(ThrowingCallable call, int status, String reason) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class, e -> {
            assertThat(e.getStatusCode().value()).isEqualTo(status);
            assertThat(e.getReason()).isEqualTo(reason);
        });
    }

    @Test
    void memberGetsWeather() {
        roomWith("Vancouver", OWNER_EMAIL, MEMBER_EMAIL);
        WeatherClient.Weather expected = weather();
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather("49.2827", "-123.1207")).thenReturn(expected);

        WeatherClient.Weather result = service.getForRoom(ROOM_ID, member);

        assertThat(result).isSameAs(expected);
        assertThat(result.hourly().temperature_2m()).hasSize(168);
        assertThat(result.hourly().precipitation_probability()).hasSize(168);
        assertThat(result.daily().time()).hasSize(7);
    }

    @Test
    void ownerNotInMembersGetsWeather() {
        roomWith("Vancouver", MEMBER_EMAIL);
        WeatherClient.Weather expected = weather();
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather("49.2827", "-123.1207")).thenReturn(expected);

        assertThat(service.getForRoom(ROOM_ID, owner)).isSameAs(expected);
    }

    @Test
    void destinationIsStripped() {
        roomWith("  Vancouver  ", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather("49.2827", "-123.1207")).thenReturn(weather());

        service.getForRoom(ROOM_ID, member);

        verify(geocodeClient).getCoord("Vancouver");
    }

    @Test
    void coordinatesArePlainStrings() {
        roomWith("Somewhere", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Somewhere")).thenReturn(
                new GeocodeClient.GeocodeCoord(new BigDecimal("1E-7"), new BigDecimal("1.5E+2")));
        when(weatherClient.getWeather("0.0000001", "150")).thenReturn(weather());

        service.getForRoom(ROOM_ID, member);

        verify(weatherClient).getWeather("0.0000001", "150");
    }

    @Test
    void noUserIsUnauthorized() {
        assertFails(() -> service.getForRoom(ROOM_ID, null), 401, "Sign in required.");

        verifyNoInteractions(roomRepo, geocodeClient, weatherClient);
    }

    @Test
    void unknownRoomIsNotFound() {
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.empty());

        assertFails(() -> service.getForRoom(ROOM_ID, member), 404, "Room not found.");

        verifyNoInteractions(geocodeClient, weatherClient);
    }

    @Test
    void nonMemberIsForbidden() {
        roomWith("Vancouver", OWNER_EMAIL, MEMBER_EMAIL);

        assertFails(() -> service.getForRoom(ROOM_ID, outsider), 403, "You are not a member of this room.");

        verifyNoInteractions(geocodeClient, weatherClient);
    }

    @Test
    void nullDestination() {
        roomWith(null, MEMBER_EMAIL);

        assertFails(() -> service.getForRoom(ROOM_ID, member), 404, "This room has no destination.");

        verifyNoInteractions(geocodeClient, weatherClient);
    }

    @Test
    void blankDestination() {
        roomWith("   ", MEMBER_EMAIL);

        assertFails(() -> service.getForRoom(ROOM_ID, member), 404, "This room has no destination.");

        verifyNoInteractions(geocodeClient, weatherClient);
    }

    @Test
    void unknownLocation() {
        roomWith("Atlantis", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Atlantis"))
                .thenThrow(new IllegalArgumentException("No location found for Atlantis"));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 404, "No location found for Atlantis.");

        verifyNoInteractions(weatherClient);
    }

    @Test
    void geocodeReturnsNullCoordinates() {
        roomWith("Atlantis", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Atlantis")).thenReturn(new GeocodeClient.GeocodeCoord(null, null));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 404, "No location found for Atlantis.");

        verifyNoInteractions(weatherClient);
    }

    @Test
    void geocodeApiDown() {
        roomWith("Vancouver", MEMBER_EMAIL);
        when(geocodeClient.getCoord(anyString())).thenThrow(new RestClientException("boom"));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 502, "Weather is currently unavailable.");

        verifyNoInteractions(weatherClient);
    }

    @Test
    void weatherApiDown() {
        roomWith("Vancouver", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather(anyString(), anyString())).thenThrow(new RestClientException("boom"));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 502, "Weather is currently unavailable.");
    }

    @Test
    void weatherIsNull() {
        roomWith("Vancouver", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather(anyString(), anyString())).thenReturn(null);

        assertFails(() -> service.getForRoom(ROOM_ID, member), 502, "Weather is currently unavailable.");
    }

    @Test
    void dailyIsNull() {
        roomWith("Vancouver", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather(anyString(), anyString()))
                .thenReturn(new WeatherClient.Weather(null, weather().hourly()));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 502, "Weather is currently unavailable.");
    }

    @Test
    void hourlyIsNull() {
        roomWith("Vancouver", MEMBER_EMAIL);
        when(geocodeClient.getCoord("Vancouver")).thenReturn(VANCOUVER);
        when(weatherClient.getWeather(anyString(), anyString()))
                .thenReturn(new WeatherClient.Weather(weather().daily(), null));

        assertFails(() -> service.getForRoom(ROOM_ID, member), 502, "Weather is currently unavailable.");
    }
}