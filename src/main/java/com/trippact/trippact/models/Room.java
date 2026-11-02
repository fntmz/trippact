package com.trippact.trippact.models;

import java.util.ArrayList;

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
    private int id;
    private int ownerId;
    private String name;
    private String destination;
    private String tripCode;
    private ArrayList<String> members;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }
    public int getOwnerId() {
        return ownerId;
    }
    public void setOwnerId(int ownerId) {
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
        return members;
    }
    public void setMembers(ArrayList<String> members) {
        this.members = members;
    }
    public Room(){}
    public Room(int ownerId, String name, String destination, String tripCode, ArrayList<String> room_members){
        this.ownerId = ownerId;
        this.name = name;
        this.destination = destination;
        this.tripCode = tripCode;
        this.members = new ArrayList<>();
        for(String member : room_members){
            this.members.add(member);
        }   
    }
    
}