package com.techmas.goal_tracker.milestone;

import com.techmas.goal_tracker.goal.Goal;
import com.techmas.goal_tracker.goal.GoalController;
import com.techmas.goal_tracker.goal.GoalRepository;
import com.techmas.goal_tracker.milestone.MilestonePlan.PlannedMilestone;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;


@RestController
@RequestMapping("/api/goals/{goalId}/milestones")
public class MilestoneController {

    private final GoalRepository goals;
    private final MilestoneRepository milestones;
    private final MilestonePlanner planner;

    public MilestoneController(GoalRepository goals, MilestoneRepository milestones, MilestonePlanner planner){
        this.goals = goals;
        this.milestones = milestones;
        this.planner = planner;
    }

    @GetMapping
    public List<Milestone> list(@PathVariable Long goalId){
        Goal goal = findGoal(goalId);

        return milestones.findByGoalOrderByMonthAsc(goal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public List<Milestone> create(@PathVariable Long goalId){
        // Find the goal or return 404
        Goal goal = findGoal(goalId);

        // Reject duplicate milestone generation
        if(milestones.existsByGoal(goal)){
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This goal already has milestones"
            );
        }
        // Ask Gemini to generate and validate milestones.
        List<PlannedMilestone> plan = planner.plan(goal);

        // Convert Gemini's suggestions into DB entities
        List<Milestone> rows = plan.stream().map(suggestions -> new Milestone(
                goal,
                suggestions.month(),
                suggestions.title().strip()
        )).toList();

        // Save all 12 milestone
        milestones.saveAll(rows);

        // Return the saved milestone in chronological order
        return milestones.findByGoalOrderByMonthAsc(goal);
    }

    // Reuses the existing 404 response from GoalController
    private Goal findGoal(Long goalId){
        return goals.findById(goalId).orElseThrow(() -> GoalController.notFound(goalId));
    }
}
