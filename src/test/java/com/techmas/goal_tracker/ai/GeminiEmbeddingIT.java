package com.techmas.goal_tracker.ai;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiTextEmbeddingAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
//IT stands for Integration Test

@SpringBootTest(
        classes = GeminiEmbeddingIT.EmbeddingConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.config.name=application-ai"
)
@ActiveProfiles({"ai", "oracle"})
public class GeminiEmbeddingIT {

    // Load only the Gemini embedding components
    @ImportAutoConfiguration({
            GoogleGenAiEmbeddingConnectionAutoConfiguration.class,
            GoogleGenAiTextEmbeddingAutoConfiguration.class
    })
    static class EmbeddingConfig {}

    @Autowired
    EmbeddingModel model;

    @Test
    void embedsCheckIn() {
        // Same doc that I used when testing with curl
        String note = "title: none | text: Exhausted after work and skipped studying Java.";
        //Generate the embedding
        float[] vector = model.embed(note);
        //Display and verify the dimensions
        System.out.println("Dimensions = " + vector.length);

        assertEquals(768, vector.length);
        //Display only the first ten numerical values
        System.out.println(
                "First 10 = " +
                        Arrays.toString(Arrays.copyOf(vector, 10))
        );
    }
}
