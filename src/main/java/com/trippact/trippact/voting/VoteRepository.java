package com.trippact.trippact.voting;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoteRepository extends JpaRepository<Vote, Long> {
    boolean existsByItineraryItemIdAndUserId(Long itineraryItemId, Long userId);

    long deleteByItineraryItemIdAndUserId(Long itineraryItemId, Long userId);

    long countByItineraryItemId(Long itineraryItemId);

    @Query("""
            select v.itineraryItemId as activityId, count(v) as total
            from Vote v join v.activity a
            where a.roomId = :roomId
            group by v.itineraryItemId""")
    List<ActivityVoteTotal> findVoteTotalsByRoomId(@Param("roomId") Long roomId);

    @Query("""
            select v.itineraryItemId
            from Vote v join v.activity a
            where a.roomId = :roomId and v.userId = :userId""")
    List<Long> findVotedActivityIds(@Param("roomId") Long roomId, @Param("userId") Long userId);

    interface ActivityVoteTotal {
        Long getActivityId();
        Long getTotal();
    }
}
