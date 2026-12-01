package com.trippact.trippact.expense;
import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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

    private long roomId;

    @Column(name = "description", length = 1000)
    private String description;

    private String og_currency;

    @Column(precision = 10, scale = 2)
    private BigDecimal og_cost;

    @Column(precision = 10, scale = 2)
    private BigDecimal cad_cost;

    private int split;

    private Long payerId;
    
    
    @ElementCollection 
    private List<Long> participantsId;

    //constructions, setters, getters, and gamers
    public Expense(){this.split = 1;}       //one dude bears all the cost as default
    public Expense(long roomId, String description, String og_currency, BigDecimal og_cost, BigDecimal cad_cost, int split, Long payerId, List<Long> participantsId){
        this.roomId = roomId;
        this.description = description;
        this.og_currency = og_currency;
        this.og_cost = og_cost;
        this.cad_cost = cad_cost;
        this.split = split;
        this.payerId = payerId;
        this.participantsId = participantsId;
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

    public long getRoomId() {
        return roomId;
    }

    public void setRoomId(long roomId) {
        this.roomId = roomId;
    }

    public int getSplit() {
        return split;
    }

    public void setSplit(int split) {
        this.split = split;
    }

    public Long getPayerId() {
        return payerId;
    }

    public void setPayerId(Long payerId) {
        this.payerId = payerId;
    }

    public List<Long> getParticipantsId() {
        return participantsId;
    }

    public void setParticipantsId(List<Long> participantsId) {
        this.participantsId = participantsId;
    }
    public String getDescription() {
        return description;
    }
    public void setDescription(String description) {
        this.description = description;
    }
    
}
