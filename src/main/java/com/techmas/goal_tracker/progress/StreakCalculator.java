package com.techmas.goal_tracker.progress;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.TreeMap;

// Pure Logic. No DB, No web, just data in -> answer out
// Used to test Advent Calendar on Day 11
// "final" makes one with "new". We call its methods directly
// StreakCalculator.calculate(...)
public class StreakCalculator {

    private StreakCalculator(){}

    /**
     * @param weeks  each week checked in (its Monday) → whether you were on track
     * @param today  passed in, not LocalDate.now(), so tests can pick any day
     */
    public static Progress calculate(Map<LocalDate, Boolean> weeks, LocalDate today){
        // A TreeMap is a Map that keeps its keys in order: here, oldest week first
        var sorted = new TreeMap<>(weeks);

        // The Monday of the week we're in, and whether it has a check in.
        LocalDate thisWeek = mondayOf(today);
        boolean checkedInThisWeek = sorted.containsKey(thisWeek);

        // CURRENT STREAK
        // A streak isn't broke until the week is over: if you haven't checked in
        // yet this week, start counting from last week.
        LocalDate week = checkedInThisWeek ? thisWeek : thisWeek.minusWeeks(1);
        int current = 0;
        // Walk backwards one week at a time. Stop at the first week with no check in.
        while (sorted.containsKey(week)){
            current++;
            week = week.minusWeeks(1);
        }

        // LONGEST STREAK
        // Walk forwards through every week, oldest first.
        // "run" is the Length of the streak we're in the middle of.
        int longest = 0, run = 0;
        LocalDate previous = null;
        for(LocalDate w : sorted.keySet()){
            // Is this week exactly one week after the previous one?
            // Yes -> the run grows by 1. NO - there was a gap, so a new run starts at 1
            run = (previous != null && previous.plusWeeks(1).equals(w)) ? run + 1 : 1;
            // Remember the best run we've seen so far.
            longest = Math.max(longest, run);
            previous = w;
        }

        // ON TRACK
        int total = sorted.size();
        // Count the weeks whose value is true.
        int onTrack = (int) sorted.values().stream().filter(Boolean::booleanValue).count();
        // No check-ins → 0%, instead of dividing by zero.
        // 100f makes this decimal math. With whole numbers, 2 / 3 would be 0.
        int percent = total == 0 ? 0 : Math.round(100f * onTrack / total);

        return new Progress(current, longest, checkedInThisWeek, total, onTrack, percent);
    }

    // Any day -> the Monday of its week. A Monday stays as it is.
    public static LocalDate mondayOf(LocalDate day){
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
