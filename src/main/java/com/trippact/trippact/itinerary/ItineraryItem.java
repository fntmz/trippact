package com.trippact.trippact.itinerary;

import java.time.LocalDateTime;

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
    private String title;
    private String description;
    private LocalDateTime datetimePosted;
    private boolean isApproved;
    private Long cost;

    // Constructors, getters, and setters

    public ItineraryItem() {
    }
    public ItineraryItem(long roomId, long proposerId,String title, String description, LocalDateTime datetimePosted, boolean isApproved) {
        this.roomId = roomId;
        this.proposerId = proposerId;
        this.title = title;
        this.description = description;
        this.datetimePosted = datetimePosted;
        this.isApproved = isApproved;
        this.cost = null;
    }

    public ItineraryItem(long roomId, long proposerId, String title, String description, LocalDateTime datetimePosted, boolean isApproved, Long cost) {
        this.roomId = roomId;
        this.proposerId = proposerId;
        this.title = title;
        this.description = description;
        this.datetimePosted = datetimePosted;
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

    public LocalDateTime getDatetimePosted() {
        return datetimePosted;
    }

    public void setDatetimePosted(LocalDateTime datetimePosted) {
        this.datetimePosted = datetimePosted;
    }
    public Long getCost() {
        return cost;
    }

    public void setCost(Long cost) {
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
