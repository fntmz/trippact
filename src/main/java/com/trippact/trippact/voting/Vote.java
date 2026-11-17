package com.trippact.trippact.voting;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.itinerary.ItineraryItem;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "votes", uniqueConstraints = @UniqueConstraint(
        name = "uk_votes_activity_user", columnNames = {"itinerary_item_id", "user_id"}))
public class Vote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "itinerary_item_id", nullable = false)
    private Long itineraryItemId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "itinerary_item_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_votes_activity"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ItineraryItem activity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_votes_user"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AppUser voter;

    protected Vote() {}

    public Vote(Long itineraryItemId, Long userId) {
        this.itineraryItemId = itineraryItemId;
        this.userId = userId;
    }

    public Long getId() { return id; }
    public Long getItineraryItemId() { return itineraryItemId; }
    public Long getUserId() { return userId; }
}
