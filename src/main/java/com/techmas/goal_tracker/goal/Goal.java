package com.techmas.goal_tracker.goal;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.persistence.*;

import java.time.Instant;

//What a goal is: three pieces of data, a way to create one,
// and ways to read and change each piece.

// @Entity: "This class is a table".  JPA creates a GOAL table for it
// @JsonPropertyOrder: the order the fields appear in when a goal is sent as JSON.
@Entity
@JsonPropertyOrder({"id", "title", "why", "createdAt"})
public class Goal {

    //The fields: the data every goal has.
    //"Private" means only the code inside this class can touch them directly.
    // @Id: this field is the primary key.
    // @GeneratedValue: the database picks number (1,2,3...) when the row is saved. Until then id empty null
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;  //UUID unique identifier: no two goals share one
    // @Column sets rules the DATABASE enforce on this column:
    // nullable = false -> a  row can't be saved without  a title
    // length = 100 -> the column holds at most 100 chars.

    @Column(nullable = false, length = 100)
    private String title; // what the goal is: "Run a half-marathon"

    @Column(length = 500)
    private String why; // The reason behind it (optional parameter)

    // When the goal was created. Instant is an exact moment in time.
    // Instant.now() fills it at the moment a new Goal is made.
    // updatable = false -> once saved, this column never changes
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    // JPA needs an empty constructor. When it loads a row, it makes an
    // empty Goal first and then fills in the fields.
    // "protected" keeps the rest of our code from using it by accident.
    protected Goal(){}


    //Constructor runs when we write "new Goal(...)
    //It takes the three values and stores them in the fields
    public Goal(String title, String why){
        this.title = title;
        this.why = why;
    }

    //The getters: How other code READS each piece.
    //Spring also uses this to build the JSON it sends back.
    public Long getId() {return  id;}
    public String getTitle(){return title;}
    public String getWhy(){return why;}
    public Instant getCreatedAt(){return createdAt;}

    //The setters: how other code CHANGES a piece.
    //There is no setId on purpose: the id is how we tell goals apart,
    // so it never changes
    public void setTitle(String title) {this.title = title;}
    public void setWhy(String why) {this.why = why;}
}
