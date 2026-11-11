package com.trippact.trippact.itinerary;
import java.time.LocalDate;
import java.time.LocalTime;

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
    private String name;
    private String description;
    private LocalDate datePosted;
    private LocalTime timePosted;
    private Long cost;

    // Constructors, getters, and setters

    public ItineraryItem() {
    }
    public ItineraryItem(String name, String description, LocalDate datePosted, LocalTime timePosted, Long cost) {
        this.name = name;
        this.description = description;
        this.datePosted = datePosted;
        this.timePosted = timePosted;
        this.cost = cost;
    }
    public ItineraryItem(String name, String description, LocalDate datePosted, LocalTime timePosted) {
        this.name = name;
        this.description = description;
        this.datePosted = datePosted;
        this.timePosted = timePosted;
        this.cost = null;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getDatePosted() {
        return datePosted;
    }

    public void setDatePosted(LocalDate datePosted) {
        this.datePosted = datePosted;
    }

    public LocalTime getTimePosted() {
        return timePosted;
    }

    public void setTimePosted(LocalTime timePosted) {
        this.timePosted = timePosted;
    }

    public Long getCost() {
        return cost;
    }

    public void setCost(Long cost) {
        this.cost = cost;
    }

}
