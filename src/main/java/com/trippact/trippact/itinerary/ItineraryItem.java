package com.trippact.trippact.itinerary;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "itinerary_items")
public class ItineraryItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)

    private Long id;

    private long roomId;

    private long proposerId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name="approved")
    private boolean isApproved;
    
    @Column(precision = 10, scale = 2)
    private BigDecimal cost;

    // Constructors, getters, and setters

    public ItineraryItem() {
    }
    // no cost constructor
    public ItineraryItem(long roomId, long proposerId,String title, String description, LocalDateTime scheduledAt, boolean isApproved) {
        this.roomId = roomId;
        this.proposerId = proposerId;
        this.title = title;
        this.description = description;
        this.scheduledAt = scheduledAt;
        this.isApproved = isApproved;
        this.cost = null;
    }

    // with cost constructor
    public ItineraryItem(long roomId, long proposerId, String title, String description, LocalDateTime scheduledAt, boolean isApproved, BigDecimal cost) {
        this.roomId = roomId;
        this.proposerId = proposerId;
        this.title = title;
        this.description = description;
        this.scheduledAt = scheduledAt;
        this.isApproved = isApproved;
        this.cost = cost;
        
    }


    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
    }
    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public long getRoomId() {
        return roomId;
    }

    public void setRoomId(long roomId) {
        this.roomId = roomId;
    }

    public long getProposerId() {
        return proposerId;
    }

    public void setProposerId(long proposerId) {
        this.proposerId = proposerId;
    }

    public boolean isApproved() {
        return isApproved;
    }

    public void setApproved(boolean approved) {
        isApproved = approved;
    }

}
