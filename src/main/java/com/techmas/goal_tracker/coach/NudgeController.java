package com.techmas.goal_tracker.coach;

import com.techmas.goal_tracker.goal.Goal;
import com.techmas.goal_tracker.goal.GoalController;
import com.techmas.goal_tracker.goal.GoalRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NudgeController {

    private final GoalRepository goals;
    private final NudgeService coach;

    public NudgeController(GoalRepository goals, NudgeService coach) {
        this.goals = goals;
        this.coach = coach;
    }

    // GET /api/goals/{goalId}/nudge
    // Generate a personalized weekly coaching message
    @GetMapping("/api/goals/{goalId}/nudge")
    public Nudge nudge(@PathVariable Long goalId) {

        //1. Find the goal or return 404.
        Goal goal = goals.findById(goalId)
                .orElseThrow(() -> GoalController.notFound(goalId));

        // 2. Delegate coaching to the service.
        return coach.nudge(goal);
    }
}
