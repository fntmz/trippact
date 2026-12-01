package com.trippact.trippact.expense;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.ExpenseService.ExpenseView;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
@Service 
@Transactional(readOnly = true)
public class ExpenseService {
    private final ExpenseRepository expense;
    private final RoomRepository room;
    private final UserRepository userRepo;

    public record ExpenseView(Long id, String description, String payerName, String currency,
                              BigDecimal amount, BigDecimal amountCad) {}
    public record Settlement(Long fromUserId, Long toUserId, BigDecimal amountCad) {}
    public record SettlementView(String fromName, String toName, BigDecimal amountCad){}

    public ExpenseService(ExpenseRepository expense, RoomRepository room, UserRepository user){
        this.expense = expense;
        this.room = room;
        this.userRepo = user;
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
    public List<Long> getMemberIds(Room room, List<AppUser> members){
        List<Long> ids = new ArrayList<>();
        for(AppUser person : members){
            ids.add(person.getId());
        }
        return ids;
    }
    public List<String> getMemberNames(Room room, List<AppUser> members){
        List<String> names = List.of();
        for(AppUser person : members){
            names.add(person.getDisplayName());
        }
        return names;
    }
    public void requireParticipantsInRoom(Room room, List<AppUser> members, Expense expense){
        for (Long person : expense.getParticipantsId()){
            if(!getMemberIds(room, members).contains(person)){
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }
    }
    public List<AppUser> getAppUserFromIdList(List<Long> userId){
        return userRepo.findAllById(userId);
    }
    @Transactional 
    public Expense add(UserView user, Long roomId, String description, BigDecimal og_cost, String currency, BigDecimal cad_cost, Long payerId, List<Long> membersId){
        Room found = requireRoom(roomId);
        requireMember(found, user);
        if(roomId == null){
            throw new IllegalArgumentException("invalid roomId");
        }
        if(membersId == null || membersId.isEmpty() ){
            throw new IllegalArgumentException("Someone has to pay for this");
        }
        List<Long> participants = new ArrayList<>(new LinkedHashSet<>(membersId));

        if (currency == null || currency.isBlank()){
            throw new IllegalArgumentException("Currency must not be blank");
        }
        if (!currency.equals("CAD") && !currency.equals("USD") &&!currency.equals("EUR") &&!currency.equals("GBP")){
            throw new IllegalArgumentException("Currency is not supported");
        }
        if (og_cost != null){
            if (og_cost.signum() <= 0) {
                throw new IllegalArgumentException("Cost must be more than zero.");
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
            if (og_cost.signum() <= 0 || cad_cost.signum() <= 0) {
                throw new IllegalArgumentException("Cost must be more than zero.");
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
        
        
        int split = participants.size();
        String cleanDescription = (description == null || description.isBlank()) ? null : description.strip();
        if (cleanDescription != null && cleanDescription.length() > 1000) {
            throw new IllegalArgumentException("Description must be 1000 characters or fewer.");
        }
        if(cleanDescription == null){
            throw new IllegalArgumentException("Description must not be empty or null");
        }

        Set<Long> roomMemberIds = new HashSet<>();
        roomMemberIds.add(found.getOwnerId());
        for (AppUser account : userRepo.findByEmailIn(found.getMembers())) {
            roomMemberIds.add(account.getId());
        }
        if (payerId == null || !roomMemberIds.contains(payerId)) {
            throw new IllegalArgumentException("The person who paid must be in this room.");
        }
        if (!roomMemberIds.containsAll(participants)){
            throw new IllegalArgumentException("everyone participating in this expense must be in the room");
        }

        Expense e = new Expense(roomId, cleanDescription, currency, og_cost, cad_cost, split, payerId, participants);
        requireParticipantsInRoom(found, getAppUserFromIdList(participants) , e);
        return expense.save(e);
    }
    @Transactional
    public void delete(Long roomId, Long expenseId, UserView user) {
        requireOwner(requireRoom(roomId), user);
        Expense a = findInRoom(expenseId, roomId);
        expense.delete(a);
    }

    

    public List<Settlement> settlementsFor(Long roomId, UserView user){
        Room found = requireRoom(roomId);
        requireMember(found, user);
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
            requireParticipantsInRoom(found,userRepo.findByEmailIn(found.getMembers()),e);
            //calculate shares and round down to the cents so everybody happy
            BigDecimal total = e.getCad_cost();
            BigDecimal count = new BigDecimal(participants.size());
            BigDecimal baseShare = total.divide(count,2,RoundingMode.DOWN);
            int leftoverCents = total.subtract(baseShare.multiply(count)).movePointRight(2).intValueExact();
            balances.merge(e.getPayerId(), total, BigDecimal::add);
            
            for (int i = 0; i < participants.size(); i++) {
            BigDecimal share = i < leftoverCents
                    ? baseShare.add(new BigDecimal("0.01"))
                    : baseShare;
            balances.merge(participants.get(i), share.negate(), BigDecimal::add);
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
    public List<ExpenseView> expenseViewsFor(Long roomId, UserView user, Map<Long, String> names) {
        requireMember(requireRoom(roomId), user);

        return expense.findByRoomId(roomId).stream()
                .sorted(Comparator.comparingLong(Expense::getId).reversed())
                .map(e -> new ExpenseView(e.getId(), e.getDescription(),
                        names.getOrDefault(e.getPayerId(), "Former member"),
                        e.getOg_currency(), e.getOg_cost(), e.getCad_cost()))
                .toList();
    }

}
