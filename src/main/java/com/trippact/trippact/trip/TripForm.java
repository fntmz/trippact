package com.trippact.trippact.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TripForm {
    @NotBlank(message = "Enter a trip name.")
    @Size(max = 100, message = "Trip names can have at most 100 characters.")
    private String name;

    @NotBlank(message = "Enter a destination.")
    @Size(max = 150, message = "Destinations can have at most 150 characters.")
    private String destination;

    public String getName() { return name; }
    public void setName(String value) { name = value == null ? null : value.strip(); }
    public String getDestination() { return destination; }
    public void setDestination(String value) { destination = value == null ? null : value.strip(); }
}
