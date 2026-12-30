package com.techmas.goal_tracker.coach;

// Ai coach's response, including the facts behind it
public record Nudge(String nudge, BasedOn basedOn) {

    // Verified progress info supplied to the ai coach.
    // The milestone is null when the current month has none
    public record BasedOn(
            int currentStreak,
            boolean checkedInThisWeek,
            int onTrackPercent,
            int checkInsSent,
            String milestone
    ){}
}
