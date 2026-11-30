package com.trippact.trippact.controllers;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.trippact.trippact.expense.ExpenseService;
import com.trippact.trippact.account.AccountService.UserView;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;
import java.util.List;
import java.math.BigDecimal;

import com.trippact.trippact.expense.ExpenseClient;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.RequestBody;



@Controller 
@RequestMapping ("/rooms/{roomId}/expenses")
public class ExpenseController{

    private final ExpenseService expenseService;
    private final ExpenseClient expenseClient;
    
    public ExpenseController(ExpenseService yquefue,ExpenseClient expenseClient){
        this.expenseService = yquefue;
        this.expenseClient = expenseClient;
    }

    @PostMapping("/add")
    public String addExpense(@PathVariable Long roomId, @RequestParam Map<String,String> data,@RequestParam(required=false) List<Long> participantsId ,HttpSession session, RedirectAttributes redirectAttributes){
        var user = (UserView) session.getAttribute("user");
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            String description = data.get("description");
            BigDecimal og_cost = new BigDecimal(data.get("amount"));
            String currency = data.get("currency");
            BigDecimal cad_cost = !"CAD".equals(currency) ? expenseClient.convertToCAD(currency, og_cost) : og_cost;
            Long payerId = Long.parseLong(data.get("payerId"));
            int split = participantsId.isEmpty() ? 0 : participantsId.size();

            expenseService.add(user, roomId, description, og_cost, currency, cad_cost, split, payerId, participantsId);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/rooms/" + roomId + "#expense-panel";
    }
    
    

    
}