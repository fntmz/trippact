package com.trippact.trippact.models;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Integer>{
    Room findByTripCode(String tripCode);
}