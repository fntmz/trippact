package com.trippact.trippact.itinerary;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
public interface ItineraryRepository extends JpaRepository<ItineraryItem, Long> {
    List<ItineraryItem> findByRoomIdOrderByDatetimePostedAsc(Long roomId);
}
