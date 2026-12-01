package com.trippact.trippact.expense;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    Optional<Expense> findByIdAndRoomId(Long id, Long roomId);
    List<Expense> findByRoomId(Long roomId);

}

