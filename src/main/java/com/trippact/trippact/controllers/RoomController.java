package com.trippact.trippact.controllers;

import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.trippact.trippact.account.AccountService;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@Controller
public class RoomController {
    private RoomRepository roomRepo;
    private UserRepository userRepo;

    public RoomController(RoomRepository roomRepo) {
        this.roomRepo = roomRepo;
    }
    //getting the create room page
    @PostMapping("/rooms/create")
    public String creatingRoom(@RequestParam Map<String,String> roomData, HttpServletResponse response, HttpSession session) {
        AccountService.UserView user = (AccountService.UserView) session.getAttribute("user");
        if (user == null) {
        return "redirect:/login";
    }
        long ownerId = (Long) session.getAttribute("id");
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
        
        return "redirect:/dashboard";
    }
    //getting the room page
    @GetMapping("rooms/{id}")
    public String getRoom(@PathVariable("id") long id, Model model) {
        Room room = roomRepo.findById(id).orElse(null);
        model.addAttribute("room", room);
        return "room/"+id;
    }

    //editing the destination of a room
    @PostMapping("rooms/{id}/destination")
    public String postDestination(@PathVariable("id") long id, @RequestParam String destination, Model model) {
        Room room = roomRepo.findById(id).orElse(null);   
        room.setDestination(destination);
        roomRepo.save(room);
        return "redirect:/rooms/" + id;
    }
    
    //joining a room via entering the tripCode
    @PostMapping("rooms/join")
    public String joinRoom(@RequestParam("tripCode") String tripCode, Model model, HttpSession session) {
        AccountService.UserView user = (AccountService.UserView) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }

        Room room = roomRepo.findByTripCode(tripCode);
        if(room == null) {
            return "redirect:/dashboard";
        }
        else{
            if(!room.getMembers().contains(user.email())){
                room.getMembers().add(user.email());
                roomRepo.save(room);
            }
            return "redirect:/rooms/" + room.getId();
        }
    }
    //leaving a room
    @PostMapping("rooms/{id}/leave")
    public String leaveRoom(@PathVariable("id") long roomId, Model model, HttpSession session) {
        AccountService.UserView user = (AccountService.UserView) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }

        Room room = roomRepo.findById(roomId).orElse(null);
        if (room != null && room.getMembers().contains(user.email())) {
            room.getMembers().remove(user.email());
            roomRepo.save(room);
        }
        return "redirect:/dashboard";
    }
    //deleting a room
    @PostMapping("rooms/{id}/delete")
    public String deleteRoom(@PathVariable("id") long id, Model model) {
        roomRepo.deleteById(id);
        return "redirect:/dashboard";
    }
    
    @GetMapping("/dashboard")
    String dashboard(HttpSession session, Model model) {
        AccountService.UserView user = (AccountService.UserView) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }
        model.addAttribute("user", user);
        return "dashboard";
    }

}   