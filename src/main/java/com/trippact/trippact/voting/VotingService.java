package com.trippact.trippact.voting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@Service
@Transactional(readOnly = true)
public class VotingService {
    private final VoteRepository votes;
    private final RoomRepository rooms;
    private final ItineraryRepository activities;

    public VotingService(VoteRepository votes, RoomRepository rooms, ItineraryRepository activities) {
        this.votes = votes;
        this.rooms = rooms;
        this.activities = activities;
    }

    @Transactional
    public boolean vote(Long roomId, Long activityId, UserView user) {
        checkCanVote(roomId, activityId, user);
        if (votes.existsByItineraryItemIdAndUserId(activityId, user.id())) {
            return false;
        }
        votes.saveAndFlush(new Vote(activityId, user.id()));
        return true;
    }

    @Transactional
    public boolean unvote(Long roomId, Long activityId, UserView user) {
        checkCanVote(roomId, activityId, user);
        return votes.deleteByItineraryItemIdAndUserId(activityId, user.id()) > 0;
    }

    public VoteSummary summaryFor(Long roomId, UserView user) {
        Map<Long, Long> totals = new HashMap<>();
        for (var total : votes.findVoteTotalsByRoomId(roomId)) {
            totals.put(total.getActivityId(), total.getTotal());
        }
        return new VoteSummary(totals, new HashSet<>(votes.findVotedActivityIds(roomId, user.id())));
    }

    private void checkCanVote(Long roomId, Long activityId, UserView user) {
        Room room = rooms.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found."));
        if (!user.id().equals(room.getOwnerId()) && !room.getMembers().contains(user.email())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        ItineraryItem activity = activities.findById(activityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found."));
        if (!roomId.equals(activity.getRoomId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found.");
        }
    }

    public record VoteSummary(Map<Long, Long> totals, Set<Long> votedActivityIds) {
        public VoteSummary {
            totals = Map.copyOf(totals);
            votedActivityIds = Set.copyOf(votedActivityIds);
        }

        public long count(Long activityId) {
            return totals.getOrDefault(activityId, 0L);
        }

        public boolean hasVoted(Long activityId) {
            return votedActivityIds.contains(activityId);
        }
    }
}
