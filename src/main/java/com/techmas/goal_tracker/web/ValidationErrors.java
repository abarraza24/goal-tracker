package com.techmas.goal_tracker.web;


import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;


// Turns a failed @valid into a 400 that says what's wrong:
// {"status": 400, "detail": "some fields need fixing", "error" : { "title": "title can't be empty"}}

// @RequestControllerAdvice. this  class handles errors for ALL controllers.
// so we write this once instead of in every controller.
// "extends" ResponseEntityExceptionHandler: Start from Spring's own error
// handling, and only replace the one part we want to improve
@RestControllerAdvice
public class ValidationErrors extends ResponseEntityExceptionHandler {

    // Spring calls this method whenever a @Valid check fials
    // @Override means we are replacing Springs version of it with ours
    // ex holds the details of what went wrong
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request){

        // Collect the broken rules as: field name --> Message.
        // FOr example: "title" -> "Title can't be empty"
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                // putIfAbsent keeps only the first message for each field.
                .forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));

        // ProblemDetail is Spring's standard shape for an error answer
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Some fields need fixing");

        // Add our list of broken rules to it, under the name errors
        problem.setProperty("errors", errors);

        //send it back with status 400 bad request
        return ResponseEntity.badRequest().body(problem);
    }
}
