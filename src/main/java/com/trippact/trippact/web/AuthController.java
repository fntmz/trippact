package com.trippact.trippact.web;

import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.RegisterForm;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/")
    String home(Principal principal) {
        return accounts.view(principal.getName()).role() == AccountRole.ADMIN
                ? "redirect:/admin" : "redirect:/dashboard";
    }

    @GetMapping({"/dashboard", "/admin"})
    String dashboard(Principal principal, Model model) {
        var currentUser = accounts.view(principal.getName());
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("rooms", List.of());
        if (currentUser.role() == AccountRole.ADMIN) {
            model.addAttribute("users", accounts.listUsers());
        }
        return "dashboard";
    }

    @GetMapping("/login")
    String login(Principal principal) {
        return principal == null ? "login" : "redirect:/";
    }

    @GetMapping("/register")
    String registerPage(Principal principal, Model model) {
        if (principal != null) return "redirect:/";
        model.addAttribute("registerForm", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute("registerForm") RegisterForm form, BindingResult errors) {
        if (errors.hasErrors()) return "register";
        try {
            accounts.register(form);
        } catch (AccountService.EmailAlreadyRegisteredException | DataIntegrityViolationException ex) {
            errors.rejectValue("email", "duplicate", "An account with this email already exists.");
            return "register";
        }
        return "redirect:/login?registered";
    }
}
