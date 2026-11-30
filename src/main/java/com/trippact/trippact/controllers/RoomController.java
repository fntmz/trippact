package com.trippact.trippact.controllers;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.expense.ExpenseService;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.voting.VotingService;
import com.trippact.trippact.models.PackingService;


import jakarta.servlet.http.HttpSession;
@Controller
public class RoomController {
    // Shown when an expense or balance points at someone who has since left the room.
    private static final String FORMER_MEMBER = "Former member";

    // Rows for the expenses tab, shaped to match fragments/expenses.html.
    public record ExpenseRow(String description, String payerName, String currency,
                             BigDecimal amount, BigDecimal amountCad) {}
    public record SettlementRow(String fromName, String toName, BigDecimal amountCad) {}

    private final RoomRepository roomRepo;
    private final UserRepository users;
    private final ItineraryRepository itineraryRepo;
    private final VotingService votingService;
    private final PackingService packingService;
    private final ExpenseService expenseService;
    private final ExpenseRepository expenseRepo;


    public RoomController(RoomRepository roomRepo, UserRepository users, ItineraryRepository itineraryRepo, VotingService votingService, PackingService packingService,
                          ExpenseService expenseService, ExpenseRepository expenseRepo) {
        this.roomRepo = roomRepo;
        this.users = users;
        this.itineraryRepo = itineraryRepo;
        this.votingService = votingService;
        this.packingService = packingService;
        this.expenseService = expenseService;
        this.expenseRepo = expenseRepo;

    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        var user = (UserView) session.getAttribute("user");
        var rooms = roomRepo.findAll().stream().filter(room -> isMember(room, user)).toList();
        model.addAttribute("currentUser", user);
        model.addAttribute("rooms", rooms);
        return "dashboard";
    }

    // Create a room and include its organizer as the first member.
    @PostMapping("/rooms/create")
    public String creatingRoom(@RequestParam String name, @RequestParam String destination,
                               HttpSession session, RedirectAttributes feedback) {
        var user = (UserView) session.getAttribute("user");
        if (name.isBlank() || destination.isBlank()) {
            feedback.addFlashAttribute("error", "Enter a trip name and destination.");
            return "redirect:/dashboard";
        }

        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom rand = new SecureRandom();
        String tripCode;
        do {
            tripCode = "";
            for (int i = 0; i < 6; i++) {
                tripCode += chars.charAt(rand.nextInt(chars.length()));
            }
        } while (roomRepo.findByTripCode(tripCode) != null);
        roomRepo.save(new Room(user.id(), name.strip(), destination.strip(), tripCode,
                new ArrayList<>(List.of(user.email()))));
        return "redirect:/dashboard";
    }
    //getting the room page
    @GetMapping("/rooms/{id}")
    public String getRoom(@PathVariable("id") Long id, Model model, HttpSession session) {
        var user = (UserView) session.getAttribute("user");
        Room room = requireRoom(id);
        if (!isMember(room, user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN); 
        List<AppUser> members = users.findByEmailIn(room.getMembers());
        Map<Long, String> memberNames = new HashMap<>();
        for (AppUser member : members) {
            memberNames.put(member.getId(), member.getDisplayName());
        }
        model.addAttribute("room", room);
        model.addAttribute("members", members);
        model.addAttribute("votes", votingService.summaryFor(id, user));
        model.addAttribute("itinerary", itineraryRepo.findByRoomIdOrderByScheduledAtAsc(id));
        model.addAttribute("packingList", packingService.getItems(id, user));
        model.addAttribute("expenses", expenseService.listForRoom(id, user).stream()
                .map(expense -> new ExpenseRow(
                        expense.getDescription(),
                        nameOf(expense.getPayerId(), memberNames),
                        expense.getOg_currency(),
                        expense.getOg_cost(),
                        expense.getCad_cost()))
                .toList());
        model.addAttribute("expenseSettlements", expenseService.settlementsFor(id, user).stream()
                .map(settlement -> new SettlementRow(
                        nameOf(settlement.fromUserId(), memberNames),
                        nameOf(settlement.toUserId(), memberNames),
                        settlement.amountCad()))
                .toList());
        return "room";
    }

    //editing the destination of a room
    @PostMapping("/rooms/{id}/destination")
    public String postDestination(@PathVariable("id") Long id, @RequestParam String destination,
                                  HttpSession session, RedirectAttributes feedback) {
        Room room = requireOwner(id, (UserView) session.getAttribute("user"));
        if (destination.isBlank()) {
            feedback.addFlashAttribute("error", "Enter a destination.");
            return "redirect:/rooms/" + id;
        }
        room.setDestination(destination.strip());
        roomRepo.save(room);
        return "redirect:/rooms/" + id;
    }
    
    //joining a room via entering the tripCode
    @PostMapping("/rooms/join")
    public String joinRoom(@RequestParam String tripCode, HttpSession session, RedirectAttributes feedback) {
        var user = (UserView) session.getAttribute("user");
        Room room = roomRepo.findByTripCode(tripCode.strip().toLowerCase(Locale.ROOT));
        if(room == null) {
            feedback.addFlashAttribute("error", "No room was found with that trip code.");
            return "redirect:/dashboard";
        }
        if (!room.getMembers().contains(user.email())) {
            room.getMembers().add(user.email());
            roomRepo.save(room);
        }
        return "redirect:/rooms/" + room.getId();
    }
    //leaving a room
    @PostMapping("/rooms/{id}/leave")
    public String leaveRoom(@PathVariable("id") Long roomId, HttpSession session) {
        var user = (UserView) session.getAttribute("user");
        Room room = requireRoom(roomId);
        if (!isMember(room, user) || user.id().equals(room.getOwnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        room.getMembers().remove(user.email());
        roomRepo.save(room);
        return "redirect:/dashboard";
    }
    //deleting a room along with its expenses
    @PostMapping("/rooms/{id}/delete")
    @Transactional
    public String deleteRoom(@PathVariable("id") Long id, HttpSession session) {
        Room room = requireOwner(id, (UserView) session.getAttribute("user"));
        expenseRepo.deleteAll(expenseRepo.findByRoomId(room.getId()));
        roomRepo.deleteById(room.getId());
        return "redirect:/dashboard";
    }

    private static String nameOf(Long userId, Map<Long, String> memberNames) {
        String name = memberNames.get(userId);
        return name != null ? name : FORMER_MEMBER;
    }

    private boolean isMember(Room room, UserView user) {
        return user.id().equals(room.getOwnerId()) || room.getMembers().contains(user.email());
    }

    private Room requireRoom(Long  id) {
        return roomRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found."));
    }

    private Room requireOwner(Long id, UserView user) {
        Room room = requireRoom(id);
        if (!user.id().equals(room.getOwnerId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return room;
    }
}
