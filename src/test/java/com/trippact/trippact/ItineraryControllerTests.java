package com.trippact.trippact;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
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
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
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
    private ItineraryRepository itineraryRepo;

    private MockMvc mvc;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView guest = user(GUEST_ID, GUEST_EMAIL);
    private final UserView stranger = user(STRANGER_ID, STRANGER_EMAIL);

    @BeforeEach
    void setup() {
        // The real service runs on top of the mocked repositories, so the
        // permission checks, validation and 404s are all actually tested.
        ItineraryService itineraryServ = new ItineraryService(itineraryRepo, roomRepo);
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
        ItineraryItem item = new ItineraryItem(ROOM_ID, GUEST_ID, "Title", "Description",
                LocalDateTime.now().plusDays(1), false, null);
        when(itineraryRepo.findByIdAndRoomId(ITINERARY_ITEM_ID, ROOM_ID)).thenReturn(Optional.of(item));
        return item;
    }

    private static LocalDateTime nextWeek() {
        return LocalDateTime.now().plusDays(7).truncatedTo(ChronoUnit.MINUTES);
    }

    // A null argument means "leave that field out of the request completely".
    private MockHttpServletRequestBuilder addRequest(UserView who, String title, String description,
                                                     String scheduledAt, String cost) {
        MockHttpServletRequestBuilder request = post("/rooms/{roomId}/itinerary/add", ROOM_ID);
        if (who != null) {
            request.sessionAttr("user", who);
        }
        if (title != null) {
            request.param("title", title);
        }
        if (description != null) {
            request.param("description", description);
        }
        if (scheduledAt != null) {
            request.param("scheduledAt", scheduledAt);
        }
        if (cost != null) {
            request.param("cost", cost);
        }
        return request;
    }

    private ItineraryItem savedItem() {
        ArgumentCaptor<ItineraryItem> captor = ArgumentCaptor.forClass(ItineraryItem.class);
        verify(itineraryRepo).save(captor.capture());
        return captor.getValue();
    }

    // expects a redirect back to the tab with an error message, and nothing saved
    private void assertRejected(MockHttpServletRequestBuilder request, String message) throws Exception {
        mvc.perform(request)
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(PANEL))
                .andExpect(flash().attribute("error", message));
        verify(itineraryRepo, never()).save(any());
    }

    @Nested
    class AddItineraryItemTests {

        @Test
        void ownerAdds() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = nextWeek();

            mvc.perform(addRequest(owner, "disneyland", "5 grown ahh dudes going to disneyland",
                    scheduledAt.toString(), "100.00"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            ItineraryItem saved = savedItem();
            assertThat(saved.getRoomId()).isEqualTo(ROOM_ID);
            assertThat(saved.getProposerId()).isEqualTo(OWNER_ID);
            assertThat(saved.getTitle()).isEqualTo("disneyland");
            assertThat(saved.getDescription()).isEqualTo("5 grown ahh dudes going to disneyland");
            assertThat(saved.getScheduledAt()).isEqualTo(scheduledAt);
            assertThat(saved.getCost()).isEqualByComparingTo("100.00");
            assertThat(saved).extracting("approved").isEqualTo(false);
        }

        @Test
        void ownerAddsNoCost() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = nextWeek();

            mvc.perform(addRequest(owner, "disneyland", "5 grown ahh dudes going to disneyland",
                    scheduledAt.toString(), null))
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            assertThat(savedItem().getCost()).isNull();
        }

        @Test
        void guestAdds() throws Exception {
            existingRoom();
            LocalDateTime scheduledAt = nextWeek();

            mvc.perform(addRequest(guest, "Disneyland", "5 grown ahh dudes going to disneyland",scheduledAt.toString(), "100.00"))
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            ItineraryItem saved = savedItem();
            assertThat(saved.getProposerId()).isEqualTo(GUEST_ID);
            assertThat(saved.getTitle()).isEqualTo("Disneyland");
            assertThat(saved.getCost()).isEqualByComparingTo("100.00");
        }

        @Test
        void guestAddsNoCost() throws Exception {
            existingRoom();

            mvc.perform(addRequest(guest, "Disneyland", "5 grown ahh dudes going to disneyland",nextWeek().toString(), null))
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            assertThat(savedItem().getCost()).isNull();
        }

        @Test
        void strangerAdds() throws Exception {
            existingRoom();

            mvc.perform(addRequest(stranger, "New Item", "Description", nextWeek().toString(), "100.00"))
                    .andExpect(status().isForbidden());

            verify(itineraryRepo, never()).save(any());
        }

        @Test
        void noRoomAdds() throws Exception {
            noRoom();

            mvc.perform(addRequest(owner, "New Item", "Description", nextWeek().toString(), "100.00"))
                    .andExpect(status().isNotFound());

            verify(itineraryRepo, never()).save(any());
        }

        @Test
        void noUserAdds() throws Exception {
            mvc.perform(addRequest(null, "New Item", "Description", nextWeek().toString(), "100.00"))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(roomRepo, itineraryRepo);
        }

        @Test
        void blankCostAndDescriptionAreStoredAsNull() throws Exception {
            // description and cost are optional; blank values are saved as null
            existingRoom();
            LocalDateTime scheduledAt = nextWeek();

            mvc.perform(addRequest(owner, "New Item", "", scheduledAt.toString(), ""))
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            ItineraryItem saved = savedItem();
            assertThat(saved.getRoomId()).isEqualTo(ROOM_ID);
            assertThat(saved.getProposerId()).isEqualTo(OWNER_ID);
            assertThat(saved.getTitle()).isEqualTo("New Item");
            assertThat(saved.getDescription()).isNull();
            assertThat(saved.getScheduledAt()).isEqualTo(scheduledAt);
            assertThat(saved.getCost()).isNull();
        }

        @Test
        void nullDescriptionIsAllowed() throws Exception {
            existingRoom();

            mvc.perform(addRequest(owner, "New Item", null, nextWeek().toString(), "100.00"))
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity proposed."));

            assertThat(savedItem().getDescription()).isNull();
        }

        @Test
        void rejectsMissingFields() throws Exception {
            // no date and no cost in the request should show an error, not crash
            existingRoom();

            assertRejected(addRequest(owner, "New Item", "Description", null, null),
                    "Pick a date and time.");
        }

        @Test
        void rejectsInvalidDate() throws Exception {
            // the controller rejects an unreadable date before the service is called
            assertRejected(addRequest(owner, "New Item", "Description", "invalid-date", "100.00"),
                    "Enter a valid date and time.");

            verifyNoInteractions(roomRepo);
        }

        @Test
        void rejectsPastDate() throws Exception {
            existingRoom();
            String pastDate = LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.MINUTES).toString();

            assertRejected(addRequest(owner, "New Item", "Description", pastDate, "100.00"),
                    "Pick a date and time in the future.");
        }

        @Test
        void rejectsInvalidCost() throws Exception {
            assertRejected(addRequest(owner, "New Item", "Description", nextWeek().toString(), "invalid-cost"),
                    "Enter a valid cost, like 25.50.");

            verifyNoInteractions(roomRepo);
        }

        @Test
        void rejectsNegativeCost() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, "New Item", "Description", nextWeek().toString(), "-100.00"),
                    "Cost can't be negative.");
        }

        @Test
        void rejectsTooLongCost() throws Exception {
            // 11 digits is above what DECIMAL(10,2) can hold
            existingRoom();
            String longCost = "1".repeat(11);

            assertRejected(addRequest(owner, "New Item", "Description", nextWeek().toString(), longCost),
                    "Cost can't be more than 99,999,999.99.");
        }

        @Test
        void rejectsTooManyDecimalPlacesInCost() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, "New Item", "Description", nextWeek().toString(), "100.123"),
                    "Cost can have at most 2 decimal places.");
        }

        @Test
        void rejectsTooLongTitle() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, "A".repeat(101), "Description", nextWeek().toString(), "100.00"),
                    "Title must be 100 characters or fewer.");
        }

        @Test
        void rejectsBlankTitle() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, "", "Description", nextWeek().toString(), "100.00"),
                    "Enter an activity title.");
        }

        @Test
        void rejectsNullTitle() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, null, "Description", nextWeek().toString(), "100.00"),
                    "Enter an activity title.");
        }

        @Test
        void rejectsTooLongDescription() throws Exception {
            existingRoom();

            assertRejected(addRequest(owner, "New Item", "A".repeat(2001), nextWeek().toString(), "100.00"),
                    "Description must be 2000 characters or fewer.");
        }
    }

    @Nested
    class ApproveItineraryItemTests {

        @Test
        void ownerApproves() throws Exception {
            existingRoom();
            ItineraryItem item = existingItineraryItem();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity approved."));

            assertThat(item).extracting("approved").isEqualTo(true);
        }

        @Test
        void rejectsGuestApproves() throws Exception {
            // only the organizer can approve; the owner check happens before any lookup
            existingRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void rejectsStrangerApproves() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void noRoomApproves() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void noItemApproves() throws Exception {
            // the item must exist in this room
            existingRoom();
            when(itineraryRepo.findByIdAndRoomId(ITINERARY_ITEM_ID, ROOM_ID)).thenReturn(Optional.empty());

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().isNotFound());
        }

        @Test
        void noUserApproves() throws Exception {
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/approve", ROOM_ID, ITINERARY_ITEM_ID))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(roomRepo, itineraryRepo);
        }
    }

    @Nested
    class DeleteItineraryItemTests {

        @Test
        void ownerDeletes() throws Exception {
            existingRoom();
            ItineraryItem item = existingItineraryItem();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl(PANEL))
                    .andExpect(flash().attribute("success", "Activity deleted."));

            verify(itineraryRepo).delete(item);
        }

        @Test
        void rejectsGuestDeletes() throws Exception {
            // only the organizer can delete, even a member who proposed the activity
            existingRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void rejectsStrangerDeletes() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void noRoomDeletes() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verifyNoInteractions(itineraryRepo);
        }

        @Test
        void noItemDeletes() throws Exception {
            existingRoom();
            when(itineraryRepo.findByIdAndRoomId(ITINERARY_ITEM_ID, ROOM_ID)).thenReturn(Optional.empty());

            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID)
                    .sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verify(itineraryRepo, never()).delete(any());
        }

        @Test
        void noUserDeletes() throws Exception {
            mvc.perform(post("/rooms/{roomId}/itinerary/{itemId}/delete", ROOM_ID, ITINERARY_ITEM_ID))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(roomRepo, itineraryRepo);
        }
    }
}
