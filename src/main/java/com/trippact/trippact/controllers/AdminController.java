package com.trippact.trippact.controllers;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.models.RoomRepository;

import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminController {

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final ExpenseRepository expenseRepository;

    public AdminController(UserRepository userRepository,
                           RoomRepository roomRepository,
                           ExpenseRepository expenseRepository) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.expenseRepository = expenseRepository;
    }

    @GetMapping("/admin")
    public String adminDashboard(HttpSession session, Model model) {

        AccountService.UserView user =
            (AccountService.UserView) session.getAttribute("user");

        if (user == null) {
            return "redirect:/login";
        }

        if (user.role() != AccountRole.ADMIN) {
            return "redirect:/dashboard";
        }

        model.addAttribute("users", userRepository.findAll());
        model.addAttribute("rooms", roomRepository.findAll());

        return "admin";
    }

    @PostMapping("/admin/rooms/{id}/delete")
    @Transactional
    public String deleteRoom(
            @PathVariable Long id,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        AccountService.UserView user =
            (AccountService.UserView) session.getAttribute("user");

        if (user == null) {
            return "redirect:/login";
        }

        if (user.role() != AccountRole.ADMIN) {
            return "redirect:/dashboard";
        }

        if (!roomRepository.existsById(id)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Room not found.");
            return "redirect:/admin";
        }

        expenseRepository.deleteAll(expenseRepository.findByRoomId(id));
        roomRepository.deleteById(id);

        redirectAttributes.addFlashAttribute(
                "success", "Room deleted successfully.");

        return "redirect:/admin";
    }
}