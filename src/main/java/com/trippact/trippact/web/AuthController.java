package com.trippact.trippact.web;

import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.RegisterForm;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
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
    String home() {
        return "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    String dashboard(HttpSession session, Model model) {
        model.addAttribute("currentUser", session.getAttribute("user"));
        model.addAttribute("rooms", List.of());
        return "dashboard";
    }

    @GetMapping("/login")
    String login(HttpSession session) {
        return session.getAttribute("user") == null ? "login" : "redirect:/dashboard";
    }

    @PostMapping("/login")
    String login(@RequestParam(defaultValue = "") String email,
                 @RequestParam(defaultValue = "") String password, HttpServletRequest request) {
        var user = accounts.authenticate(email, password).orElse(null);
        if (user == null) return "redirect:/login?error";

        var session = request.getSession();
        request.changeSessionId();
        session.setAttribute("user", user);
        session.removeAttribute("csrfToken");
        return "redirect:/dashboard";
    }

    @PostMapping("/logout")
    String logout(HttpServletRequest request, HttpServletResponse response) {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        var cookie = new Cookie("JSESSIONID", "");
        cookie.setPath(request.getContextPath().isEmpty() ? "/" : request.getContextPath());
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return "redirect:/login?logout";
    }

    @GetMapping("/register")
    String registerPage(HttpSession session, Model model) {
        if (session.getAttribute("user") != null) return "redirect:/dashboard";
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
