package com.techmas.goal_tracker.milestone;

import com.techmas.goal_tracker.goal.Goal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

// How the app saves and loads milestones.
// Like CheckInRepository, Spring reads each method name and writes the query
public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    // Retrieve milestone in monthly order
    List<Milestone> findByGoalOrderByMonthAsc(Goal goal);

    // Check whether milestone already exist
    boolean existsByGoal(Goal goal);

    // Find the milestone for a specific goal and month
    Optional<Milestone> findByGoalAndMonth(Goal goal, int month);

    // Delete every milestone belonging to a goal
    void deleteByGoal(Goal goal);
}
