package com.techmas.goal_tracker.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// GET /api/ai/ask?q=...  →  sends your question to the AI model and returns its answer
@RestController
public class AskController {
    // AI is optional because the app can run without the ai profile
    private final ObjectProvider<ChatModel> models;

    // Constructor-based dependency injection
    public AskController(ObjectProvider<ChatModel> models){
        this.models = models;
    }

    // What our API sends back to the user
    public record Answer(String question, String answer){}

    //Get /api/ai/ask?q=what+is+java
    @GetMapping("/api/ai/ask")
    public Answer ask(@RequestParam("q") String q){

        //1. Reject empty question
        if(q.isBlank()){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "question can't be empty"
            );
        }

        // 2. Check whether AI is enabled
        ChatModel model = models.getIfAvailable();

        if(model == null){
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI is switched off: run with the ai profile"
            );
        }

        // 3. Send the question to Gemini
        String answer = ChatClient.create(model)
                .prompt()
                .user(q)
                .call()
                .content();

        // 4. Return the question and generated answer
        return new Answer(q, answer);
    }
}
