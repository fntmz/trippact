package com.trippact.trippact.models;
import java.util.ArrayList;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "rooms")
public class Room{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    private long ownerId;
    private String name;
    private String destination;
    private String tripCode;
    @Column(length = 65535)
    private ArrayList<String> members = new ArrayList<>();

    public long getId() {
        return id;
    }
    public void setId(long id) {
        this.id = id;
    }
    public long getOwnerId() {
        return ownerId;
    }
    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public String getDestination() {
        return destination;
    }
    public void setDestination(String destination) {
        this.destination = destination;
    }
    public String getTripCode() {
        return tripCode;
    }
    public void setTripCode(String tripCode) {
        this.tripCode = tripCode;
    }
    public ArrayList<String> getMembers() {
        if (members == null) members = new ArrayList<>();
        return members;
    }
    public void setMembers(ArrayList<String> members) {
        this.members = members;
    }

    public Room(){}

    public Room(Long ownerId, String name, String destination, String tripCode, ArrayList<String> members){
        this.ownerId = ownerId;
        this.name = name;
        this.destination = destination; 
        this.tripCode = tripCode;
        this.members.addAll(members);
    }
    
}
