package com.akshaya.mindclash.scoring;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.akshaya.mindclash.debate.DebateFailureException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ScoringService {
    private static final List<String> CATEGORIES = List.of(
            "Logic", "Evidence", "Persuasion", "Consistency", "Clarity", "Respectfulness");
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DebateVerdict findTheWinner(List<String> scores) {
        Map<String, List<Integer>> proScores = emptyScoreLists();
        Map<String, List<Integer>> conScores = emptyScoreLists();

        for (String score : scores) {
            addJudgeScores(score, proScores, conScores);
        }

        if (proScores.get("Logic").isEmpty()) {
            throw new DebateFailureException("Unable to score this debate. Please try again.");
        }

        Map<String, Double> proCategoryAverages = new LinkedHashMap<>();
        Map<String, Double> conCategoryAverages = new LinkedHashMap<>();
        double proTotal = 0;
        double conTotal = 0;

        for (String category : CATEGORIES) {
            List<Integer> proCategoryScores = proScores.get(category);
            List<Integer> conCategoryScores = conScores.get(category);

            double proAverage = proCategoryScores.stream().mapToInt(Integer::intValue).average().orElse(0);
            double conAverage = conCategoryScores.stream().mapToInt(Integer::intValue).average().orElse(0);

            proCategoryAverages.put(category, proAverage);
            conCategoryAverages.put(category, conAverage);

            proTotal += proAverage;
            conTotal += conAverage;
        }

        String winner;
        if (proTotal > conTotal) {
            winner = "PRO";
        } else if (conTotal > proTotal) {
            winner = "CON";
        } else {
            winner = "Tie";
        }

        return new DebateVerdict(winner, proTotal, conTotal, proCategoryAverages, conCategoryAverages);
    }

    private Map<String, List<Integer>> emptyScoreLists() {
        Map<String, List<Integer>> scoreLists = new LinkedHashMap<>();
        CATEGORIES.forEach(category -> scoreLists.put(category, new ArrayList<>()));
        return scoreLists;
    }

    private void addJudgeScores(String response, Map<String, List<Integer>> proScores, Map<String, List<Integer>> conScores) {
        try {
            JudgeScores judgeScores = objectMapper.readValue(response, JudgeScores.class);
            if (judgeScores == null) throw new IllegalArgumentException("Missing judge scores.");
            // Validate the whole response before changing any category averages.
            for (String category : CATEGORIES) {
                validate(scoreFor(category, judgeScores));
            }
            for (String category : CATEGORIES) {
                JudgeScores.Score score = scoreFor(category, judgeScores);
                proScores.get(category).add(score.proDebater());
                conScores.get(category).add(score.conDebater());
            }
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            // Exclude this judge entirely; zero is a real score, not a failure marker.
        }
    }

    private JudgeScores.Score scoreFor(String category, JudgeScores scores) {
        return switch (category) {
            case "Logic" -> scores.logic();
            case "Evidence" -> scores.evidence();
            case "Persuasion" -> scores.persuasion();
            case "Consistency" -> scores.consistency();
            case "Clarity" -> scores.clarity();
            case "Respectfulness" -> scores.respectfulness();
            default -> throw new IllegalArgumentException("Unknown scoring category.");
        };
    }

    private void validate(JudgeScores.Score score) {
        if (score == null || score.proDebater() == null || score.conDebater() == null
                || score.proDebater() < 0 || score.proDebater() > 10
                || score.conDebater() < 0 || score.conDebater() > 10) {
            throw new IllegalArgumentException("A judge score must be an integer from 0 to 10.");
        }
    }
}
