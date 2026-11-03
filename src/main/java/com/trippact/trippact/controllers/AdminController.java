package com.trippact.trippact.controllers;

import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.models.RoomRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminController {

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;

    public AdminController(UserRepository userRepository,
                           RoomRepository roomRepository) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
    }

    @GetMapping("/admin")
    public String adminDashboard(Model model) {

        model.addAttribute("users", userRepository.findAll());
        model.addAttribute("rooms", roomRepository.findAll());

        return "admin";
    }

    @PostMapping("/admin/rooms/{id}/delete")
    public String deleteRoom(
            @PathVariable Integer id,
            RedirectAttributes redirectAttributes) {

        if (!roomRepository.existsById(id)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Room not found.");
            return "redirect:/admin";
        }

        roomRepository.deleteById(id);

        redirectAttributes.addFlashAttribute(
                "success", "Room deleted successfully.");

        return "redirect:/admin";
    }

}