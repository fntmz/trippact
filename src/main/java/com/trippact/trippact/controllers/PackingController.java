package com.trippact.trippact.controllers;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.PackingService;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PackingController {

    private final PackingService packingService;

    public PackingController(PackingService packingService) {
        this.packingService = packingService;
    }

    @PostMapping("/rooms/{roomId}/packing/add")
    public String addItem(@PathVariable Long roomId,
                          @RequestParam String name,
                          @RequestParam int quantity,
                          HttpSession session) {
        packingService.addItem(roomId, currentUser(session), name, quantity);
        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/delete")
    public String deleteItem(@PathVariable Long roomId,
                             @PathVariable Long itemId,
                             HttpSession session) {
        packingService.deleteItem(roomId, itemId, currentUser(session));
        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/claim")
    public String claimItem(@PathVariable Long roomId,
                            @PathVariable Long itemId,
                            HttpSession session) {
        packingService.claimItem(roomId, itemId, currentUser(session));
        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/unclaim")
    public String unclaimItem(@PathVariable Long roomId,
                              @PathVariable Long itemId,
                              HttpSession session) {
        packingService.unclaimItem(roomId, itemId, currentUser(session));
        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/pack")
    public String markPacked(@PathVariable Long roomId,
                             @PathVariable Long itemId,
                             HttpSession session) {
        packingService.setPacked(roomId, itemId, currentUser(session), true);
        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/unpack")
    public String markUnpacked(@PathVariable Long roomId,
                               @PathVariable Long itemId,
                               HttpSession session) {
        packingService.setPacked(roomId, itemId, currentUser(session), false);
        return redirectToRoom(roomId);
    }

    private UserView currentUser(HttpSession session) {
        return (UserView) session.getAttribute("user");
    }

    private String redirectToRoom(Long roomId) {
        return "redirect:/rooms/" + roomId;
    }
}