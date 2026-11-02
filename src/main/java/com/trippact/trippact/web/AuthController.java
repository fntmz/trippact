package com.trippact.trippact.web;

import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.RegisterForm;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @InitBinder("registerForm")
    void registrationFields(WebDataBinder binder) {
        binder.setAllowedFields("displayName", "email", "password", "passwordConfirmation");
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
