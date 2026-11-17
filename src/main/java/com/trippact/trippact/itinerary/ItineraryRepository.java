package com.trippact.trippact.itinerary;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
public interface ItineraryRepository extends JpaRepository<ItineraryItem, Long> {
    List<ItineraryItem> findByRoomIdOrderByScheduledAtAsc(Long roomId);
    Optional<ItineraryItem> findByIdAndRoomId(Long id, Long roomId);
}
