package com.trippact.trippact.trip;

import com.trippact.trippact.account.AppUser;
import jakarta.persistence.*;

@Entity
@Table(name = "trips")
public class Trip {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 150)
    private String destination;

    @Column(nullable = false, unique = true, length = 32)
    private String joinCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser organizer;

    protected Trip() {}

    public Trip(String name, String destination, String joinCode, AppUser organizer) {
        this.name = name;
        this.destination = destination;
        this.joinCode = joinCode;
        this.organizer = organizer;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDestination() { return destination; }
    public String getJoinCode() { return joinCode; }
    public AppUser getOrganizer() { return organizer; }

    void setDestination(String destination) { this.destination = destination; }
}
