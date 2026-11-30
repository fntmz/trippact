package com.trippact.trippact.expense;
import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity 
@Table(name = "expenses")
public class Expense {
    @Id
    @GeneratedValue(strategy= GenerationType.IDENTITY)
    private long id;
    private String og_currency;

    @Column(precision = 10, scale = 2)
    private BigDecimal og_cost;

    @Column(precision = 10, scale = 2)
    private BigDecimal cad_cost;

    //constructions, setters, getters, and gamers
    public Expense(){}
    public Expense(long id, String og_currency, BigDecimal og_cost, BigDecimal cad_cost){
        this.id = id;
        this.og_currency = og_currency;
        this.og_cost = og_cost;
        this.cad_cost = cad_cost;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getOg_currency() {
        return og_currency;
    }

    public void setOg_currency(String og_currency) {
        this.og_currency = og_currency;
    }

    public BigDecimal getOg_cost() {
        return og_cost;
    }

    public void setOg_cost(BigDecimal og_cost) {
        this.og_cost = og_cost;
    }

    public BigDecimal getCad_cost() {
        return cad_cost;
    }

    public void setCad_cost(BigDecimal cad_cost) {
        this.cad_cost = cad_cost;
    }

}
