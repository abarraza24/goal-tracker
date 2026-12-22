package com.techmas.goal_tracker.progress;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

// Unit tests. No Spring, no DB, just call the method and check the answer.
// Each test is Arrange (set up) -> Act (call it) -> Assert (check it).
class StreakCalculatorTest {

    // A fixed "today" (Tuesday Dec 22, 2026), so the test pass on any day.
    static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    static final LocalDate THIS_WEEK = LocalDate.of(2026, 12, 21);


    @Test
    @DisplayName("no check-ins → everything is zero ")
    void noCheckIns(){
        // Map.of() is an empty Map: a goal nobody has checked in on yet.
        Progress progress = StreakCalculator.calculate(Map.of(), TODAY);

        Assertions.assertThat(progress.currentStreak()).isZero();
        Assertions.assertThat(progress.longestStreak()).isZero();
        Assertions.assertThat(progress.onTrackPercent()).isZero();
    }

    @Test
    @DisplayName("3 weeks in a row, including this week → everything is zero ")
    void threeWeeksInARow(){
        // weeks (0, 1, 2): this week, last week, and the week before.
        Progress progress = StreakCalculator.calculate(weeks(0,1,2), TODAY);

        Assertions.assertThat(progress.currentStreak()).isEqualTo(3);
        Assertions.assertThat(progress.checkedInThisWeek()).isTrue();
    }

    @Test
    @DisplayName("Haven't checked in yet this week → the streak isn't broken")
    void thisWeekNotDoneYet(){
        // NO 0 in the list: nothing for this week yet
        Progress progress = StreakCalculator.calculate(weeks(1,2), TODAY);

        Assertions.assertThat(progress.currentStreak()).isEqualTo(2);
        Assertions.assertThat(progress.checkedInThisWeek()).isFalse();
    }

    @Test
    @DisplayName("missed last week → streaks reset to 0")
    void missedLastWeek(){
        // Nothing this week (0) or last week (1): the chain is broken
        Progress progress = StreakCalculator.calculate(weeks(2,3,4), TODAY);

        Assertions.assertThat(progress.currentStreak()).isZero();
        Assertions.assertThat(progress.longestStreak()).isEqualTo(3); //Old run still counts here.

    }

    @Test
    @DisplayName("a gap splits the streak; longest remembers the best run")
    void longestStreakSurvivesAGap(){
        // Two runs with a gap between them: weeks 0-1 (2 long) and weeks 5-8 (4 Long).
        Progress progress = StreakCalculator.calculate(weeks(0, 1, 5, 6, 7, 8), TODAY);

        Assertions.assertThat(progress.currentStreak()).isEqualTo(2);
        Assertions.assertThat(progress.longestStreak()).isEqualTo(4);
    }

    @Test
    @DisplayName("on-track percent counts only weeks marked on track")
    void onTrackPercent(){
        // Three weeks, all... then change las week to "Not on track"
        Map<LocalDate, Boolean> weeks = new HashMap<>(weeks(0, 1,2));
        weeks.put(THIS_WEEK.minusWeeks(1), false);

        Progress progress = StreakCalculator.calculate(weeks, TODAY);

        Assertions.assertThat(progress.weeksOnTrack()).isEqualTo(2);
        Assertions.assertThat(progress.onTrackPercent()).isEqualTo(67); // 2 of 3, rounded
    }

    @Test
    @DisplayName("Any day of the week maps to the week's Monday")
    void mondayOf(){
        Assertions.assertThat(StreakCalculator.mondayOf(LocalDate.of(2026, 12, 27)))
                .isEqualTo(THIS_WEEK); // Sunday
        Assertions.assertThat(StreakCalculator.mondayOf(THIS_WEEK))
                .isEqualTo(THIS_WEEK);
    }

    /** Check-ins (all on track) for the given number of weeks ago. 0 = this week. */
    // "int..." means: accept any number of ints, like weeks(1, 2) or weeks(0, 1, 5, 6).
    // This is a helper, not a test: it has no @Test, so JUnit doesn't run it
    private static Map<LocalDate, Boolean> weeks(int... weeksAgo){
        Map<LocalDate, Boolean> result = new HashMap<>();
        for(int w: weeksAgo) result.put(THIS_WEEK.minusWeeks(w), true);
        return result;
    }

}
