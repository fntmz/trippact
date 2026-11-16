package com.trippact.trippact.models;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PackingRepository extends JpaRepository<PackingItem, Long> {

    List<PackingItem> findByRoomId(Long roomId);

    void deleteByRoomId(Long roomId);
}