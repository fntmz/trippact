package com.trippact.trippact.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.RegisterForm;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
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
    String home(HttpSession session) {
        return homeRedirect((UserView) session.getAttribute("user"));
    }

    @GetMapping("/login")
    String login(HttpSession session) {
        var user = (UserView) session.getAttribute("user");
        return user == null ? "login" : homeRedirect(user);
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
        return homeRedirect(user);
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
        var user = (UserView) session.getAttribute("user");
        if (user != null) return homeRedirect(user);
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

    private String homeRedirect(UserView user) {
        return user.role() == AccountRole.ADMIN ? "redirect:/admin" : "redirect:/dashboard";
    }
}
