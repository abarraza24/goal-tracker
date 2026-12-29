package com.techmas.goal_tracker.ai;

// Test run without the AI profile (AI is off in src/test/resources/application.yaml),
// so these checks what happens when there's no model. The never call Gemini

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
public class AskApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    @DisplayName("AI switched off returns 503 with instructions")
    void aiOff() throws Exception{

        mvc.perform(get("/api/ai/ask")
                .param("q", "Give me one Java tip"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail")
                        .value("AI is switched off: run with the ai profile"));
    }

    @Test
    @DisplayName("Empty question returns 400")
    void emptyQuestion() throws Exception {

        mvc.perform(get("/api/ai/ask")
                .param("q", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("question can't be empty")
                );
    }

    @Test
    @DisplayName("Whitespace-only question returns 400")
    void whitespaceQuestion() throws Exception {

        mvc.perform(get("/api/ai/ask")
                        .param("q", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("question can't be empty"));
    }

    @Test
    @DisplayName("Missing question parameter returns 400")
    void missingQuestion() throws Exception {

        mvc.perform(get("/api/ai/ask"))
                .andExpect(status().isBadRequest());
    }
}
