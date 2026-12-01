package com.trippact.trippact.controllers;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.expense.ExpenseClient;
import com.trippact.trippact.expense.ExpenseService;

import jakarta.servlet.http.HttpSession;




@Controller 
@RequestMapping ("/rooms/{roomId}/expenses")
public class ExpenseController{

    private final ExpenseService expenseService;
    private final ExpenseClient expenseClient;
    
    public ExpenseController(ExpenseService yquefue,ExpenseClient expenseClient){
        this.expenseService = yquefue;
        this.expenseClient = expenseClient;
    }

    @PostMapping("/add") //plz speed i need this
    public String addExpense(@PathVariable Long roomId, @RequestParam Map<String,String> data,@RequestParam(required=false) List<Long> participantIds ,HttpSession session, RedirectAttributes redirectAttributes){
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            String description = data.get("description");
            BigDecimal og_cost = parseCost(data.get("amount"));
            String currency = data.get("currency");
            BigDecimal cad_cost = null;
            if(og_cost !=null){
                try {
                    cad_cost = "CAD".equals(currency) ? og_cost : expenseClient.convertToCAD(currency, og_cost);
                } catch (RestClientException | IllegalStateException e) {
                    // The exchange rate service is down or sent something unreadable.
                    redirectAttributes.addFlashAttribute("expenseError",
                            "Couldn't get the exchange rate right now. Try again in a moment.");
                    return "redirect:/rooms/" + roomId + "#expenses-panel";
                }
            }
            
            
            Long payerId = Long.parseLong(data.get("payerId"));
            

            expenseService.add(user, roomId, description, og_cost, currency, cad_cost, payerId, participantIds);
            redirectAttributes.addFlashAttribute("expenseSuccess", "Expense added.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/rooms/" + roomId + "#expenses-panel";
    }
    @PostMapping("/{expenseId}/delete")
    public String deleteExpense(@PathVariable Long roomId,@PathVariable Long expenseId, HttpSession session, RedirectAttributes redirectAttributes) {
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        expenseService.delete(roomId, expenseId, user);
        return "redirect:/rooms/" + roomId + "#expenses-panel";
    }
    
    private static BigDecimal parseCost(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid cost, like 25.50.");
        }
    }
    

    
}