package com.trippact.trippact;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.controllers.WeatherController;
import com.trippact.trippact.weather.WeatherClient;
import com.trippact.trippact.weather.WeatherService;

@ExtendWith(MockitoExtension.class)
class WeatherControllerTests {

    private static final long ROOM_ID = 42L;

    @Mock
    private WeatherService weatherService;

    private MockMvc mvc;

    private final UserView member = new UserView(2L, "Display 2", "member@example.com", AccountRole.USER);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WeatherController(weatherService)).build();
    }

    private static WeatherClient.Weather weather() {
        List<BigDecimal> days = IntStream.range(0, 7).mapToObj(i -> new BigDecimal(i + ".5")).toList();
        List<BigDecimal> hours = IntStream.range(0, 168).mapToObj(i -> BigDecimal.valueOf(i)).toList();
        WeatherClient.Daily daily = new WeatherClient.Daily(
                List.of(0, 1, 2, 3, 45, 61, 95), days, days, days,
                List.of("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
                        "2026-12-05", "2026-12-06", "2026-12-07"));
        WeatherClient.Hourly hourly = new WeatherClient.Hourly(hours, hours);
        return new WeatherClient.Weather(daily, hourly);
    }

    @Test
    void returnsWeatherJson() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member)).thenReturn(weather());

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.daily.time.length()").value(7))
                .andExpect(jsonPath("$.daily.time[0]").value("2026-12-01"))
                .andExpect(jsonPath("$.daily.weather_code[5]").value(61))
                .andExpect(jsonPath("$.daily.temperature_2m_max[1]").value(1.5))
                .andExpect(jsonPath("$.hourly.temperature_2m.length()").value(168))
                .andExpect(jsonPath("$.hourly.precipitation_probability.length()").value(168));

        verify(weatherService).getForRoom(ROOM_ID, member);
    }

    @Test
    void noSessionUser() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, null))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in required."));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").value("Sign in required."));
    }

    @Test
    void nonMemberForbidden() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this room."));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("You are not a member of this room."));
    }

    @Test
    void unknownRoom() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found."));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Room not found."));
    }

    @Test
    void unknownLocation() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "No location found for Atlantis."));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("No location found for Atlantis."));
    }

    @Test
    void weatherUnavailable() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Weather is currently unavailable."));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Weather is currently unavailable."));
    }

    @Test
    void errorWithoutReasonUsesFallbackMessage() throws Exception {
        when(weatherService.getForRoom(ROOM_ID, member))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mvc.perform(get("/rooms/{roomId}/weather", ROOM_ID).sessionAttr("user", member))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Request failed."));
    }

    @Test
    void nonNumericRoomId() throws Exception {
        mvc.perform(get("/rooms/{roomId}/weather", "abc").sessionAttr("user", member))
                .andExpect(status().isBadRequest());
    }
}