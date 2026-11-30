package com.trippact.trippact.expense;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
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

    public record Settlement(Long fromUserId, Long toUserId, BigDecimal amountCad) {}
    public record SettlementView(String fromUser, String toUSer, BigDecimal amountCad){}

    public List<Settlement> settlementsFor(Long roomId, UserView user){
        requireMember(requireRoom(roomId), user);

        List<Expense> expenses = expense.findByRoomId(roomId);
        if (expenses.isEmpty() || expenses == null){
            return List.of();
        }

        Map<Long,BigDecimal> balances = new TreeMap<>(); // positive = owed, negatif = owes 

        for (Expense e : expenses){
            
            List<Long> participants = new ArrayList<>(new TreeSet<>(e.getParticipantsId()));
            if(participants.isEmpty() || participants == null){
                continue;
            }

            //calculate shares and round down to the cents so everybody happy
            BigDecimal total = e.getCad_cost();
            BigDecimal count = new BigDecimal(e.getSplit());
            BigDecimal share = total.divide(count,2,RoundingMode.DOWN);
            int leftoverCents = total.subtract(share.multiply(count)).movePointRight(2).intValueExact();
            balances.merge(e.getPayerId(), total, BigDecimal::add);
            
            for(int i = 0; i < e.getSplit(); i++){
                share  = i < leftoverCents ? share.add(new BigDecimal(0.01)) : share;
                balances.merge(participants.get(i), share.negate(), BigDecimal::add );
            }
        }
        
        List<Map.Entry<Long,BigDecimal>> creditors = new ArrayList<>();
        List<Map.Entry<Long,BigDecimal>> debtors = new ArrayList<>();   
        for (Map.Entry<Long, BigDecimal> entry : balances.entrySet()) {
            if (entry.getValue().signum() > 0) {
                creditors.add(new AbstractMap.SimpleEntry<>(entry.getKey(), entry.getValue()));
            } else if (entry.getValue().signum() < 0) {
                debtors.add(new AbstractMap.SimpleEntry<>(entry.getKey(), entry.getValue().negate()));
            }
        }
        creditors.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        debtors.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<Settlement> result = new ArrayList<>();
        int c = 0;
        int d = 0;
        while (c < creditors.size() && d < debtors.size()) {
            var creditor = creditors.get(c);
            var debtor = debtors.get(d);
            BigDecimal amount = creditor.getValue().min(debtor.getValue());

            result.add(new Settlement(debtor.getKey(), creditor.getKey(), amount));

            creditor.setValue(creditor.getValue().subtract(amount));
            debtor.setValue(debtor.getValue().subtract(amount));
            if (creditor.getValue().signum() == 0) c++;
            if (debtor.getValue().signum() == 0) d++;
        }
        return result;
    }
    public List<Expense> findByRoomId(Long roomId){
        return expense.findByRoomId(roomId);
    }

}
