package com.example.equisplitbackend;

import jakarta.persistence.*;

@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private Integer amount;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String friend;

    // ✅ ADD THIS BELOW
    @Column(nullable = false)
    private String username;

    // ── Getters ──────────────────────────────────────────────
    public String getUsername() {
    return username;
    }

    public void setUsername(String username) {
    this.username = username;
    }

    public Integer getId()          { return id; }
    public Integer getAmount()      { return amount; }
    public String  getDescription() { return description; }
    public String  getCategory()    { return category; }
    public String  getFriend()      { return friend; }
    
    public void setId(Integer id)                { this.id = id; }
    public void setAmount(Integer amount)        { this.amount = amount; }
    public void setDescription(String d)         { this.description = d; }
    public void setCategory(String c)            { this.category = c; }
    public void setFriend(String f)              { this.friend = f; }
}
