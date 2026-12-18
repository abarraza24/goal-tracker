package com.techmas.goal_tracker.checkin;


//What someone sends us to check in. A record, Like a new Goal:
// is a snapshot of a request tht we only ever read.
//

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

//There is no goal id here: it comes from the address (/api/goals/1/check-ins)
public record NewCheckIn(

        // @Notnull: this field must be there.
        // It's "Boolean" box typed not primitive "boolean", on purpose.
        // A capital-B Boolean can be empty (null) so we can tell
        //
        @NotNull(message = "say whether you're on track (true or false)")
        Boolean onTrack,

        // Optional, with max length
        @Size(max = 1000, message = "not must be 1000 char or less")
        String note,

        // Optional, Leave it out to check in for this week
        // @PastOrPresent: today or earlier. No checking in for the next week.
        @PastOrPresent(message = "you can't check in for a feature week")
        LocalDate date
){}
