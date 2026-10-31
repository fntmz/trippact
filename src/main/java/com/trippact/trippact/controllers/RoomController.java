package com.trippact.trippact.controllers;

import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Controller
public class RoomController {
    private RoomRepository roomRepo;

    public RoomController(RoomRepository roomRepo) {
        this.roomRepo = roomRepo;
    }

    @GetMapping("/rooms/create")
    public String createRoom(Model model) {
        model.addAttribute("room", new Room());
        return "create";
    }
    @PostMapping("/rooms/create")
    public String creatingRoom(@RequestParam Map<String,String> roomData, HttpServletResponse response, HttpSession session) {
        Integer ownerId = (Integer) session.getAttribute("id");
        String name = roomData.get("name");
        String destination = roomData.get("destination");
        
        //auto generating the trip code
        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        Random rand = new Random();
        String tripCode = "";

        for (int i = 0; i < 6; i++){
            tripCode += chars.charAt(rand.nextInt(chars.length()));
        }
        roomRepo.save(new Room(ownerId, name, destination, tripCode, new ArrayList<>()));
        
        return "redirect:/index";
    }
}