package com.trippact.trippact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.controllers.RoomController;
import com.trippact.trippact.controllers.ItineraryController;
import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.itinerary.ItineraryService;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.voting.VotingService;

@ExtendWith(MockitoExtension.class)
public class ItineraryControllerTests {
    private static final long OWNER_ID = 1L;
    private static final long GUEST_ID = 2L;
    private static final long STRANGER_ID = 3L;
    private static final long ROOM_ID = 42L;
    private static final long ITINERARY_ITEM_ID = 6L;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String GUEST_EMAIL = "guest@example.com";
    private static final String STRANGER_EMAIL = "stranger@example.com";
    private static final String PANEL = "/rooms/" + ROOM_ID + "#itinerary-panel";

    @Mock
    private RoomRepository roomRepo;
    @Mock
    private UserRepository users;
    @Mock
    private ItineraryRepository itineraryRepo;
    @Mock
    private ItineraryService itineraryServ;

    private MockMvc mvc;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView guest = user(GUEST_ID, GUEST_EMAIL);
    private final UserView stranger = user(STRANGER_ID, STRANGER_EMAIL);

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new ItineraryController(itineraryServ))
                .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".jsp"))
                .build();
    }
    private static UserView user(long id, String email) {
        return new UserView(id, "Display " + id, email, AccountRole.USER);
    }
    private static Room room(long id, long ownerId, String code, String... members) {
        Room room = new Room(ownerId, "Trip", "Paris", code, new ArrayList<>(List.of(members)));
        room.setId(id);
        return room;
    }
    private Room existingRoom() {
        Room room = room(ROOM_ID, OWNER_ID, "abc123", OWNER_EMAIL, GUEST_EMAIL);
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));
        return room;
    }

    private void noRoom() {
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.empty());
    }

    private ItineraryItem existingItineraryItem() {
        ItineraryItem item = new ItineraryItem(ITINERARY_ITEM_ID, OWNER_ID, "Title", "Description", LocalDateTime.now(), false, null);
        when(itineraryRepo.findById(ITINERARY_ITEM_ID)).thenReturn(Optional.of(item));
        return item;
    }
    @Nested 
    class AddItineraryItemTests {
        @Test
        void ownerAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void guestAdds() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = LocalDateTime.now();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", guest)
                    .param("title", "Disneyland")
                    .param("description", "5 grown ahh dudes going to disneyland")
                    .param("scheduledAt", scheduledAt.toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));

            ArgumentCaptor<ItineraryItem> captor = ArgumentCaptor.forClass(ItineraryItem.class);
            verify(itineraryRepo).save(captor.capture());
            ItineraryItem savedItem = captor.getValue();
            assertThat(savedItem.getRoomId()).isEqualTo(ROOM_ID);   
            assertThat(savedItem.getProposerId()).isEqualTo(GUEST_ID);
            assertThat(savedItem.getTitle()).isEqualTo("Disneyland");
            assertThat(savedItem.getDescription()).isEqualTo("5 grown ahh dudes going to disneyland");
            assertThat(savedItem.getScheduledAt()).isEqualTo(scheduledAt);
            assertThat(savedItem.getCost()).isEqualTo(new BigDecimal("100.00"));
            assertThat(savedItem.isApproved()).isFalse();
        }
        @Test
        void strangerAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", stranger)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().isForbidden());
            verifyNoInteractions(itineraryServ);
        }
        @Test
        void noRoomAdds() throws Exception {
            noRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().isNotFound());
            verifyNoInteractions(itineraryServ);
        }
        @Test
        void noUserAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().isUnauthorized());
            verifyNoInteractions(itineraryServ);
        }
        @Test
        void invalidDataAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void blankCostandDescriptionAdds() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = LocalDateTime.now();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "")
                    .param("scheduledAt", scheduledAt.toString())
                    .param("cost", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            ArgumentCaptor<ItineraryItem> captor = ArgumentCaptor.forClass(ItineraryItem.class);
            verify(itineraryRepo).save(captor.capture());
            ItineraryItem savedItem = captor.getValue();
            assertThat(savedItem.getRoomId()).isEqualTo(ROOM_ID);   
            assertThat(savedItem.getProposerId()).isEqualTo(OWNER_ID);
            assertThat(savedItem.getTitle()).isEqualTo("New Item");
            assertThat(savedItem.getDescription()).isEqualTo("");
            assertThat(savedItem.getScheduledAt()).isEqualTo(scheduledAt);
            assertThat(savedItem.getCost()).isNull();
        }
        @Test
        void invalidCostAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "-10.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void missingFieldsAdds() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
    }
    
  
    
}
