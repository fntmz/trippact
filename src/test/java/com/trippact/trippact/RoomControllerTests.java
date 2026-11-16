package com.trippact.trippact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.controllers.RoomController;

@ExtendWith(MockitoExtension.class)
class RoomControllerTest {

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

    private MockMvc mvc;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView guest = user(GUEST_ID, GUEST_EMAIL);
    private final UserView stranger = user(STRANGER_ID, STRANGER_EMAIL);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new RoomController(roomRepo, users))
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

    private Room existingRoom() {
        Room room = room(ROOM_ID, OWNER_ID, "abc123", OWNER_EMAIL, GUEST_EMAIL);
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));
        return room;
    }

    private void noRoom() {
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.empty());
    }

    @Nested
    class Dashboard {

        @Test
        void listsOnlyRoomsTheUserOwnsOrBelongsTo() throws Exception {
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
        void returnsEmptyListWhenUserHasNoRooms() throws Exception {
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
        void createsRoomWithStrippedFieldsGeneratedCodeAndOrganizerAsFirstMember() throws Exception {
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
        void regeneratesTripCodeWhenFirstOneIsAlreadyTaken() throws Exception {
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
        void missingParameterReturnsBadRequest() throws Exception {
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
        void memberSeesRoomAndMembers() throws Exception {
            Room room = existingRoom();
            List<AppUser> memberAccounts = List.of();
            when(users.findByEmailIn(room.getMembers())).thenReturn(memberAccounts);

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isOk())
                    .andExpect(view().name("room"))
                    .andExpect(model().attribute("room", room))
                    .andExpect(model().attribute("members", memberAccounts));
        }

        @Test
        void ownerNotInMembersListCanStillView() throws Exception {
            Room room = room(ROOM_ID, OWNER_ID, "abc123", GUEST_EMAIL);
            when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isOk())
                    .andExpect(view().name("room"));
        }

        @Test
        void nonMemberIsForbidden() throws Exception {
            existingRoom();

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verify(users, never()).findByEmailIn(any());
        }

        @Test
        void unknownRoomIsNotFound() throws Exception {
            noRoom();

            mvc.perform(get("/rooms/{id}", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class EditDestination {

        @Test
        void ownerUpdatesDestinationStripped() throws Exception {
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "  Tokyo ")
                    .sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            assertThat(room.getDestination()).isEqualTo("Tokyo");
            verify(roomRepo).save(room);
        }

        @Test
        void blankDestinationIsRejectedAndNotSaved() throws Exception {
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
        void nonOwnerMemberIsForbidden() throws Exception {
            Room room = existingRoom();

            mvc.perform(post("/rooms/{id}/destination", ROOM_ID)
                    .param("destination", "Tokyo")
                    .sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            assertThat(room.getDestination()).isEqualTo("Paris");
            verify(roomRepo, never()).save(any());
        }

        @Test
        void unknownRoomIsNotFound() throws Exception {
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
        void unknownCodeShowsError() throws Exception {
            when(roomRepo.findByTripCode("zzzzzz")).thenReturn(null);

            mvc.perform(post("/rooms/join").param("tripCode", "zzzzzz").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/dashboard"))
                    .andExpect(flash().attribute("error", "No room was found with that trip code."));

            verify(roomRepo, never()).save(any());
        }

        @Test
        void codeIsStrippedAndLowercasedBeforeLookup() throws Exception {
            Room room = existingRoom();
            when(roomRepo.findByTripCode("abc123")).thenReturn(room);

            mvc.perform(post("/rooms/join").param("tripCode", "  ABC123 ").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            verify(roomRepo).findByTripCode("abc123");
        }

        @Test
        void newUserIsAddedAsMemberAndSaved() throws Exception {
            Room room = existingRoom();
            when(roomRepo.findByTripCode("abc123")).thenReturn(room);

            mvc.perform(post("/rooms/join").param("tripCode", "abc123").sessionAttr("user", stranger))
                    .andExpect(redirectedUrl("/rooms/" + ROOM_ID));

            assertThat(room.getMembers()).containsExactly(OWNER_EMAIL, GUEST_EMAIL, STRANGER_EMAIL);
            verify(roomRepo).save(room);
        }

        @Test
        void existingMemberIsNotAddedTwiceOrResaved() throws Exception {
            Room room = existingRoom();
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
        void memberLeavesAndRoomIsSaved() throws Exception {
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
        void nonMemberCannotLeave() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", stranger))
                    .andExpect(status().isForbidden());

            verify(roomRepo, never()).save(any());
        }

        @Test
        void unknownRoomIsNotFound() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{id}/leave", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class DeleteRoom {

        @Test
        void ownerDeletesRoom() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(redirectedUrl("/dashboard"));

            verify(roomRepo).deleteById(ROOM_ID);
        }

        @Test
        void nonOwnerMemberCannotDelete() throws Exception {
            existingRoom();

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", guest))
                    .andExpect(status().isForbidden());

            verify(roomRepo, never()).deleteById(any());
        }

        @Test
        void unknownRoomIsNotFound() throws Exception {
            noRoom();

            mvc.perform(post("/rooms/{id}/delete", ROOM_ID).sessionAttr("user", owner))
                    .andExpect(status().isNotFound());

            verify(roomRepo, never()).deleteById(any());
        }
    }
}