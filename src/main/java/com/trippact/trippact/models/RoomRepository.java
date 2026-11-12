package com.trippact.trippact.models;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Long>{
    Room findByTripCode(String tripCode);
    
}