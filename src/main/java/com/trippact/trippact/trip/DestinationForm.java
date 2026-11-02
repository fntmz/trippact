package com.trippact.trippact.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class DestinationForm {
    @NotBlank(message = "Enter a destination.")
    @Size(max = 150, message = "Destinations can have at most 150 characters.")
    private String destination;

    public String getDestination() { return destination; }
    public void setDestination(String value) { destination = value == null ? null : value.strip(); }
}
