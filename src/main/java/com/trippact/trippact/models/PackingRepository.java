package com.trippact.trippact.models;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PackingRepository extends JpaRepository<PackingItem, Long> {

    List<PackingItem> findByRoomId(Long roomId);

    void deleteByRoomId(Long roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PackingItem p WHERE p.id = :id")
    Optional<PackingItem> findByIdForUpdate(@Param("id") Long id);
}