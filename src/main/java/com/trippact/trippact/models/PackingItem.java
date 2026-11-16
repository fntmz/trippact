package com.trippact.trippact.models;

import jakarta.persistence.*;

@Entity
@Table(name = "packing_items")
public class PackingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private int quantity;
    private boolean packed;
    private Long roomId;
    private Long addedByUserId;
    private Long claimedByUserId;

    public PackingItem() {
    }

    public PackingItem(String name, int quantity, Long roomId,
                       Long addedByUserId) {
        this.name = name;
        this.quantity = quantity;
        this.roomId = roomId;
        this.addedByUserId = addedByUserId;
        this.claimedByUserId = null;
        this.packed = false;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public boolean isPacked() {
        return packed;
    }

    public void setPacked(boolean packed) {
        this.packed = packed;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public Long getAddedByUserId() {
        return addedByUserId;
    }

    public void setAddedByUserId(Long addedByUserId) {
        this.addedByUserId = addedByUserId;
    }

    public Long getClaimedByUserId() {
        return claimedByUserId;
    }

    public void setClaimedByUserId(Long claimedByUserId) {
        this.claimedByUserId = claimedByUserId;
    }
}