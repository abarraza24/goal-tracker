package com.techmas.goal_tracker.checkin;


// The API for check-ins.
//    GET /api/goals/{goalId}/check-ins -> this goal's check ins, newest first
//    POST /api/goals/{goalId}/ check-ins -> check in for this week (409 if you already did)

// {goalId} in the address is a blank that gets filled in by each request:
// /api/goals/1/check-ins, /api/goals/2/check-ins, and so on.

import com.techmas.goal_tracker.goal.Goal;
import com.techmas.goal_tracker.goal.GoalController;
import com.techmas.goal_tracker.goal.GoalRepository;
import com.techmas.goal_tracker.progress.StreakCalculator;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;


import java.util.Map;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/goals/{goalId}/check-ins")
public class CheckInController {

    // It needs both repos: goals to check the goal exists
    // check-ins to save and load: spring Passes them in, Like in GoalController
    private final GoalRepository goals;
    private final CheckInRepository checkIns;
    private final CheckInSearch search;

    public CheckInController(GoalRepository goals, CheckInRepository checkIns, CheckInSearch search){
        this.goals = goals;
        this.checkIns = checkIns;
        this.search = search;
    }



    // GET -> one goal's check-ins, newest week first. 404 if there's no such goal.
    @GetMapping
    public List<CheckIn> list(@PathVariable Long goalId){
        return checkIns.findByGoalOrderByWeekOfDesc(findGoal(goalId));
    }

    // POST -> Check in. Status 201 or 400 /404/ 409 if something is wrong.
    // @ResponseStatus sets the code for when it works: 201 created.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckIn create(@PathVariable Long goalId, @Valid @RequestBody NewCheckIn request){
        // 1. Make suer the goal exists (404 if not).
        Goal goal = findGoal(goalId);

        // 2. Which day is this check-in for? The date they sent, or today if they sent none.
        LocalDate day = request.date() != null ? request.date() : LocalDate.now();

        // 3. Turn that day into its weeks Monday. A Wed becomes the
        // Monday before it; a Monday stays as it is
        // TemporalAdjusters comes with Java: ready mode ways to move a date
        // to a nearby one. previousOrSome(MONDAY) is "the most recent Monday",
        // or this day if it already is one ". with(...) applies it and hands
        // back a new date, so we don't do the calendar math ourselves
        LocalDate weekOf = StreakCalculator.mondayOf(day);

        // 4. Already checked in for that week? Answer 409 conflict.
        // 409 "Request is fine, but clashes with what's already here"
        if (checkIns.existsByGoalAndWeekOf(goal, weekOf)){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already check in for the week of " + weekOf);
        }

        //5. Save the check in first so it receives a db ID
        CheckIn saved = checkIns.save(
                new CheckIn(
                        goal,
                        weekOf,
                        request.onTrack(),
                        request.note()
                )
        );

        //6. Generate and store embedding if search is enabled
        search.add(saved);

        //7. Return the original saved check in
        return saved;
    }

    @GetMapping("/search")
    public List<CheckInSearch.Match> search(@PathVariable Long goalId, @RequestParam String q) {

        if (q.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "q can't be empty"
            );
        }

        Goal goal = findGoal(goalId);

        return search.findMatches(goal, q);
    }

    // Generate embeddings for existing check-ins.
    @PostMapping("/reindex")
    public Map<String, Integer> reindex(@PathVariable Long goalId) {

        // 1. Make sure the goal exists.
        Goal goal = findGoal(goalId);

        // 2. Retrieve all existing check-ins.
        List<CheckIn> existing = checkIns.findByGoalOrderByWeekOfDesc(goal);

        // 3. Generate and store their embeddings.
        int indexed = search.addAll(existing);

        // 4. Return how many notes were indexed.
        return Map.of("indexed", indexed);
    }


    // Used by both methods: Load the goal, or answer 404 with the same
    // message GoalController uses.
    private Goal findGoal(Long goalId){
        return goals.findById(goalId).orElseThrow(() -> GoalController.notFound(goalId));
    }
}
