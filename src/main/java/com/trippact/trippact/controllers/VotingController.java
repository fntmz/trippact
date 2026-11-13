package com.trippact.trippact.controllers;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.voting.VotingService;

import jakarta.servlet.http.HttpSession;

// Login and the _csrf token are already checked for every POST by SecurityConfig.
@Controller
public class VotingController {
    private final VotingService voting;

    public VotingController(VotingService voting) {
        this.voting = voting;
    }

    @PostMapping("/rooms/{roomId}/itinerary/{activityId}/vote")
    public String vote(@PathVariable("roomId") Long roomId, @PathVariable("activityId") Long activityId,
                       HttpSession session, RedirectAttributes feedback) {
        var user = (UserView) session.getAttribute("user");
        boolean added;
        try {
            added = voting.vote(roomId, activityId, user);
        } catch (DataIntegrityViolationException sameVoteSavedByAnotherRequest) {
            added = false;
        }
        if (added) {
            feedback.addFlashAttribute("success", "Your vote was added.");
        } else {
            feedback.addFlashAttribute("error", "You have already voted for this activity.");
        }
        return redirectToItinerary(roomId);
    }

    @PostMapping("/rooms/{roomId}/itinerary/{activityId}/unvote")
    public String unvote(@PathVariable("roomId") Long roomId, @PathVariable("activityId") Long activityId,
                         HttpSession session, RedirectAttributes feedback) {
        var user = (UserView) session.getAttribute("user");
        if (voting.unvote(roomId, activityId, user)) {
            feedback.addFlashAttribute("success", "Your vote was removed.");
        } else {
            feedback.addFlashAttribute("error", "You have not voted for this activity.");
        }
        return redirectToItinerary(roomId);
    }

    private String redirectToItinerary(Long roomId) {
        return "redirect:/rooms/" + roomId + "#itinerary-panel";
    }
}
