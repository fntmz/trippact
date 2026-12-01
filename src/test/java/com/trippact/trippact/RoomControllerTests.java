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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.controllers.RoomController;
import com.trippact.trippact.controllers.RoomController.ExpenseRow;
import com.trippact.trippact.controllers.RoomController.SettlementRow;
import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.Expense;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.expense.ExpenseService;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.voting.VotingService;
import com.trippact.trippact.models.PackingService;

@ExtendWith(MockitoExtension.class)
class RoomControllerTests {

    private static final long OWNER_ID = 1L;
    private static final long GUEST_ID = 2L;
    private static final long STRANGER_ID = 3L;
    private static final long ROOM_ID = 42L;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String GUEST_EMAIL = "guest@example.com";
    private static final String STRANGER_EMAIL = "stranger@example.com";

    @Mock
    private RoomRepository roomRepo;
    @Mock
    private UserRepository users;
    @Mock
    private ItineraryRepository itineraryRepo;
    @Mock
    private VotingService votingService;
    @Mock
    private PackingService packingService;
    @Mock
    private ExpenseService expenseService;
    @Mock
    private ExpenseRepository expenseRepo;

    private MockMvc mvc;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView guest = user(GUEST_ID, GUEST_EMAIL);
    private final UserView stranger = user(STRANGER_ID, STRANGER_EMAIL);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new RoomController(roomRepo, users, itineraryRepo, votingService, packingService,
                        expenseService, expenseRepo))
                .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".jsp"))
                .build();
    }

    // helpers

    private static UserView user(long id, String email) {
        return new UserView(id, "Display " + id, email, AccountRole.USER);
    }

    private static Room room(long id, long ownerId, String code, String... members) {
        Room room = new Room(ownerId, "Trip", "Paris", code, new ArrayList<>(List.of(members)));
        room.setId(id);
        return room;
    }

    private Room newRoom() {
        return room(ROOM_ID, OWNER_ID, "abc123", OWNER_EMAIL, GUEST_EMAIL);
    }

    private Room existingRoom() {
        Room room = newRoom();
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));
        return room;
    }

    private void noRoom() {
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.empty());
    }

    private static AppUser account(long id, String displayName, String email) {
        AppUser account = new AppUser(displayName, email, "hash", AccountRole.USER);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private static Expense expense(String description, String currency, String amount, String amountCad, long payerId) {
        return new Expense(ROOM_ID, description, currency, new BigDecimal(amount), new BigDecimal(amountCad),
                2, payerId, List.of(OWNER_ID, GUEST_ID));
    }

    @Nested
    class Dashboard {

        @Test
        void getRooms() throws Exception {
            // should return rooms the user is in
            Room ownedByGuest = room(10, GUEST_ID, "aaaaaa");
            Room guestIsMember = room(11, OWNER_ID, "bbbbbb", GUEST_EMAIL);
            Room unrelated = room(12, OWNER_ID, "cccccc", STRANGER_EMAIL);
            when(roomRepo.findAll()).thenReturn(List.of(ownedByGuest, guestIsMember, unrelated));

            mvc.perform(get("/dashboard").sessionAttr("user", guest))
                    .andExpect(status().isOk())
                    .andExpect(view().name("dashboard"))
                    .andExpect(model().attribute("currentUser", guest))
                    .andExpect(model().attribute("rooms", List.of(ownedByGuest, guestIsMember)));
        }

        @Test
        void getNoRooms() throws Exception {
            // user is not a member of any rooms should return an empty list
            when(roomRepo.findAll()).thenReturn(List.of(room(12, OWNER_ID, "cccccc", OWNER_EMAIL)));

            mvc.perform(get("/dashboard").sessionAttr("user", stranger))
                    .andExpect(status().isOk())
                    .andExpect(view().name("dashboard"))
                    .andExpect(model().attribute("rooms", List.of()));
        }
    }

    @Nested
    class CreateRoom {

        @Test
        void postRoomWithFields() throws Exception {
            // create a room with all the fields and stripped whitespace
            mvc.perform(post("/rooms/create")
                    .param("name", "  Summer Trip ")
                    .param("destination", " Lisbon  ")
                    .sessionAttr("user", owner))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/dashboard"));

            ArgumentCaptor<Room> saved = ArgumentCaptor.forClass(Room.class);
            verify(roomRepo).save(saved.capture());
            Room room = saved.getValue();
            assertThat(room.getOwnerId()).isEqualTo(OWNER_ID);
            assertThat(room.getName()).isEqualTo("Summer Trip");
            assertThat(room.getDestination()).isEqualTo("Lisbon");
            assertThat(room.getTripCode()).matches("[a-z0-9]{6}");
            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL);
        }

        @Test
        void tripCodeCollision() throws Exception {
            // if trip code is already taken it should generate a new one and save the room
            // with that code
            when(roomRepo.findByTripCode(anyString())).thenReturn(new Room()).thenReturn(null);

            mvc.perform(post("/rooms/create")
                    .param("name", "Trip")
                    .param("destination", "Rome")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/dashboard"));

            ArgumentCaptor<String> checkedCodes = ArgumentCaptor.forClass(String.class);
            verify(roomRepo, times(2)).findByTripCode(checkedCodes.capture());

            ArgumentCaptor<Room> saved = ArgumentCaptor.forClass(Room.class);
            verify(roomRepo).save(saved.capture());
            assertThat(saved.getValue().getTripCode()).isEqualTo(checkedCodes.getAllValues().get(1));
        }

        @Test
        void rejectsBlankName() throws Exception {
            mvc.perform(post("/rooms/create")
                    .param("name", "   ")
                    .param("destination", "Rome")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/dashboard"))
                    .andExpect(flash().attribute("error", "Enter a trip name and destination."));

            verify(roomRepo, never()).save(any());
        }

        @Test
        void rejectsBlankDestination() throws Exception {
            mvc.perform(post("/rooms/create")
                    .param("name", "Trip")
                    .param("destination", "")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/dashboard"))
                    .andExpect(flash().attribute("error", "Enter a trip name and destination."));

            verify(roomRepo, never()).save(any());
        }

        @Test
        void missingParam() throws Exception {
            // missing params should return a bad request
            mvc.perform(post("/rooms/create")
                    .param("name", "Trip")
                    .sessionAttr("user", owner))
                    .andExpect(status().isBadRequest());

            verify(roomRepo, never()).save(any());
        }
    }

    @Nested
    class GetRoom {

        @Test
        void memberView() throws Exception {
            // get votes and ininerary for the room and return the room view
            Room room = existingRoom();
            List<AppUser> memberAccounts = List.of();
            List<ItineraryItem> items = List.of(
                    new ItineraryItem(ROOM_ID, OWNER_ID, "Museum", null, LocalDateTime.of(2026, 12, 20, 10, 0), false));
            when(users.findByEmailIn(room.getMembers())).thenReturn(memberAccounts);
            when(itineraryRepo.findByRoomIdOrderByScheduledAtAsc(ROOM_ID)).thenReturn(items);

            MvcResult result = mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isOk())
                    .andExpect(view().name("room"))
                    .andExpect(model().attribute("room", room))
                    .andExpect(model().attribute("members", memberAccounts))
                    .andExpect(model().attribute("itinerary", items))
                    // a room with no expenses gets empty lists, not "unavailable"
                    .andExpect(model().attribute("expenses", List.of()))
                    .andExpect(model().attribute("expenseSettlements", List.of()))
                    .andReturn();

            verify(votingService).summaryFor(ROOM_ID, guest);
            assertThat(result.getModelAndView().getModel()).containsKey("votes");
        }

        @Test
        void expensesAndBalances() throws Exception {
            // expenses and balances should show member names instead of user ids
            Room room = existingRoom();
            when(users.findByEmailIn(room.getMembers())).thenReturn(List.of(
                    account(OWNER_ID, "Olivia", OWNER_EMAIL),
                    account(GUEST_ID, "Gabe", GUEST_EMAIL)));
            when(expenseService.listForRoom(ROOM_ID, guest)).thenReturn(List.of(
                    expense("Dinner", "CAD", "40.00", "40.00", OWNER_ID),
                    expense("Museum", "USD", "10.00", "13.91", GUEST_ID)));
            when(expenseService.settlementsFor(ROOM_ID, guest)).thenReturn(List.of(
                    new ExpenseService.Settlement(GUEST_ID, OWNER_ID, new BigDecimal("13.05"))));

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("expenses", List.of(
                            new ExpenseRow("Dinner", "Olivia", "CAD", new BigDecimal("40.00"), new BigDecimal("40.00")),
                            new ExpenseRow("Museum", "Gabe", "USD", new BigDecimal("10.00"), new BigDecimal("13.91")))))
                    .andExpect(model().attribute("expenseSettlements", List.of(
                            new SettlementRow("Gabe", "Olivia", new BigDecimal("13.05")))));
        }

        @Test
        void formerMemberInExpensesAndBalances() throws Exception {
            // someone who paid or owes money and then left the room should not break the page
            Room room = existingRoom();
            when(users.findByEmailIn(room.getMembers())).thenReturn(List.of(account(OWNER_ID, "Olivia", OWNER_EMAIL)));
            when(expenseService.listForRoom(ROOM_ID, owner)).thenReturn(List.of(
                    expense("Taxi", "CAD", "30.00", "30.00", STRANGER_ID)));
            when(expenseService.settlementsFor(ROOM_ID, owner)).thenReturn(List.of(
                    new ExpenseService.Settlement(OWNER_ID, STRANGER_ID, new BigDecimal("15.00"))));

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("expenses", List.of(
                            new ExpenseRow("Taxi", "Former member", "CAD", new BigDecimal("30.00"), new BigDecimal("30.00")))))
                    .andExpect(model().attribute("expenseSettlements", List.of(
                            new SettlementRow("Olivia", "Former member", new BigDecimal("15.00")))));
        }

        @Test
        void ownerView() throws Exception {
            // owner should be able to view the room
            Room room = room(ROOM_ID, OWNER_ID, "abc123", GUEST_EMAIL);
            when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isOk())
                    .andExpect(view().name("room"));
        }

        @Test
        void guestIsForbidden() throws Exception {
            existingRoom();

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verify(users, never()).findByEmailIn(any());
            verifyNoInteractions(votingService, itineraryRepo, expenseService);
        }

        @Test
        void notFound() throws Exception {
            noRoom();

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verifyNoInteractions(votingService, itineraryRepo, expenseService);
        }
    }

    @Nested
    class EditDestination {

        @Test
        void ownerUpdates() throws Exception {
            // owner should be able to update the destination and it should be stripped of
            // whitespace
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "  Tokyo ")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            assertThat(room.getDestination()).isEqualTo("Tokyo");
            verify(roomRepo).save(room);
        }

        @Test
        void blankRejected() throws Exception {
            // blank destination should return an error
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "   ")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID))
                    .andExpect(flash().attribute("error", "Enter a destination."));

            assertThat(room.getDestination()).isEqualTo("Paris");
            verify(roomRepo, never()).save(any());
        }

        @Test
        void guestIsForbidden() throws Exception {
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "Tokyo")
                    .sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            assertThat(room.getDestination()).isEqualTo("Paris");
            verify(roomRepo, never()).save(any());
        }

        @Test
        void notFound() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "Tokyo")
                    .sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verify(roomRepo, never()).save(any());
        }
    }

    @Nested
    class JoinRoom {

        @Test
        void unknownCode() throws Exception {
            // unknown trip code should return error
            when(roomRepo.findByTripCode("zzzzzz")).thenReturn(null);

            mvc.perform(post("/rooms/join").param("tripCode", "zzzzzz").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/dashboard"))
                    .andExpect(flash().attribute("error", "No room was found with that trip code."));

            verify(roomRepo, never()).save(any());
        }

        @Test
        void normalizedQuery() throws Exception {
            // trip code should be stripped of whitespace and lowercased before searching
            Room room = newRoom();
            when(roomRepo.findByTripCode("abc123")).thenReturn(room);

            mvc.perform(post("/rooms/join").param("tripCode", "  ABC123 ").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            verify(roomRepo).findByTripCode("abc123");
        }

        @Test
        void addMember() throws Exception {
            Room room = newRoom();
            when(roomRepo.findByTripCode("abc123")).thenReturn(room);

            mvc.perform(post("/rooms/join").param("tripCode", "abc123").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL, GUEST_EMAIL, STRANGER_EMAIL);
            verify(roomRepo).save(room);
        }

        @Test
        void existingMember() throws Exception {
            // if the user is already a member of the room it should not save the room again
            Room room = newRoom();
            when(roomRepo.findByTripCode("abc123")).thenReturn(room);

            mvc.perform(post("/rooms/join").param("tripCode", "abc123").sessionAttr("user", guest))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL, GUEST_EMAIL);
            verify(roomRepo, never()).save(any());
        }
    }

    @Nested
    class LeaveRoom {

        @Test
        void memberLeaves() throws Exception {
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(redirectedUrl("/dashboard"));

            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL);
            verify(roomRepo).save(room);
        }

        @Test
        void ownerCannotLeave() throws Exception {
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isForbidden());

            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL, GUEST_EMAIL);
            verify(roomRepo, never()).save(any());
        }

        @Test
        void guestIsForbidden() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verify(roomRepo, never()).save(any());
        }

        @Test
        void notFound() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class DeleteRoom {

        @Test
        void ownerDeletesRoomAndExpenses() throws Exception {
            // deleting a room should also delete its expenses
            existingRoom();
            List<Expense> expenses = List.of(
                    expense("Dinner", "CAD", "40.00", "40.00", OWNER_ID),
                    expense("Museum", "USD", "10.00", "13.91", GUEST_ID));
            when(expenseRepo.findByRoomId(ROOM_ID)).thenReturn(expenses);

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/dashboard"));

            verify(expenseRepo).deleteAll(expenses);
            verify(roomRepo).deleteById(ROOM_ID);
        }

        @Test
        void guestIsForbidden() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            verify(roomRepo, never()).deleteById(any());
            verifyNoInteractions(expenseRepo);
        }

        @Test
        void notFound() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verify(roomRepo, never()).deleteById(any());
            verifyNoInteractions(expenseRepo);
        }
    }
}