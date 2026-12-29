package com.techmas.goal_tracker.milestone;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.techmas.goal_tracker.goal.Goal;
import jakarta.persistence.*;

// A milestone: one step towards a goal, for one month of 2027.
// Many milestones belong to one goal, the same way check-ins do.

// The unique rule: no two rows with the same goal_id AND the same month_number.
// In other words: one milestone per goal per month.
// MileStone represents what the application stores
@Entity
@JsonPropertyOrder({"id", "goalId", "month", "title", "done"})
@Table(uniqueConstraints = @UniqueConstraint(
        columnNames = {"goal_id", "month_number"}
))
public class Milestone {

    // PK
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Connect milestone to goal
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id")
    private Goal goal;

    @Column(name = "month_number", nullable = false)
    private int month;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private boolean done;

    protected Milestone(){}

    public Milestone(Goal goal, int month, String title){
        this.goal = goal;
        this.month = month;
        this.title = title;
    }

    public Long getId() {
        return id;
    }

    public Goal getGoal() {
        return goal;
    }

    public Long getGoalId() {
        return goal.getId();
    }

    public int getMonth() {
        return month;
    }

    public String getTitle() {
        return title;
    }

    public boolean isDone() {
        return done;
    }
}
