package com.techmas.goal_tracker.milestone;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class MilestoneApiTest {


    // A fake AI model that returns a predetermined answer
    static class FakeChatModel implements ChatModel{

        String answer;
        int calls;

        @Override
        public ChatResponse call(Prompt prompt){
            calls++;

            var message = new AssistantMessage(answer);

            return new ChatResponse(List.of(new Generation(message)));
        }
    }

    // Register our fake AI model for this test class
    @TestConfiguration
    static class FakeAi {

        @Bean
        FakeChatModel  fakeChatModel(){
            return new FakeChatModel();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    FakeChatModel fake;

    @Autowired
    MilestoneRepository milestones;

    @BeforeEach
    void resetFake(){
        fake.calls = 0;
        fake.answer = planJson(12);
    }

    // Create a test goal and return its location header
    private String createGoal() throws Exception {

        return mvc.perform(post("/api/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "title": "Learn Java",
                              "why": "Become a better developer"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn()
                .getResponse()
                .getHeader("Location");
    }

    // Generate fake milestones in reverse chronological order
    private static String planJson(int count) {

        return IntStream.rangeClosed(1, count)
                .map(i -> count + 1 - i)
                .mapToObj(m -> "{\"month\":" + m
                        + ",\"title\":\" Step " + m + " \"}")
                .collect(Collectors.joining(
                        ",",
                        "{\"milestones\":[",
                        "]}"
                ));
    }

    @Test
    void savesAndListsInMonthOrder() throws Exception {

        String url = createGoal() + "/milestones";

        mvc.perform(post(url))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].month").value(1))
                .andExpect(jsonPath("$[0].title").value("Step 1"))
                .andExpect(jsonPath("$[0].done").value(false))
                .andExpect(jsonPath("$[11].month").value(12));

        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].title").value("Step 1"));

        assertEquals(1, fake.calls);
    }

    @Test
    void duplicatePostSkipsModel() throws Exception {

        String url = createGoal() + "/milestones";

        mvc.perform(post(url))
                .andExpect(status().isCreated());

        mvc.perform(post(url))
                .andExpect(status().isConflict());

        assertEquals(1, fake.calls);
    }

    @Test
    void missingGoalSkipsModel() throws Exception {

        String url = "/api/goals/-1/milestones";

        mvc.perform(get(url))
                .andExpect(status().isNotFound());

        mvc.perform(post(url))
                .andExpect(status().isNotFound());

        assertEquals(0, fake.calls);
    }

    @Test
    void deletingGoalRemovesMilestones() throws Exception {

        String goal = createGoal();

        long before = milestones.count();

        mvc.perform(post(goal + "/milestones"))
                .andExpect(status().isCreated());

        assertEquals(before + 12, milestones.count());

        mvc.perform(delete(goal))
                .andExpect(status().isNoContent());

        assertEquals(before, milestones.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "duplicate", "range", "blank", "malformed"})
    void rejectsBadAnswers(String scenario) throws Exception {

        String url = createGoal() + "/milestones";

        fake.answer = switch (scenario) {

            case "short" -> planJson(11);

            case "duplicate" -> planJson(12)
                    .replace("\"month\":12", "\"month\":11");

            case "range" -> planJson(12)
                    .replace("\"month\":12", "\"month\":13");

            case "blank" -> planJson(12)
                    .replace("Step 12", "");

            case "malformed" -> "Here is your plan!";

            default -> throw new IllegalArgumentException(scenario);
        };

        mvc.perform(post(url))
                .andExpect(status().isBadGateway());

        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
