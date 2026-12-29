package com.techmas.goal_tracker.checkin;

import com.techmas.goal_tracker.goal.Goal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

import java.util.List;
import java.util.Map;

@Service
public class CheckInSearch {

    private static final Logger log = LoggerFactory.getLogger(CheckInSearch.class);
    private static final int TOP_K = 5;

    private final ObjectProvider<VectorStore> vectorStore;
    private final CheckInRepository checkIns;
    private final Environment environment;

    public CheckInSearch(ObjectProvider<VectorStore> vectorStore, CheckInRepository checkIns,
                         Environment environment) {

        this.vectorStore = vectorStore;
        this.checkIns = checkIns;
        this.environment = environment;
    }

    // A search result containing its similarity score
    // and the original check-in
    public record Match(Double score, CheckIn checkIn) {}

    private VectorStore store(){
        VectorStore store = vectorStore.getIfAvailable();

        if(store == null){
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Search is switched off: run with the oracle and ai profiles"
            );
        }

        return store;
    }

    private static boolean hasNote(CheckIn checkIn){
        return checkIn.getNote() != null && !checkIn.getNote().isBlank();
    }

    private static Document toDocument(CheckIn checkIn) {
        return new Document(
                "check-in-" + checkIn.getId(),
                "title: none | text: " + checkIn.getNote().strip(),
                Map.of(
                        "goalId", Math.toIntExact(checkIn.getGoalId()),
                        "checkInId", Math.toIntExact(checkIn.getId()),
                        "weekOf", checkIn.getWeekOf().toString()
                )
        );
    }

    private static Long checkInId(Document document){
        return Long.parseLong(
                document.getMetadata().get("checkInId").toString()
        );
    }

    public void add(CheckIn checkIn){
        VectorStore store = vectorStore.getIfAvailable();

        if(store == null || !hasNote(checkIn)){
            return;
        }

        try{
            store.add(List.of(toDocument(checkIn)));
        }catch (RuntimeException ex){
            log.warn("Could not index check-in {} ({})",
                     checkIn.getId(),
                     ex.getClass().getSimpleName()
            );
        }
    }

    public int addAll(List<CheckIn> checkIns){
        VectorStore store = store();
        int indexed = 0;

        for(CheckIn checkIn: checkIns){

            if(hasNote(checkIn)){
                store.add(List.of(toDocument(checkIn)));
                indexed++;
            }
        }
        return indexed;
    }

    private static String goalFilter(Goal goal){
        return "goalId == " + goal.getId();
    }

    // Semantic Search
    private List<Document> search(Goal goal, String query){

        if(query == null || query.isBlank()){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "q can't be empty"
            );
        }

        SearchRequest request = SearchRequest.builder()
                .query("task: search result | query: " + query.strip())
                .topK(TOP_K)
                .filterExpression(goalFilter(goal))
                .build();

        return  store().similaritySearch(request);
    }

    // Perform semantic search and retrieve the original check-ins.
    public List<Match> findMatches(Goal goal, String q) {

        // 1. Search for matching vector documents.
        List<Document> documents = search(goal, q);

        // 2. Extract the original check-in IDs.
        List<Long> ids = documents.stream()
                .map(CheckInSearch::checkInId)
                .toList();

        // 3. Retrieve the check-ins belonging to this goal.
        Map<Long, CheckIn> byId = checkIns.findAllById(ids).stream()
                .filter(c -> goal.getId().equals(c.getGoalId()))
                .collect(Collectors.toMap(
                        CheckIn::getId,
                        Function.identity()
                ));

        // 4. Assemble results in similarity order.
        List<Match> matches = new ArrayList<>();

        for (Document doc : documents) {

            CheckIn checkIn = byId.get(checkInId(doc));

            // Skip missing or unrelated check-ins.
            if (checkIn == null) {
                continue;
            }

            // A similarity score may be absent.
            Double score = doc.getScore();

            if (score != null) {
                score = Math.round(score * 100) / 100.0;
            }

            matches.add(new Match(score, checkIn));
        }

        return matches;
    }

    // Delete all vector documents associated with a goal.
    public void removeGoal(Goal goal) {

        VectorStore store = vectorStore.getIfAvailable();

        if (store != null) {

            store.delete(goalFilter(goal));
        } else if (environment.matchesProfiles("oracle")) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Vector cleanup unavailable. Run with oracle and ai profiles."
            );
        }
    }
}
