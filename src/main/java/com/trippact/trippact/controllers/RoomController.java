package com.trippact.trippact.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

@Controller
public class RoomController {
    private final RoomRepository roomRepo;

    public RoomController(RoomRepository roomRepo) {
        this.roomRepo = roomRepo;
    }

    @GetMapping("/rooms/create")
    public String createRoom(Model model) {
        model.addAttribute("room", new Room());
        return "create";
    }
}