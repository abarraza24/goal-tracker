package com.techmas.goal_tracker.checkin;

import com.techmas.goal_tracker.goal.Goal;
import com.techmas.goal_tracker.goal.GoalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.*;
import org.springframework.ai.vectorstore.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(
        properties = "spring.datasource.url=jdbc:h2:mem:searchtests"
)
@AutoConfigureMockMvc
@Transactional
class CheckInSearchApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    GoalRepository goals;

    @Autowired
    CheckInRepository checkIns;

    @Autowired
    SimpleVectorStore store;

    static class FakeEmbeddingModel implements EmbeddingModel {

        private float[] vector(String text) {

            String s = text.toLowerCase(Locale.ROOT);

            if (s.contains("tired") || s.contains("exhausted")) {
                return new float[]{1, 0};
            }

            return new float[]{0, 1};
        }

        @Override
        public float[] embed(Document document) {
            return vector(
                    java.util.Objects.requireNonNull(document.getText())
            );
        }

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {

            List<String> texts = request.getInstructions();

            return new EmbeddingResponse(
                    IntStream.range(0, texts.size())
                            .mapToObj(i -> new Embedding(
                                    vector(texts.get(i)), i
                            ))
                            .toList()
            );
        }
    }

    @TestConfiguration
    static class SearchConfig {

        @Bean
        SimpleVectorStore vectorStore() {

            return SimpleVectorStore.builder(
                    new FakeEmbeddingModel()
            ).build();
        }
    }

    @AfterEach
    void clearVectors() {
        store.delete("goalId > 0");
    }

    private Goal goal() {
        return goals.save(
                new Goal("Learn Java", "Become a better developer")
        );
    }

    private String path(Goal goal) {
        return "/api/goals/" + goal.getId() + "/check-ins";
    }

    private int vectorCount(Goal goal) {

        return store.similaritySearch(
                SearchRequest.builder()
                        .query("tired")
                        .filterExpression("goalId == " + goal.getId())
                        .topK(100)
                        .build()
        ).size();
    }

    @Test
    void ranksNewNotesByMeaning() throws Exception {

        Goal g = goal();

        mvc.perform(post(path(g))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "onTrack": true,
                              "note": "Practiced loops",
                              "date": "2024-01-01"
                            }
                            """))
                .andExpect(status().isCreated());

        mvc.perform(post(path(g))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "onTrack": false,
                              "note": "Exhausted after work",
                              "date": "2024-01-08"
                            }
                            """))
                .andExpect(status().isCreated());

        mvc.perform(get(path(g) + "/search")
                        .param("q", "tired"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].checkIn.note")
                        .value("Exhausted after work"))
                .andExpect(jsonPath("$[0].score").value(1.0))
                .andExpect(jsonPath("$[1].checkIn.note")
                        .value("Practiced loops"));
    }

    @Test
    void reindexSkipsEmptyNotesAndAvoidsDuplicates() throws Exception {

        Goal g = goal();

        LocalDate monday = LocalDate.of(2024, 1, 1);

        checkIns.save(new CheckIn(
                g, monday, true, "Practiced loops"
        ));

        checkIns.save(new CheckIn(
                g, monday.plusWeeks(1), false, "  "
        ));

        checkIns.save(new CheckIn(
                g, monday.plusWeeks(2), false, null
        ));

        assertEquals(0, vectorCount(g));

        for (int i = 0; i < 2; i++) {

            mvc.perform(post(path(g) + "/reindex"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.indexed").value(1));

            assertEquals(1, vectorCount(g));
        }
    }

    @Test
    void limitsResultsToFiveWithinOneGoal() throws Exception {

        Goal g = goal();
        Goal other = goal();

        LocalDate monday = LocalDate.of(2024, 1, 1);

        for (int i = 0; i < 6; i++) {
            checkIns.save(new CheckIn(
                    g,
                    monday.plusWeeks(i),
                    true,
                    "Practiced loops"
            ));
        }

        checkIns.save(new CheckIn(
                other,
                monday,
                false,
                "Exhausted"
        ));

        mvc.perform(post(path(g) + "/reindex"))
                .andExpect(status().isOk());

        mvc.perform(post(path(other) + "/reindex"))
                .andExpect(status().isOk());

        mvc.perform(get(path(g) + "/search")
                        .param("q", "tired"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].checkIn.note")
                        .value("Practiced loops"));
    }

    @Test
    void deletingOneGoalKeepsOtherVectors() throws Exception {

        Goal g = goal();
        Goal other = goal();

        for (Goal current : List.of(g, other)) {

            checkIns.save(new CheckIn(
                    current,
                    LocalDate.of(2024, 1, 1),
                    false,
                    "Exhausted"
            ));

            mvc.perform(post(path(current) + "/reindex"))
                    .andExpect(status().isOk());

            assertEquals(1, vectorCount(current));
        }

        mvc.perform(delete("/api/goals/{id}", g.getId()))
                .andExpect(status().isNoContent());

        assertEquals(0, vectorCount(g));
        assertEquals(1, vectorCount(other));
    }

    @Test
    void rejectsMissingOrBlankQuery() throws Exception {

        String url = path(goal()) + "/search";

        mvc.perform(get(url))
                .andExpect(status().isBadRequest());

        mvc.perform(get(url).param("q", "  "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownGoalReturns404() throws Exception {

        String url = "/api/goals/999999/check-ins";

        mvc.perform(get(url + "/search")
                        .param("q", "tired"))
                .andExpect(status().isNotFound());

        mvc.perform(post(url + "/reindex"))
                .andExpect(status().isNotFound());
    }
}
