package com.trippact.trippact.expense;
import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@Service 
@Transactional(readOnly = true)
public class ExpenseService {
    private final ExpenseRepository expense;
    private final RoomRepository room;

    public ExpenseService(ExpenseRepository expense, RoomRepository room){
        this.expense = expense;
        this.room = room;
    }
    private Room requireRoom(Long roomId) {
        return room.findById(roomId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private void requireMember(Room room, UserView user) {
        if (!room.getMembers().contains(user.email()) && room.getOwnerId()!=user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
    private void requireOwner(Room room, UserView user) {
        if (room.getOwnerId()!=user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
    private Expense findInRoom(Long expenseId, Long roomId) {
        return expense.findByIdAndRoomId(expenseId, roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    public List<Expense> listForRoom(Long roomId, UserView user) {
        requireMember(requireRoom(roomId), user);
        return expense.findByRoomId(roomId);
    }

    @Transactional 
    public Expense add(UserView user, long roomId, String description, BigDecimal og_cost, String currency, BigDecimal cad_cost, int split, Long payerId, List<Long> membersId){
        requireMember(requireRoom(roomId), user);
        if (currency == null || currency.isBlank()){
            throw new IllegalArgumentException("Currency must not be blank");
        }
        if (!currency.equals("CAD") && !currency.equals("USD") &&!currency.equals("EUR") &&!currency.equals("GBP")){
            throw new IllegalArgumentException("Currency is not supported");
        }
        if (og_cost != null){
            if (og_cost.compareTo(BigDecimal.ZERO) < 0){
                throw new IllegalArgumentException("Cost must be a positive number.");
            }
            if (og_cost.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("Cost can have at most 2 decimal places.");
            }
            if (og_cost.compareTo(new BigDecimal("99999999.99")) > 0) {
                throw new IllegalArgumentException("Cost must be less than 99,999,999.99");
            }
        }else {
            throw new IllegalArgumentException("Enter a cost brochacho");
        }
        if (cad_cost != null){
            if (cad_cost.compareTo(BigDecimal.ZERO) < 0){
                throw new IllegalArgumentException("Cost must be a positive number.");
            }
            if (cad_cost.stripTrailingZeros().scale() > 2) {
                    throw new IllegalArgumentException("Cost can have at most 2 decimal places.");
            }
            if (cad_cost.compareTo(new BigDecimal("99999999.99")) > 0) {
                throw new IllegalArgumentException("Cost must be less than 99,999,999.99");
            }
        }else {
            throw new IllegalArgumentException("Enter a cost brochacho");
        }
        if (split < 0){
            throw new IllegalArgumentException("Someone has to pay for this");
        }
        
        String cleanDescription = (description == null || description.isBlank()) ? null : description.strip();
        return expense.save(new Expense(roomId, cleanDescription, currency, og_cost, cad_cost, split, payerId, membersId));
    }
    @Transactional
    public void delete(Long roomId, Long expenseId, UserView user) {
        requireOwner(requireRoom(roomId), user);
        Expense a = findInRoom(expenseId, roomId);
        expense.delete(a);
    }
}
