package com.trippact.trippact.controllers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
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
        try {
            String title = data.get("title");
            String description = data.get("description");
            LocalDateTime scheduledAt = ParseDateTime(data.get("scheduledAt"));
            BigDecimal cost = ParseCost(data.get("cost"));
            itineraryServ.add(roomId, user, title, description, scheduledAt, cost);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        

        return "redirect:/rooms/" + roomId + "#itinerary-panel";
    }
    @PostMapping("/{itemId}/delete")
    public String deleteItinerary(@PathVariable Long itemId, @PathVariable Long roomId, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        itineraryServ.delete(roomId, itemId, user);       
        redirectAttributes.addFlashAttribute("success", "Itinerary item deleted successfully.");
        return "redirect:/rooms/" + roomId + "#itinerary-panel";
    }

    @PostMapping("/{itemId}/approve")
    public String approveItinerary(@PathVariable Long itemId, @PathVariable Long roomId, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        itineraryServ.approve(roomId, itemId, user);       
        redirectAttributes.addFlashAttribute("success", "Itinerary item approved successfully.");
        return "redirect:/rooms/" + roomId + "#itinerary-panel";
    }

    LocalDateTime ParseDateTime(String dateTimeStr) {
       if (dateTimeStr == null || dateTimeStr.isBlank()) {
            throw new IllegalArgumentException("Enter a scheduled date and time.");
        }
        try {
            return LocalDateTime.parse(dateTimeStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date and time format. Use YYYY-MM-DDTHH:MM.");
        }
    }

    BigDecimal ParseCost(String costStr) {
        if (costStr == null || costStr.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(costStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid cost format, enter something like 67.21 .");
        }
    }
    

    
}
