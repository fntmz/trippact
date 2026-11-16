package com.trippact.trippact.controllers;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.models.PackingService;

import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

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
                          HttpSession session,
                          RedirectAttributes redirectAttributes) {

        try {
            packingService.addItem(
                roomId, currentUser(session), name, quantity);

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Packing item added successfully.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/delete")
    public String deleteItem(@PathVariable Long roomId,
                             @PathVariable Long itemId,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {

        try {
            packingService.deleteItem(
                roomId, itemId, currentUser(session));

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Packing item deleted successfully.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/claim")
    public String claimItem(@PathVariable Long roomId,
                            @PathVariable Long itemId,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {

        try {
            packingService.claimItem(
                roomId, itemId, currentUser(session));

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Item claimed successfully.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/unclaim")
    public String unclaimItem(@PathVariable Long roomId,
                              @PathVariable Long itemId,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {

        try {
            packingService.unclaimItem(
                roomId, itemId, currentUser(session));

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Item unclaimed successfully.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/pack")
    public String markPacked(@PathVariable Long roomId,
                             @PathVariable Long itemId,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {

        try {
            packingService.setPacked(
                roomId, itemId, currentUser(session), true);

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Item marked as packed.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    @PostMapping("/rooms/{roomId}/packing/{itemId}/unpack")
    public String markUnpacked(@PathVariable Long roomId,
                               @PathVariable Long itemId,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {

        try {
            packingService.setPacked(
                roomId, itemId, currentUser(session), false);

            redirectAttributes.addFlashAttribute(
                "packingSuccess", "Item marked as unpacked.");

        } catch (ResponseStatusException e) {
            handleError(e, redirectAttributes);
        }

        return redirectToRoom(roomId);
    }

    // Convert expected packing errors into user-friendly messages.
    // Authorization and missing-resource errors retain their HTTP status.
    private void handleError(ResponseStatusException e,
                             RedirectAttributes redirectAttributes) {

        int status = e.getStatusCode().value();

        if (status == HttpStatus.UNAUTHORIZED.value()
                || status == HttpStatus.FORBIDDEN.value()
                || status == HttpStatus.NOT_FOUND.value()) {
            throw e;
        }

        String message;

        if (status == HttpStatus.CONFLICT.value()) {
            message = "This item has already been claimed.";
        } else if (status == HttpStatus.BAD_REQUEST.value()) {
            message = e.getReason() != null
                ? e.getReason()
                : "Please check the item details.";
        } else {
            throw e;
        }

        redirectAttributes.addFlashAttribute("packingError", message);
    }

    private UserView currentUser(HttpSession session) {
        return (UserView) session.getAttribute("user");
    }

    private String redirectToRoom(Long roomId) {
        return "redirect:/rooms/" + roomId;
    }
}