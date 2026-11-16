package com.trippact.trippact.models;

import com.trippact.trippact.account.AccountService.UserView;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PackingService {

    private final PackingRepository packingRepo;
    private final RoomRepository roomRepo;

    public PackingService(PackingRepository packingRepo,
                          RoomRepository roomRepo) {
        this.packingRepo = packingRepo;
        this.roomRepo = roomRepo;
    }

    // Get all packing items in a room.
    public List<PackingItem> getItems(Long roomId, UserView user) {
        requireMember(roomId, user);
        return packingRepo.findByRoomId(roomId);
    }

    // Any room member can add a packing item.
    public PackingItem addItem(Long roomId, UserView user,
                               String name, int quantity) {
        requireMember(roomId, user);

        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Item name cannot be blank.");
        }

        String cleanedName = name.strip();

        if (cleanedName.length() > 100) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Item name is too long.");
        }

        if (quantity < 1) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Quantity must be at least 1.");
        }

        PackingItem item = new PackingItem(
            cleanedName, quantity, roomId, user.id());

        return packingRepo.save(item);
    }

    // Only the item creator or room owner can delete it.
    public void deleteItem(Long roomId, Long itemId, UserView user) {
        Room room = requireMember(roomId, user);
        PackingItem item = requireItem(roomId, itemId);

        boolean isCreator = user.id().equals(item.getAddedByUserId());
        boolean isOwner = user.id().equals(room.getOwnerId());

        if (!isCreator && !isOwner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        packingRepo.delete(item);
    }

    // Any room member can claim an unclaimed item.
    // Lock the item to prevent two users from claiming it simultaneously.
    @Transactional
    public void claimItem(Long roomId, Long itemId, UserView user) {
        requireMember(roomId, user);

        PackingItem item = requireItemForUpdate(roomId, itemId);

        if (item.getClaimedByUserId() != null) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Item is already claimed.");
        }

        item.setClaimedByUserId(user.id());
        packingRepo.save(item);
    }

    // Only the current claimant can unclaim an item.
    @Transactional
    public void unclaimItem(Long roomId, Long itemId, UserView user) {
        requireMember(roomId, user);

        PackingItem item = requireItemForUpdate(roomId, itemId);

        if (!user.id().equals(item.getClaimedByUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        item.setClaimedByUserId(null);
        item.setPacked(false);
        packingRepo.save(item);
    }

    // Only the claimant can mark an item packed or unpacked.
    @Transactional
    public void setPacked(Long roomId, Long itemId,
                          UserView user, boolean packed) {
        requireMember(roomId, user);

        PackingItem item = requireItemForUpdate(roomId, itemId);

        if (!user.id().equals(item.getClaimedByUserId())) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only the claimant can change packed status.");
        }

        item.setPacked(packed);
        packingRepo.save(item);
    }

    // Verify that the user belongs to the room.
    private Room requireMember(Long roomId, UserView user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        Room room = roomRepo.findById(roomId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Room not found."));

        boolean isOwner = user.id().equals(room.getOwnerId());
        boolean isMember = room.getMembers().contains(user.email());

        if (!isOwner && !isMember) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return room;
    }

    // Verify that the packing item belongs to the requested room.
    private PackingItem requireItem(Long roomId, Long itemId) {
        PackingItem item = packingRepo.findById(itemId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Packing item not found."));

        if (!roomId.equals(item.getRoomId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return item;
    }

    // Lock and verify an item before modifying its claim or packed status.
    // Must be called from a transactional service method.
    private PackingItem requireItemForUpdate(Long roomId, Long itemId) {
        PackingItem item = packingRepo.findByIdForUpdate(itemId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Packing item not found."));

        if (!roomId.equals(item.getRoomId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return item;
    }
}