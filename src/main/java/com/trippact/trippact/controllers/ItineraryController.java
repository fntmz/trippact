package com.trippact.trippact.controllers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.itinerary.ItineraryService;

import jakarta.servlet.http.HttpSession;



@Controller
@RequestMapping ("/rooms/{roomId}/itinerary")
public class ItineraryController {
    // private final RoomRepository roomRepo;
    private final ItineraryService itineraryServ;
    
    public ItineraryController(ItineraryService itinerary) {
        this.itineraryServ = itinerary;
    }

    @PostMapping("/add")
    public String addItinerary(@PathVariable Long roomId, @RequestParam Map<String,String> data, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        String title = data.get("title");
        String description = data.get("description");
        LocalDateTime scheduledAt = data.get("scheduledAt").isBlank() ? null
                : LocalDateTime.parse(data.get("scheduledAt").strip());
        BigDecimal cost = data.get("cost").isBlank() ? null
                : new BigDecimal(data.get("cost").strip());
        itineraryServ.add(roomId, user, title, description, scheduledAt, cost);

        return "redirect:/rooms/" + roomId;
    }
    @PostMapping("/{itemId}/delete")
    public String deleteItinerary(@PathVariable Long itemId, @PathVariable Long roomId, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        itineraryServ.delete(roomId, itemId, user);       
        return "redirect:/rooms/" + roomId;
    }

    @PostMapping("/{itemId}/approve")
    public String approveItinerary(@PathVariable Long itemId, @PathVariable Long roomId, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        itineraryServ.approve(roomId, itemId, user);       
        return "redirect:/rooms/" + roomId;
    }
    

    
}
