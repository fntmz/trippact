package com.trippact.trippact.trip;

import com.trippact.trippact.account.AccountService;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TripService {
    private final TripRepository trips;
    private final MembershipRepository memberships;
    private final AccountService accounts;

    public TripService(TripRepository trips, MembershipRepository memberships, AccountService accounts) {
        this.trips = trips;
        this.memberships = memberships;
        this.accounts = accounts;
    }

    @Transactional
    public Long create(String email, TripForm form) {
        var organizer = accounts.requireUser(email);
        String code = UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        var trip = trips.save(new Trip(form.getName(), form.getDestination(), code, organizer));
        memberships.save(new TripMembership(trip, organizer, MembershipRole.ORGANIZER));
        return trip.getId();
    }

    @Transactional
    public Long join(String email, String code) {
        var user = accounts.requireUser(email);
        var trip = trips.findByJoinCodeForUpdate(JoinForm.normalizeCode(code))
                .orElseThrow(InvalidInvitationException::new);
        if (!memberships.existsByTripIdAndUserId(trip.getId(), user.getId())) {
            memberships.save(new TripMembership(trip, user, MembershipRole.MEMBER));
        }
        return trip.getId();
    }

    public List<TripSummary> myTrips(String email) {
        return memberships.findByUserIdOrderByTripIdDesc(accounts.requireUser(email).getId()).stream()
                .map(m -> new TripSummary(m.getTrip().getId(), m.getTrip().getName(),
                        m.getTrip().getDestination(), m.getTrip().getOrganizer().getDisplayName(), m.getRole()))
                .toList();
    }

    public TripRoom room(String email, Long tripId) {
        // A global ADMIN role never bypasses the trip membership check.
        var membership = memberships.findByTripIdAndUserId(tripId, accounts.requireUser(email).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip room not found."));
        var trip = membership.getTrip();
        var members = memberships.findByTripIdOrderByIdAsc(tripId).stream()
                .map(m -> new MemberView(m.getUser().getDisplayName(), m.getRole())).toList();
        return new TripRoom(trip.getId(), trip.getName(), trip.getDestination(),
                trip.getOrganizer().getDisplayName(), members,
                membership.getRole() == MembershipRole.ORGANIZER ? trip.getJoinCode() : null);
    }

    public Invitation invitation(String code) {
        var trip = trips.findByJoinCode(JoinForm.normalizeCode(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        return new Invitation(trip.getName(), trip.getDestination(), trip.getJoinCode());
    }

    public List<AdminTripSummary> allTrips() {
        return trips.findAll(Sort.by("id").descending()).stream()
                .map(t -> new AdminTripSummary(t.getId(), t.getName(), t.getDestination(),
                        t.getOrganizer().getDisplayName(), memberships.countByTripId(t.getId())))
                .toList();
    }

    public record TripSummary(Long id, String name, String destination, String organizer, MembershipRole role) {}
    public record MemberView(String displayName, MembershipRole role) {}
    public record TripRoom(Long id, String name, String destination, String organizer,
                           List<MemberView> members, String joinCode) {}
    public record Invitation(String name, String destination, String code) {}
    public record AdminTripSummary(Long id, String name, String destination, String organizer, long memberCount) {}
    public static class InvalidInvitationException extends RuntimeException {}
}
