package com.techmas.goal_tracker.coach;

import com.techmas.goal_tracker.checkin.CheckIn;
import com.techmas.goal_tracker.checkin.CheckInRepository;
import com.techmas.goal_tracker.goal.Goal;
import com.techmas.goal_tracker.milestone.Milestone;
import com.techmas.goal_tracker.milestone.MilestoneRepository;
import com.techmas.goal_tracker.progress.Progress;
import com.techmas.goal_tracker.progress.StreakCalculator;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class NudgeService {

    private final ObjectProvider<ChatModel> chatModel;
    private final CheckInRepository checkIns;
    private final MilestoneRepository milestones;

    public NudgeService(
            ObjectProvider<ChatModel> chatModel,
            CheckInRepository checkIns,
            MilestoneRepository milestones) {

        this.chatModel = chatModel;
        this.checkIns = checkIns;
        this.milestones = milestones;
    }

    public Nudge nudge(Goal goal) {

        // 1. Verify AI is available.
        ChatModel model = chatModel.getIfAvailable();

        if (model == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI is switched off: run with the ai profile"
            );
        }

        // 2. Retrieve the check-in history.
        LocalDate today = LocalDate.now();

        List<CheckIn> all = checkIns.findByGoalOrderByWeekOfDesc(goal);

        // 3. Calculate progress from the full history.
        var weeks = all.stream()
                .collect(Collectors.toMap(
                        CheckIn::getWeekOf,
                        CheckIn::isOnTrack
                ));

        Progress progress = StreakCalculator.calculate(weeks, today);

        // 4. Limit the individual check-ins sent to Gemini.
        List<CheckIn> recent = all.stream()
                .limit(NudgePrompt.MAX_NOTES)
                .toList();

        // 5. Select the appropriate 2027 milestone.
        int month = today.getYear() < 2027 ? 1 : today.getMonthValue();

        Optional<Milestone> milestone = milestones.findByGoalAndMonth(goal, month);

        // 6. Construct the personalized prompt.
        String facts = NudgePrompt.facts(
                goal,
                progress,
                recent,
                milestone,
                today
        );

        // 7. Preserve verified progress information.
        var basedOn = new Nudge.BasedOn(
                progress.currentStreak(),
                progress.checkedInThisWeek(),
                progress.onTrackPercent(),
                recent.size(),
                milestone.map(Milestone::getTitle).orElse(null)
        );

        // 8. Generate the coaching message.
        String answer = ChatClient.create(model)
                .prompt()
                .system(NudgePrompt.RULES)
                .user(facts)
                .call()
                .content();

        // 9. Handle empty responses.
        if (answer == null || answer.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI returned an empty nudge"
            );
        }

        // 10. Return the complete response.
        return new Nudge(answer.strip(), basedOn);
    }
}
