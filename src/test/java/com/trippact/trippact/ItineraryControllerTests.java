package com.trippact.trippact;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.controllers.ItineraryController;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.itinerary.ItineraryService;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@ExtendWith(MockitoExtension.class)
public class ItineraryControllerTests {
    private static final Long OWNER_ID = 1L;
    private static final Long GUEST_ID = 2L;
    private static final Long STRANGER_ID = 3L;
    private static final Long ROOM_ID = 42L;
    private static final Long ITINERARY_ITEM_ID = 6L;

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
            LocalDateTime scheduledAt = LocalDateTime.now();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "disneyland")
                    .param("description", "5 grown ahh dudes going to disneyland")
                    .param("scheduledAt", scheduledAt.toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).add(ROOM_ID, owner, "disneyland", "5 grown ahh dudes going to disneyland", scheduledAt, new BigDecimal("100.00"));
        }
        void ownerAddsNoCost() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = LocalDateTime.now();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "disneyland")
                    .param("description", "5 grown ahh dudes going to disneyland")
                    .param("scheduledAt", scheduledAt.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).add(ROOM_ID, owner, "disneyland", "5 grown ahh dudes going to disneyland", scheduledAt, null);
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

           verify(itineraryServ, times(1)).add(ROOM_ID, guest, "disneyland", "5 grown ahh dudes going to disneyland", scheduledAt, new BigDecimal("100.00"));
        }
        @Test
        void guestAddsNoCost() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = LocalDateTime.now();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", guest)
                    .param("title", "Disneyland")
                    .param("description", "5 grown ahh dudes going to disneyland")
                    .param("scheduledAt", scheduledAt.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));

           verify(itineraryServ, times(1)).add(ROOM_ID, guest, "disneyland", "5 grown ahh dudes going to disneyland", scheduledAt, null);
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
        void rejectsBlankCostandDescriptionAdds() throws Exception {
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
        void rejectsMissingFields() throws Exception {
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
        @Test
        void rejectsInvalidDate() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", "invalid-date")
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test   
        void rejectsPastDate() throws Exception {
            existingRoom();
            LocalDateTime pastDate = LocalDateTime.now().minusDays(1);
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", pastDate.toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void rejectsInvalidCost() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "invalid-cost"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void rejectsNegativeCost() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "-100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
         @Test   
        void rejectsTooLongCost() throws Exception {
            existingRoom();
            String longCost = "1".repeat(11); // 11 digits
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", longCost))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void rejectsTooManyDecimalPlacesInCost() throws Exception {
            existingRoom();
            String invalidCost = "100.123"; // 3 decimal places
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", invalidCost))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void rejectsTooLongTitle() throws Exception {
            existingRoom();
            String longTitle = "A".repeat(101);
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", longTitle)
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        
        @Test
        void rejectsBlankTitle() throws Exception {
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
        void rejectsNullTitle() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("description", "Description")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }
        @Test
        void rejectsNullDescription() throws Exception {
            existingRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }   
        @Test
        void rejectsTooLongDescription() throws Exception {
            existingRoom();
            String longDescription = "A".repeat(2001);
            mvc.perform(post("/rooms/{roomId}/itinerary/add", ROOM_ID)
                    .sessionAttr("user", owner)
                    .param("title", "New Item")
                    .param("description", longDescription)
                    .param("scheduledAt", LocalDateTime.now().toString())
                    .param("cost", "100.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attributeExists("error"));
            verify(itineraryServ, times(1)).add(any(Long.class), any(UserView.class), anyString(), anyString(), any(LocalDateTime.class), any());
        }    
    }
    class ApproveItineraryItemTests {
        @Test
        void ownerApproves() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).approve(ROOM_ID, ITINERARY_ITEM_ID, owner);
        }
        @Test
        void rejectsGuestApproves() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", guest))
                .andExpect(status().isForbidden());
            verify(itineraryServ, never()).approve(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test
        void rejectsStrangerApproves() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", stranger))
                .andExpect(status().isForbidden());
            verify(itineraryServ, never()).approve(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noRoomApproves() throws Exception {
            noRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().isNotFound());
            verify(itineraryServ, never()).approve(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noItemApproves() throws Exception {
            existingRoom();
            when(itineraryRepo.findById(ITINERARY_ITEM_ID)).thenReturn(Optional.empty());
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().isNotFound());
            verify(itineraryServ, never()).approve(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noUserApproves() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID))
                .andExpect(status().isUnauthorized());
            verify(itineraryServ, never()).approve(any(Long.class), any(Long.class), any(UserView.class));
        }       
    }
    class DeleteItineraryItemTests {
        @Test
        void ownerDeletes() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).delete(ROOM_ID, ITINERARY_ITEM_ID, owner);
        }
        @Test
        void guestDeletes() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", guest))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL));
            verify(itineraryServ, times(1)).delete(ROOM_ID, ITINERARY_ITEM_ID, guest);
        }
        @Test
        void rejectsStrangerDeletes() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", stranger))
                .andExpect(status().isForbidden());
            verify(itineraryServ, never()).delete(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noRoomDeletes() throws Exception {
            noRoom();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().isNotFound());
            verify(itineraryServ, never()).delete(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noItemDeletes() throws Exception {
            existingRoom();
            when(itineraryRepo.findById(ITINERARY_ITEM_ID)).thenReturn(Optional.empty());
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                .andExpect(status().isNotFound());
            verify(itineraryServ, never()).delete(any(Long.class), any(Long.class), any(UserView.class));
        }
        @Test 
        void noUserDeletes() throws Exception {
            existingRoom();
            existingItineraryItem();
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID))
                .andExpect(status().isUnauthorized());
            verify(itineraryServ, never()).delete(any(Long.class), any(Long.class), any(UserView.class));
        }
    }

    
}
