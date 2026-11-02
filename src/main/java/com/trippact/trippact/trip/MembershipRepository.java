package com.trippact.trippact.trip;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipRepository extends JpaRepository<TripMembership, Long> {
    @EntityGraph(attributePaths = {"trip", "trip.organizer"})
    List<TripMembership> findByUserIdOrderByTripIdDesc(Long userId);

    Optional<TripMembership> findByTripIdAndUserId(Long tripId, Long userId);
    boolean existsByTripIdAndUserId(Long tripId, Long userId);

    @EntityGraph(attributePaths = "user")
    List<TripMembership> findByTripIdOrderByIdAsc(Long tripId);

    long countByTripId(Long tripId);

    // Remove managed memberships before deleting the room so Hibernate tracks both deletions.
    void deleteAllByTripId(Long tripId);
}
