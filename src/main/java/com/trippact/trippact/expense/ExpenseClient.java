package com.trippact.trippact.expense;
import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExpenseClient {
    public record ExchangeRate(BigDecimal rate){}
    private final RestClient expenseClient;
    
    public ExpenseClient(RestClient.Builder builder){
        this.expenseClient = builder.baseUrl("https://api.frankfurter.dev/v2").build();
    }
    public BigDecimal getRate(String base, String quote){
        ExchangeRate response = expenseClient.get().uri("/rate/{base}/{quote}", base, quote).retrieve().body(ExchangeRate.class);
        if(response == null || response.rate() == null){
            throw new IllegalStateException("Empty response from Frankfurter API, bayern munich better");
        }
        BigDecimal yquefue = response.rate();
        if(yquefue.compareTo(new BigDecimal(0))<0){
            yquefue.negate();
        }
        return yquefue;
    }
    public BigDecimal convertToCAD(String currency, BigDecimal og_cost){
        return og_cost.multiply(getRate(currency, "cad")).setScale(2,RoundingMode.HALF_UP);
    }
}
