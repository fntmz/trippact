package com.trippact.trippact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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
        private static final Long ROOM_ID = 42L;
        private static final Long ITINERARY_ITEM_ID = 6L;

        private static final String PANEL = "/rooms/" + ROOM_ID + "#itinerary-panel";

        private static final String TITLE = "Disneyland";
        private static final String DESCRIPTION = "Group visit to Disneyland";

        @Mock
        private RoomRepository roomRepo;

        @Mock
        private ItineraryRepository itineraryRepo;

        private MockMvc mvc;
        private LocalDateTime scheduledAt;

        private final UserView owner = user(OWNER_ID, "owner@example.com");

        private final UserView guest = user(GUEST_ID, "guest@example.com");

        private final UserView stranger = user(3L, "stranger@example.com");

        @BeforeEach
        void setup() {
                // CHANGED: real service runs permission and validation checks.
                var itineraryService = new ItineraryService(itineraryRepo, roomRepo);

                mvc = MockMvcBuilders
                                .standaloneSetup(new ItineraryController(itineraryService))
                                .build();

                // CHANGED: valid activity dates are in the future.
                scheduledAt = LocalDateTime.now()
                                .plusDays(7)
                                .withNano(0);
        }

        private static UserView user(long id, String email) {
                return new UserView(
                                id, "Display " + id, email, AccountRole.USER);
        }

        private void existingRoom() {
                Room room = new Room(
                                OWNER_ID,
                                "Trip",
                                "Paris",
                                "abc123",
                                new ArrayList<>(List.of(owner.email(), guest.email())));

                room.setId(ROOM_ID);

                when(roomRepo.findById(ROOM_ID))
                                .thenReturn(Optional.of(room));
        }

        private ItineraryItem existingItineraryItem() {
                // CHANGED: room ID and item ID are separate.
                ItineraryItem item = new ItineraryItem(
                                ROOM_ID,
                                OWNER_ID,
                                TITLE,
                                DESCRIPTION,
                                scheduledAt,
                                false);

                item.setId(ITINERARY_ITEM_ID);

                // CHANGED: this is the lookup used by the actual service.
                when(itineraryRepo.findByIdAndRoomId(
                                ITINERARY_ITEM_ID, ROOM_ID))
                                .thenReturn(Optional.of(item));

                return item;
        }

        // CHANGED: helpers keep requests consistent and allow omitted fields.
        private MockHttpServletRequestBuilder addRequest(
                        UserView user,
                        String title,
                        String description,
                        String date,
                        String cost) {

                var request = post(
                                "/rooms/{roomId}/itinerary/add", ROOM_ID)
                                .sessionAttr("user", user);

                if (title != null) {
                        request.param("title", title);
                }
                if (description != null) {
                        request.param("description", description);
                }
                if (date != null) {
                        request.param("scheduledAt", date);
                }
                if (cost != null) {
                        request.param("cost", cost);
                }

                return request;
        }

        private MockHttpServletRequestBuilder itemRequest(
                        String action, UserView user) {

                var request = post(
                                "/rooms/{roomId}/itinerary/{itemId}/{action}",
                                ROOM_ID, ITINERARY_ITEM_ID, action);

                if (user != null) {
                        request.sessionAttr("user", user);
                }

                return request;
        }

        private void verifySaved(
                        UserView proposer,
                        String description,
                        BigDecimal cost) {

                // CHANGED: verify the entity saved by the real service.
                var captor = ArgumentCaptor.forClass(ItineraryItem.class);
                verify(itineraryRepo).save(captor.capture());

                ItineraryItem item = captor.getValue();

                assertThat(item.getRoomId())
                                .isEqualTo(ROOM_ID.longValue());
                assertThat(item.getProposerId())
                                .isEqualTo(proposer.id().longValue());
                assertThat(item.getTitle()).isEqualTo(TITLE);
                assertThat(item.getDescription()).isEqualTo(description);
                assertThat(item.getScheduledAt()).isEqualTo(scheduledAt);
                assertThat(item.getCost()).isEqualTo(cost);
                assertThat(item.isApproved()).isFalse();
        }

        @Nested
        class AddItineraryItemTests {

                @Test
                void ownerAdds() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL));

                        verifySaved(
                                        owner, DESCRIPTION, new BigDecimal("100.00"));
                }

                @Test // CHANGED: previously missing.
                void ownerAddsNoCost() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), null))
                                        .andExpect(redirectedUrl(PANEL));

                        verifySaved(owner, DESCRIPTION, null);
                }

                @Test
                void guestAdds() throws Exception {
                        existingRoom();

                        // CHANGED: submitted and expected title have matching case.
                        mvc.perform(addRequest(
                                        guest, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL));

                        verifySaved(
                                        guest, DESCRIPTION, new BigDecimal("100.00"));
                }

                @Test
                void guestAddsNoCost() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        guest, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), null))
                                        .andExpect(redirectedUrl(PANEL));

                        verifySaved(guest, DESCRIPTION, null);
                }

                @Test
                void strangerCannotAdd() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        stranger, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(status().isForbidden());

                        verify(itineraryRepo, never()).save(any());
                }

                @Test
                void missingRoomIsNotFound() throws Exception {
                        when(roomRepo.findById(ROOM_ID))
                                        .thenReturn(Optional.empty());

                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(status().isNotFound());

                        verify(itineraryRepo, never()).save(any());
                }

                @Test
                void noUserIsUnauthorized() throws Exception {
                        // CHANGED: authentication fails before repository access.
                        mvc.perform(post(
                                        "/rooms/{roomId}/itinerary/add", ROOM_ID))
                                        .andExpect(status().isUnauthorized());

                        verifyNoInteractions(roomRepo, itineraryRepo);
                }

                @Test
                void acceptsBlankCostAndDescription() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, "",
                                        scheduledAt.toString(), ""))
                                        .andExpect(redirectedUrl(PANEL));

                        // CHANGED: blank optional descriptions are stored as null.
                        verifySaved(owner, null, null);
                }

                @Test
                void acceptsMissingDescription() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, null,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL));

                        verifySaved(owner, null, new BigDecimal("100.00"));
                }

                // CHANGED: each supplied value runs as a separate test case.
                @ParameterizedTest
                @NullAndEmptySource
                @ValueSource(strings = { "invalid-date" })
                void rejectsMissingOrInvalidDate(String date) throws Exception {
                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION, date, "100.00"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        // CHANGED: parsing fails before repository access.
                        verifyNoInteractions(roomRepo, itineraryRepo);
                }

                @Test
                void rejectsInvalidCost() throws Exception {
                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), "invalid-cost"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verifyNoInteractions(roomRepo, itineraryRepo);
                }

                @Test
                void rejectsPastDate() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        LocalDateTime.now().minusDays(1).toString(),
                                        "100.00"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verify(itineraryRepo, never()).save(any());
                }

                @ParameterizedTest
                @ValueSource(strings = {
                                "-100.00",
                                "11111111111",
                                "100.123"
                })
                void rejectsInvalidCostValues(String cost) throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, DESCRIPTION,
                                        scheduledAt.toString(), cost))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verify(itineraryRepo, never()).save(any());
                }

                @ParameterizedTest
                @NullAndEmptySource
                @ValueSource(strings = { " " })
                void rejectsMissingOrBlankTitle(String title) throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, title, DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verify(itineraryRepo, never()).save(any());
                }

                @Test
                void rejectsTooLongTitle() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, "A".repeat(101), DESCRIPTION,
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verify(itineraryRepo, never()).save(any());
                }

                @Test
                void rejectsTooLongDescription() throws Exception {
                        existingRoom();

                        mvc.perform(addRequest(
                                        owner, TITLE, "A".repeat(2001),
                                        scheduledAt.toString(), "100.00"))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("error"));

                        verify(itineraryRepo, never()).save(any());
                }
        }

        @Nested // CHANGED: approval tests are now discovered.
        class ApproveItineraryItemTests {

                @Test
                void ownerApproves() throws Exception {
                        existingRoom();
                        ItineraryItem item = existingItineraryItem();

                        mvc.perform(itemRequest("approve", owner))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("success"));

                        assertThat(item.isApproved()).isTrue();
                }

                @Test
                void guestCannotApprove() throws Exception {
                        existingRoom();

                        mvc.perform(itemRequest("approve", guest))
                                        .andExpect(status().isForbidden());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void strangerCannotApprove() throws Exception {
                        existingRoom();

                        mvc.perform(itemRequest("approve", stranger))
                                        .andExpect(status().isForbidden());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void missingRoomIsNotFound() throws Exception {
                        when(roomRepo.findById(ROOM_ID))
                                        .thenReturn(Optional.empty());

                        mvc.perform(itemRequest("approve", owner))
                                        .andExpect(status().isNotFound());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void missingItemIsNotFound() throws Exception {
                        existingRoom();

                        when(itineraryRepo.findByIdAndRoomId(
                                        ITINERARY_ITEM_ID, ROOM_ID))
                                        .thenReturn(Optional.empty());

                        mvc.perform(itemRequest("approve", owner))
                                        .andExpect(status().isNotFound());
                }

                @Test
                void noUserIsUnauthorized() throws Exception {
                        mvc.perform(itemRequest("approve", null))
                                        .andExpect(status().isUnauthorized());

                        verifyNoInteractions(roomRepo, itineraryRepo);
                }
        }

        @Nested // CHANGED: deletion tests are now discovered.
        class DeleteItineraryItemTests {

                @Test
                void ownerDeletes() throws Exception {
                        existingRoom();
                        ItineraryItem item = existingItineraryItem();

                        mvc.perform(itemRequest("delete", owner))
                                        .andExpect(redirectedUrl(PANEL))
                                        .andExpect(flash().attributeExists("success"));

                        verify(itineraryRepo).delete(item);
                }

                @Test
                void guestCannotDelete() throws Exception {
                        existingRoom();

                        // CHANGED: only the organizer can delete activities.
                        mvc.perform(itemRequest("delete", guest))
                                        .andExpect(status().isForbidden());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void strangerCannotDelete() throws Exception {
                        existingRoom();

                        mvc.perform(itemRequest("delete", stranger))
                                        .andExpect(status().isForbidden());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void missingRoomIsNotFound() throws Exception {
                        when(roomRepo.findById(ROOM_ID))
                                        .thenReturn(Optional.empty());

                        mvc.perform(itemRequest("delete", owner))
                                        .andExpect(status().isNotFound());

                        verifyNoInteractions(itineraryRepo);
                }

                @Test
                void missingItemIsNotFound() throws Exception {
                        existingRoom();

                        when(itineraryRepo.findByIdAndRoomId(
                                        ITINERARY_ITEM_ID, ROOM_ID))
                                        .thenReturn(Optional.empty());

                        mvc.perform(itemRequest("delete", owner))
                                        .andExpect(status().isNotFound());

                        verify(itineraryRepo, never())
                                        .delete(any(ItineraryItem.class));
                }

                @Test
                void noUserIsUnauthorized() throws Exception {
                        mvc.perform(itemRequest("delete", null))
                                        .andExpect(status().isUnauthorized());

                        verifyNoInteractions(roomRepo, itineraryRepo);
                }
        }
}
