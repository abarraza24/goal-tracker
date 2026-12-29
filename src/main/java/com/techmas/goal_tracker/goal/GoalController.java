package com.techmas.goal_tracker.goal;

// a REST API for goals.

// GET /api/goals  --> List them
// GET /api/goals/{id} --> one goal (404 if it does not exist)
// POST /api/goals --> create one (201 + where to find it)
// DELTE /api/goals/{id} --> delete one (204)
// Goals live in memory for now

//@RestController: this class answers web requests, and what its methods return it sent back as JSON
//@RequestMapping: every address in this class starts with /api/goals

import com.techmas.goal_tracker.checkin.CheckInRepository;
import com.techmas.goal_tracker.milestone.MilestoneRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;


@RestController
@RequestMapping("/api/goals")
public class GoalController {

    // Repos for goals and their associated records
    private final GoalRepository goals;
    private final CheckInRepository checkIns;
    private final MilestoneRepository milestones;

    // Spring creates the repos so we never write "new GoalRepo()"
    // and passes them in here when it creates the controller
    public GoalController(GoalRepository goals, CheckInRepository checkIns, MilestoneRepository milestones){
        this.goals = goals;
        this.checkIns = checkIns;
        this.milestones = milestones;
    }

    //GET /api/goals --> every goal, as JSON list, status 200.
    @GetMapping
    public List<Goal> list(){
        return goals.findAllByOrderByIdAsc();
    }

    //GET /api/goals/1 -> one goal, Status 200, or 404 if there's no such goal.
    // @PathVariable reads the 1 out of the address and places it in "id"
    @GetMapping("/{id}")
    public Goal get(@PathVariable Long id){
        return goals.findById(id).orElseThrow(() -> notFound(id));
    }

    // POST /api/ goals --> create a goal from the JSON that was sent. Status 201
    // @RequestBody turns that JSON into a new goal
    // @Valid checks NewGoal's rules first. If one is broken, this method
    // never runs and the sender gets a 400.
    @PostMapping
    public ResponseEntity<Goal> create(@Valid @RequestBody NewGoal request) {
        // Save() stores the goal as a new row and hands it back,
        // now with the id the db picked
        Goal goal = goals.save(new Goal(request.title().strip(), request.why()));

        //Answer 201 created, with the new goal's address (/api/goals/1)
        //and the goal itself as JSON
        return ResponseEntity.created(URI.create("/api/goals/" + goal.getId())).body(goal);

    }

    // Delete /api/goals/ 1 -> delete one goal. Status 204, or 404 if there's no such goal.
    // @ResponseStatus sets the code for when it works: 204, "done, nothing to send back"
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable Long id){

       Goal goal = get(id);  //reuses the method above, 404 included
        // Delete associated child records
       checkIns.deleteByGoal(goal);
       milestones.deleteByGoal(goal);

       goals.delete(goal); //then the goal itself (parent)
    }

    // The 404 for "no such goals" in one place
    // it's public and static so CheckInController can use it too.
    public static ResponseStatusException notFound(Long id){
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No goal with id" + id);
    }
}
