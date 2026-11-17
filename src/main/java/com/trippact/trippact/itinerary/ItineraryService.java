package com.trippact.trippact.itinerary;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@Service 
@Transactional(readOnly = true)
public class ItineraryService {
    private final ItineraryRepository itinerary;
    private final RoomRepository room;

    public ItineraryService(ItineraryRepository itinerary, RoomRepository room) {
        this.itinerary = itinerary;
        this.room = room;
    }

    private Room requireRoom(Long roomId) {
        return room.findById(roomId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private void requireMember(Room room, UserView user) {
        if (!room.getMembers().contains(user.email()) && room.getOwnerId()!=user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
    private void requireOwner(Room room, UserView user) {
        if (room.getOwnerId()!=user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
    private ItineraryItem findInRoom(Long itineraryId, Long roomId) {
        return itinerary.findByIdAndRoomId(itineraryId, roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    public List<ItineraryItem> listForRoom(Long roomId, UserView user) {
        requireMember(requireRoom(roomId), user);
        return itinerary.findByRoomIdOrderByScheduledAtAsc(roomId);
    }

    @Transactional
    public void approve(Long roomId, Long itineraryId, UserView user) {
        requireOwner(requireRoom(roomId), user);
        findInRoom(itineraryId, roomId).setApproved(true);
    }
    @Transactional
    public void delete(Long roomId, Long itineraryId, UserView user) {
        requireOwner(requireRoom(roomId), user);
        ItineraryItem item = findInRoom(itineraryId, roomId);
        itinerary.delete(item);
    }
    @Transactional
    public ItineraryItem add(Long roomId, UserView user, String title, String description,LocalDateTime scheduledAt, BigDecimal cost) {
    requireMember(requireRoom(roomId), user);

    if (title == null || title.isBlank()) {
        throw new IllegalArgumentException("Enter an activity title.");
    }
    if (title.strip().length() > 100) {
        throw new IllegalArgumentException("Title must be 100 characters or fewer.");
    }
    if (description != null && description.length() > 2000) {
        throw new IllegalArgumentException("Description must be 2000 characters or fewer.");
    }
    if (scheduledAt == null) {
        throw new IllegalArgumentException("Pick a date and time.");
    }
    if (!scheduledAt.isAfter(LocalDateTime.now())) {
        throw new IllegalArgumentException("Pick a date and time in the future.");
    }
    if (cost != null){
        if (cost.compareTo(BigDecimal.ZERO) < 0){
            throw new IllegalArgumentException("Cost must be a positive number.");
        }
        if (cost.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("Cost can have at most 2 decimal places.");
        }
        if (cost.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("Cost must be less than 99,999,999.99");
        }


    }
    String cleanDescription = (description == null || description.isBlank()) ? null : description.strip();
    return itinerary.save(new ItineraryItem(roomId, user.id(), title.strip(), cleanDescription, scheduledAt, false, cost));
    }
}
