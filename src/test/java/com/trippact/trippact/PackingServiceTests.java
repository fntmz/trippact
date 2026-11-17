package com.trippact.trippact;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PackingServiceTests {

    private PackingRepository packingRepo;
    private RoomRepository roomRepo;
    private PackingService service;

    private UserView owner;
    private UserView member;
    private UserView outsider;
    private Room room;

    @BeforeEach
    void setup() {
        packingRepo = mock(PackingRepository.class);
        roomRepo = mock(RoomRepository.class);
        service = new PackingService(packingRepo, roomRepo);

        owner = new UserView(
            1L, "Owner", "owner@test.com", AccountRole.USER
        );

        member = new UserView(
            2L, "Member", "member@test.com", AccountRole.USER
        );

        outsider = new UserView(
            3L, "Outsider", "outsider@test.com", AccountRole.USER
        );

        room = new Room(
            1L, "Test Trip", "Vancouver", "ABC123",
            new ArrayList<>(List.of(
                "owner@test.com",
                "member@test.com"
            ))
        );

        room.setId(10L);

        when(roomRepo.findById(10L))
            .thenReturn(Optional.of(room));
    }

    @Test
    void memberCanAddItem() {
        when(packingRepo.save(any(PackingItem.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        PackingItem item = service.addItem(
            10L, member, "Tent", 2
        );

        assertThat(item.getName()).isEqualTo("Tent");
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getRoomId()).isEqualTo(10L);
        assertThat(item.getAddedByUserId()).isEqualTo(2L);
        assertThat(item.getClaimedByUserId()).isNull();
        assertThat(item.isPacked()).isFalse();

        verify(packingRepo).save(item);
    }

    @Test
    void blankNameIsRejected() {
        assertThatThrownBy(() ->
            service.addItem(10L, member, "   ", 1)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).save(any());
    }

    @Test
    void invalidQuantityIsRejected() {
        assertThatThrownBy(() ->
            service.addItem(10L, member, "Tent", 0)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).save(any());
    }

    @Test
    void outsiderCannotAddItem() {
        assertThatThrownBy(() ->
            service.addItem(10L, outsider, "Tent", 1)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).save(any());
    }

    @Test
    void creatorCanDeleteItem() {
        PackingItem item = createItem();

        when(packingRepo.findById(5L))
            .thenReturn(Optional.of(item));

        service.deleteItem(10L, 5L, member);

        verify(packingRepo).delete(item);
    }

    @Test
    void otherMemberCannotDeleteItem() {
        PackingItem item = createItem();

        when(packingRepo.findById(5L))
            .thenReturn(Optional.of(item));

        UserView other = new UserView(
            4L, "Other", "other@test.com", AccountRole.USER
        );

        room.getMembers().add("other@test.com");

        assertThatThrownBy(() ->
            service.deleteItem(10L, 5L, other)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).delete(any());
    }

    @Test
    void ownerCanDeleteAnotherMembersItem() {
        PackingItem item = createItem();

        when(packingRepo.findById(5L))
            .thenReturn(Optional.of(item));

        service.deleteItem(10L, 5L, owner);

        verify(packingRepo).delete(item);
    }

    @Test
    void memberCanClaimUnclaimedItem() {
        PackingItem item = createItem();

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        service.claimItem(10L, 5L, member);

        assertThat(item.getClaimedByUserId()).isEqualTo(2L);

        verify(packingRepo).findByIdForUpdate(5L);
        verify(packingRepo).save(item);
    }

    @Test
    void alreadyClaimedItemCannotBeClaimedAgain() {
        PackingItem item = createItem();
        item.setClaimedByUserId(1L);

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        assertThatThrownBy(() ->
            service.claimItem(10L, 5L, member)
        )
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> {
                ResponseStatusException response =
                    (ResponseStatusException) exception;

                assertThat(response.getStatusCode())
                    .isEqualTo(HttpStatus.CONFLICT);
            });

        verify(packingRepo).findByIdForUpdate(5L);
        verify(packingRepo, never()).save(any());
    }

    @Test
    void outsiderCannotClaimItem() {
        assertThatThrownBy(() ->
            service.claimItem(10L, 5L, outsider)
        )
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> {
                ResponseStatusException response =
                    (ResponseStatusException) exception;

                assertThat(response.getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            });

        verify(packingRepo, never()).findByIdForUpdate(any());
        verify(packingRepo, never()).save(any());
    }

    @Test
    void claimantCanUnclaimItem() {
        PackingItem item = createItem();
        item.setClaimedByUserId(2L);
        item.setPacked(true);

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        service.unclaimItem(10L, 5L, member);

        assertThat(item.getClaimedByUserId()).isNull();
        assertThat(item.isPacked()).isFalse();

        verify(packingRepo).findByIdForUpdate(5L);
        verify(packingRepo).save(item);
    }

    @Test
    void nonClaimantCannotUnclaimItem() {
        PackingItem item = createItem();
        item.setClaimedByUserId(2L);

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        assertThatThrownBy(() ->
            service.unclaimItem(10L, 5L, owner)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).save(any());
    }

    @Test
    void claimantCanMarkItemPacked() {
        PackingItem item = createItem();
        item.setClaimedByUserId(2L);

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        service.setPacked(10L, 5L, member, true);

        assertThat(item.isPacked()).isTrue();

        verify(packingRepo).findByIdForUpdate(5L);
        verify(packingRepo).save(item);
    }

    @Test
    void unclaimedItemCannotBeMarkedPacked() {
        PackingItem item = createItem();

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        assertThatThrownBy(() ->
            service.setPacked(10L, 5L, member, true)
        ).isInstanceOf(ResponseStatusException.class);

        verify(packingRepo, never()).save(any());
    }

    @Test
    void cannotAccessItemFromDifferentRoom() {
        PackingItem item = createItem();
        item.setRoomId(20L);

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        assertThatThrownBy(() ->
            service.claimItem(10L, 5L, member)
        )
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception -> {
                ResponseStatusException response =
                    (ResponseStatusException) exception;

                assertThat(response.getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            });

        verify(packingRepo, never()).save(any());
    }

    @Test
    void claimUsesLockingRepositoryMethod() {
        PackingItem item = createItem();

        when(packingRepo.findByIdForUpdate(5L))
            .thenReturn(Optional.of(item));

        service.claimItem(10L, 5L, member);

        verify(packingRepo).findByIdForUpdate(5L);
        verify(packingRepo, never()).findById(5L);
    }

    private PackingItem createItem() {
        PackingItem item = new PackingItem(
            "Tent", 2, 10L, 2L
        );

        item.setId(5L);
        return item;
    }
}