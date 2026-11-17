package com.trippact.trippact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.controllers.PackingController;
import com.trippact.trippact.models.PackingItem;
import com.trippact.trippact.models.PackingRepository;
import com.trippact.trippact.models.PackingService;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@SpringBootTest
@ActiveProfiles("test")
class PackingIntegrationTests extends DatabaseTestSupport {

    private static final long OWNER_ID = 101L;
    private static final long MEMBER_ID = 102L;
    private static final long OTHER_ID = 103L;
    private static final long OUTSIDER_ID = 104L;

    private static final String OWNER_EMAIL = "pack-owner@example.com";
    private static final String MEMBER_EMAIL = "pack-member@example.com";
    private static final String OTHER_EMAIL = "pack-other@example.com";
    private static final String OUTSIDER_EMAIL = "pack-outsider@example.com";

    private static final long MISSING_ID = 987654321L;

    @Autowired
    private PackingService packingService;
    @Autowired
    private PackingRepository packingRepo;
    @Autowired
    private RoomRepository roomRepo;

    private MockMvc mvc;
    private final List<Long> createdRoomIds = new ArrayList<>();

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView member = user(MEMBER_ID, MEMBER_EMAIL);
    private final UserView other = user(OTHER_ID, OTHER_EMAIL);
    private final UserView outsider = user(OUTSIDER_ID, OUTSIDER_EMAIL);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PackingController(packingService)).build();
    }

    @AfterEach
    void cleanUp() {
        for (Long roomId : createdRoomIds) {
            packingRepo.deleteAll(packingRepo.findByRoomId(roomId));
            roomRepo.deleteById(roomId);
        }
        createdRoomIds.clear();
    }

    private static UserView user(long id, String email) {
        return new UserView(id, "Display " + id, email, AccountRole.USER);
    }

    private Room roomWithMembers(String... memberEmails) {
        Room room = roomRepo.saveAndFlush(new Room(OWNER_ID, "Trip", "Paris",
                UUID.randomUUID().toString().substring(0, 6), new ArrayList<>(List.of(memberEmails))));
        createdRoomIds.add(room.getId());
        return room;
    }

    private Room room() {
        return roomWithMembers(OWNER_EMAIL, MEMBER_EMAIL, OTHER_EMAIL);
    }

    private PackingItem item(Room room, long addedBy, String name) {
        return packingRepo.save(new PackingItem(name, 1, room.getId(), addedBy));
    }

    private PackingItem claimedItem(Room room, long addedBy, long claimedBy, boolean packed) {
        PackingItem item = new PackingItem("Tent", 1, room.getId(), addedBy);
        item.setClaimedByUserId(claimedBy);
        item.setPacked(packed);
        return packingRepo.save(item);
    }

    private PackingItem reload(PackingItem item) {
        return packingRepo.findById(item.getId()).orElseThrow();
    }

    private ResultActions add(UserView user, long roomId, String name, String quantity) throws Exception {
        var request = post("/rooms/{roomId}/packing/add", roomId)
                .param("name", name)
                .param("quantity", quantity);
        if (user != null) {
            request.sessionAttr("user", user);
        }
        return mvc.perform(request);
    }

    private ResultActions act(UserView user, String action, long roomId, long itemId) throws Exception {
        var request = post("/rooms/{roomId}/packing/{itemId}/" + action, roomId, itemId);
        if (user != null) {
            request.sessionAttr("user", user);
        }
        return mvc.perform(request);
    }

    private static void assertStatus(ThrowingCallable call, int status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(status));
    }

    @Nested
    class Add {

        @Test
        void memberAdds() throws Exception {
            Room room = room();

            add(member, room.getId(), "  Tent  ", "2")
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingSuccess", "Packing item added successfully."));

            List<PackingItem> items = packingRepo.findByRoomId(room.getId());
            assertThat(items).hasSize(1);
            PackingItem saved = items.get(0);
            assertThat(saved.getName()).isEqualTo("Tent");
            assertThat(saved.getQuantity()).isEqualTo(2);
            assertThat(saved.getRoomId()).isEqualTo(room.getId());
            assertThat(saved.getAddedByUserId()).isEqualTo(MEMBER_ID);
            assertThat(saved.getClaimedByUserId()).isNull();
            assertThat(saved.isPacked()).isFalse();
        }

        @Test
        void ownerAdds() throws Exception {
            Room room = roomWithMembers(MEMBER_EMAIL);

            add(owner, room.getId(), "Tent", "1")
                    .andExpect(flash().attribute("packingSuccess", "Packing item added successfully."));

            assertThat(packingRepo.findByRoomId(room.getId())).hasSize(1);
        }

        @Test
        void maxLengthName() throws Exception {
            Room room = room();

            add(member, room.getId(), "x".repeat(100), "1")
                    .andExpect(flash().attribute("packingSuccess", "Packing item added successfully."));

            assertThat(packingRepo.findByRoomId(room.getId())).hasSize(1);
        }

        @Test
        void blankName() throws Exception {
            Room room = room();

            add(member, room.getId(), "   ", "1")
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingError", "Item name cannot be blank."));

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void longName() throws Exception {
            Room room = room();

            add(member, room.getId(), "x".repeat(101), "1")
                    .andExpect(flash().attribute("packingError", "Item name is too long."));

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void zeroQuantity() throws Exception {
            Room room = room();

            add(member, room.getId(), "Tent", "0")
                    .andExpect(flash().attribute("packingError", "Quantity must be at least 1."));

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void badQuantity() throws Exception {
            Room room = room();

            add(member, room.getId(), "Tent", "abc").andExpect(status().isBadRequest());

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void missingQuantity() throws Exception {
            Room room = room();

            mvc.perform(post("/rooms/{roomId}/packing/add", room.getId())
                    .param("name", "Tent")
                    .sessionAttr("user", member))
                    .andExpect(status().isBadRequest());

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void outsiderForbidden() throws Exception {
            Room room = room();

            add(outsider, room.getId(), "Tent", "1").andExpect(status().isForbidden());

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void noUser() throws Exception {
            Room room = room();

            add(null, room.getId(), "Tent", "1").andExpect(status().isUnauthorized());

            assertThat(packingRepo.findByRoomId(room.getId())).isEmpty();
        }

        @Test
        void unknownRoom() throws Exception {
            add(member, MISSING_ID, "Tent", "1").andExpect(status().isNotFound());
        }
    }

    @Nested
    class Delete {

        @Test
        void creatorDeletes() throws Exception {
            Room room = room();
            PackingItem item = item(room, MEMBER_ID, "Tent");

            act(member, "delete", room.getId(), item.getId())
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingSuccess", "Packing item deleted successfully."));

            assertThat(packingRepo.findById(item.getId())).isEmpty();
        }

        @Test
        void ownerDeletes() throws Exception {
            Room room = room();
            PackingItem item = item(room, MEMBER_ID, "Tent");

            act(owner, "delete", room.getId(), item.getId())
                    .andExpect(flash().attribute("packingSuccess", "Packing item deleted successfully."));

            assertThat(packingRepo.findById(item.getId())).isEmpty();
        }

        @Test
        void otherForbidden() throws Exception {
            Room room = room();
            PackingItem item = item(room, MEMBER_ID, "Tent");

            act(other, "delete", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(packingRepo.findById(item.getId())).isPresent();
        }

        @Test
        void outsiderForbidden() throws Exception {
            Room room = room();
            PackingItem item = item(room, MEMBER_ID, "Tent");

            act(outsider, "delete", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(packingRepo.findById(item.getId())).isPresent();
        }

        @Test
        void wrongRoom() throws Exception {
            Room room = room();
            Room otherRoom = room();
            PackingItem item = item(otherRoom, MEMBER_ID, "Tent");

            act(member, "delete", room.getId(), item.getId()).andExpect(status().isNotFound());

            assertThat(packingRepo.findById(item.getId())).isPresent();
        }

        @Test
        void unknownItem() throws Exception {
            Room room = room();

            act(member, "delete", room.getId(), MISSING_ID).andExpect(status().isNotFound());
        }

        @Test
        void noUser() throws Exception {
            Room room = room();
            PackingItem item = item(room, MEMBER_ID, "Tent");

            act(null, "delete", room.getId(), item.getId()).andExpect(status().isUnauthorized());

            assertThat(packingRepo.findById(item.getId())).isPresent();
        }
    }

    @Nested
    class Claim {

        @Test
        void memberClaims() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            act(member, "claim", room.getId(), item.getId())
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingSuccess", "Item claimed successfully."));

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }

        @Test
        void alreadyClaimed() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(other, "claim", room.getId(), item.getId())
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingError", "This item has already been claimed."));

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }

        @Test
        void claimOwnTwice() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(member, "claim", room.getId(), item.getId())
                    .andExpect(flash().attribute("packingError", "This item has already been claimed."));

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }

        @Test
        void outsiderForbidden() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            act(outsider, "claim", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).getClaimedByUserId()).isNull();
        }

        @Test
        void wrongRoom() throws Exception {
            Room room = room();
            Room otherRoom = room();
            PackingItem item = item(otherRoom, OWNER_ID, "Tent");

            act(member, "claim", room.getId(), item.getId()).andExpect(status().isNotFound());

            assertThat(reload(item).getClaimedByUserId()).isNull();
        }

        @Test
        void unknownItem() throws Exception {
            Room room = room();

            act(member, "claim", room.getId(), MISSING_ID).andExpect(status().isNotFound());
        }

        @Test
        void noUser() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            act(null, "claim", room.getId(), item.getId()).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class Unclaim {

        @Test
        void claimantUnclaims() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, true);

            act(member, "unclaim", room.getId(), item.getId())
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingSuccess", "Item unclaimed successfully."));

            PackingItem saved = reload(item);
            assertThat(saved.getClaimedByUserId()).isNull();
            assertThat(saved.isPacked()).isFalse();
        }

        @Test
        void otherForbidden() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, true);

            act(other, "unclaim", room.getId(), item.getId()).andExpect(status().isForbidden());

            PackingItem saved = reload(item);
            assertThat(saved.getClaimedByUserId()).isEqualTo(MEMBER_ID);
            assertThat(saved.isPacked()).isTrue();
        }

        @Test
        void ownerForbidden() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(owner, "unclaim", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }

        @Test
        void notClaimed() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            act(member, "unclaim", room.getId(), item.getId()).andExpect(status().isForbidden());
        }

        @Test
        void outsiderForbidden() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(outsider, "unclaim", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }

        @Test
        void wrongRoom() throws Exception {
            Room room = room();
            Room otherRoom = room();
            PackingItem item = claimedItem(otherRoom, OWNER_ID, MEMBER_ID, false);

            act(member, "unclaim", room.getId(), item.getId()).andExpect(status().isNotFound());

            assertThat(reload(item).getClaimedByUserId()).isEqualTo(MEMBER_ID);
        }
    }

    @Nested
    class Pack {

        @Test
        void markPacked() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(member, "pack", room.getId(), item.getId())
                    .andExpect(redirectedUrl("/rooms/" + room.getId()))
                    .andExpect(flash().attribute("packingSuccess", "Item marked as packed."));

            assertThat(reload(item).isPacked()).isTrue();
        }

        @Test
        void markUnpacked() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, true);

            act(member, "unpack", room.getId(), item.getId())
                    .andExpect(flash().attribute("packingSuccess", "Item marked as unpacked."));

            assertThat(reload(item).isPacked()).isFalse();
        }

        @Test
        void otherCannotPack() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(other, "pack", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).isPacked()).isFalse();
        }

        @Test
        void otherCannotUnpack() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, true);

            act(other, "unpack", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).isPacked()).isTrue();
        }

        @Test
        void unclaimedCannotPack() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            act(member, "pack", room.getId(), item.getId()).andExpect(status().isForbidden());

            assertThat(reload(item).isPacked()).isFalse();
        }

        @Test
        void outsiderForbidden() throws Exception {
            Room room = room();
            PackingItem item = claimedItem(room, OWNER_ID, MEMBER_ID, false);

            act(outsider, "pack", room.getId(), item.getId()).andExpect(status().isForbidden());
        }

        @Test
        void wrongRoom() throws Exception {
            Room room = room();
            Room otherRoom = room();
            PackingItem item = claimedItem(otherRoom, OWNER_ID, MEMBER_ID, false);

            act(member, "pack", room.getId(), item.getId()).andExpect(status().isNotFound());

            assertThat(reload(item).isPacked()).isFalse();
        }
    }

    @Nested
    class GetItems {

        @Test
        void memberSeesRoomItems() {
            Room room = room();
            Room otherRoom = room();
            PackingItem mine = item(room, MEMBER_ID, "Tent");
            item(otherRoom, MEMBER_ID, "Stove");

            List<PackingItem> items = packingService.getItems(room.getId(), member);

            assertThat(items).extracting("id").containsExactly(mine.getId());
        }

        @Test
        void ownerSeesItems() {
            Room room = roomWithMembers(MEMBER_EMAIL);
            item(room, MEMBER_ID, "Tent");

            assertThat(packingService.getItems(room.getId(), owner)).hasSize(1);
        }

        @Test
        void outsiderForbidden() {
            Room room = room();

            assertStatus(() -> packingService.getItems(room.getId(), outsider), 403);
        }

        @Test
        void noUser() {
            Room room = room();

            assertStatus(() -> packingService.getItems(room.getId(), null), 401);
        }

        @Test
        void unknownRoom() {
            assertStatus(() -> packingService.getItems(MISSING_ID, member), 404);
        }
    }

    @Nested
    class Concurrency {

        @Test
        void oneClaimWins() throws Exception {
            Room room = room();
            PackingItem item = item(room, OWNER_ID, "Tent");

            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch go = new CountDownLatch(1);

                Future<Integer> memberResult = pool.submit(claimTask(room, item, member, ready, go));
                Future<Integer> otherResult = pool.submit(claimTask(room, item, other, ready, go));

                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
                go.countDown();

                int memberStatus = memberResult.get(15, TimeUnit.SECONDS);
                int otherStatus = otherResult.get(15, TimeUnit.SECONDS);

                assertThat(List.of(memberStatus, otherStatus)).containsExactlyInAnyOrder(200, 409);
                long winnerId = memberStatus == 200 ? MEMBER_ID : OTHER_ID;
                assertThat(reload(item).getClaimedByUserId()).isEqualTo(winnerId);
            } finally {
                pool.shutdownNow();
            }
        }

        private Callable<Integer> claimTask(Room room, PackingItem item, UserView user,
                CountDownLatch ready, CountDownLatch go) {
            return () -> {
                ready.countDown();
                go.await();
                try {
                    packingService.claimItem(room.getId(), item.getId(), user);
                    return 200;
                } catch (ResponseStatusException e) {
                    return e.getStatusCode().value();
                }
            };
        }
    }
}