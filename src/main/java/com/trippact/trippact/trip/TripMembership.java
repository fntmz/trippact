package com.trippact.trippact.trip;

import com.trippact.trippact.account.AppUser;
import jakarta.persistence.*;

@Entity
@Table(name = "trip_memberships", uniqueConstraints =
        @UniqueConstraint(name = "unique_trip_member", columnNames = {"trip_id", "user_id"}))
public class TripMembership {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private MembershipRole role;

    protected TripMembership() {}

    public TripMembership(Trip trip, AppUser user, MembershipRole role) {
        this.trip = trip;
        this.user = user;
        this.role = role;
    }

    public Long getId() { return id; }
    public Trip getTrip() { return trip; }
    public AppUser getUser() { return user; }
    public MembershipRole getRole() { return role; }
}
