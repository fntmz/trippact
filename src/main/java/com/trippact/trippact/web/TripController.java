package com.trippact.trippact.web;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.trip.*;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TripController {
    private final AccountService accounts;
    private final TripService trips;

    public TripController(AccountService accounts, TripService trips) {
        this.accounts = accounts;
        this.trips = trips;
    }

    @InitBinder("tripForm")
    void tripFields(WebDataBinder binder) { binder.setAllowedFields("name", "destination"); }

    @InitBinder("joinForm")
    void joinFields(WebDataBinder binder) { binder.setAllowedFields("code"); }

    @GetMapping("/")
    String home(Principal principal) {
        return accounts.view(principal.getName()).role() == AccountRole.ADMIN
                ? "redirect:/admin" : "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    String dashboard(Principal principal, Model model) {
        populateDashboard(principal, model);
        return "dashboard";
    }

    @GetMapping("/admin")
    String admin(Principal principal, Model model) {
        model.addAttribute("currentUser", accounts.view(principal.getName()));
        model.addAttribute("users", accounts.listUsers());
        model.addAttribute("trips", trips.allTrips());
        return "admin";
    }

    @PostMapping("/trips")
    String create(@Valid @ModelAttribute("tripForm") TripForm form, BindingResult errors,
                  Principal principal, Model model, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            populateDashboard(principal, model);
            return "dashboard";
        }
        Long tripId = trips.create(principal.getName(), form);
        redirect.addFlashAttribute("message", "Trip created. Share its invitation with your friends.");
        return "redirect:/trips/" + tripId;
    }

    @GetMapping("/trips/{tripId}")
    String room(@PathVariable Long tripId, Principal principal, Model model) {
        model.addAttribute("currentUser", accounts.view(principal.getName()));
        var room = trips.room(principal.getName(), tripId);
        model.addAttribute("trip", room);
        if (room.joinCode() != null) model.addAttribute("invitationPath", "/join/" + room.joinCode());
        return "trip";
    }

    @GetMapping("/join/{code}")
    String invitation(@PathVariable String code, Principal principal, Model model) {
        model.addAttribute("currentUser", accounts.view(principal.getName()));
        model.addAttribute("invitation", trips.invitation(code));
        return "join";
    }

    @PostMapping("/trips/join")
    String join(@Valid @ModelAttribute("joinForm") JoinForm form, BindingResult errors,
                Principal principal, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                Long tripId = trips.join(principal.getName(), form.getCode());
                redirect.addFlashAttribute("message", "You are a member of this trip.");
                return "redirect:/trips/" + tripId;
            } catch (TripService.InvalidInvitationException ex) {
                errors.rejectValue("code", "invalid", "No trip matches that invitation code.");
            }
        }
        populateDashboard(principal, model);
        return "dashboard";
    }

    private void populateDashboard(Principal principal, Model model) {
        model.addAttribute("currentUser", accounts.view(principal.getName()));
        model.addAttribute("trips", trips.myTrips(principal.getName()));
        if (!model.containsAttribute("tripForm")) model.addAttribute("tripForm", new TripForm());
        if (!model.containsAttribute("joinForm")) model.addAttribute("joinForm", new JoinForm());
    }
}
