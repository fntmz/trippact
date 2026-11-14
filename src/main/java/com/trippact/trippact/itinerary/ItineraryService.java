package com.trippact.trippact.itinerary;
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
        if (!room.getMembers().contains(user.email()) || room.getOwnerId()!=user.id()) {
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
}
