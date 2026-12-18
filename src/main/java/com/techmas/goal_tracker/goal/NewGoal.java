package com.techmas.goal_tracker.goal;

//What someone sends us to create a goal: a title and why.
//There is no id here, because our app picks the id, not the sender

//It's a record: a short way to write a class whose data never changes
//Java writes the constructor and the methods to read each fields for us

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

//Rules for the title. These are the "Edge cases" from day 2 of advent calendar
// @NotBlank: can't be missing, empty, or only spaces
// @Size: can't be longer than 100 chars
// message: what we tell the sender if they break the rule.
//The why is optional so we don't include @NotBlank, but the max length we do
public record NewGoal(
    @NotBlank(message = "title can't be empty")
    @Size(max = 100, message = "title must be 100 characters or less")
    String title,

    @Size(max = 500, message = "why must be 500 chars or less")
    String why
) {}
