package com.akshaya.mindclash.scoring;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ScoringServiceTests {
    private final ScoringService service = new ScoringService();
    private String scores(int a, int b) {
        return "{" + String.join(",", List.of("logic", "evidence", "persuasion",
                "consistency", "clarity", "respectfulness").stream()
                .map(category -> "\"" + category + "\":{\"proDebater\":" + a + ",\"conDebater\":" + b + "}")
                .toList()) + "}";
    }

    @Test
    void invalidLastCategoryDoesNotLeaveEarlierScoresBehind() {
        String invalid = scores(10, 0).replace(
                "\"respectfulness\":{\"proDebater\":10,\"conDebater\":0}",
                "\"respectfulness\":{\"proDebater\":11,\"conDebater\":0}");
        var verdict = service.findTheWinner(List.of(invalid, scores(6, 9), scores(6, 9)));
        verdict.proDebaterCategoryAverages().values().forEach(score -> assertEquals(6.0, score));
        verdict.conDebaterCategoryAverages().values().forEach(score -> assertEquals(9.0, score));
        assertEquals(36.0, verdict.proDebaterTotal());
        assertEquals(54.0, verdict.conDebaterTotal());
        assertEquals("CON", verdict.winner());
    }

    @Test
    void allFailedJudgesDoNotProduceAFakeTie() {
        var error = assertThrows(com.akshaya.mindclash.debate.DebateFailureException.class,
                () -> service.findTheWinner(List.of("{}", "null", "not json")));
        assertEquals("Unable to score this debate. Please try again.", error.getMessage());
    }

    @Test
    void validResponsesKeepTheirScores() {
        var verdict = service.findTheWinner(List.of(scores(8, 5), scores(8, 5), scores(8, 5)));
        assertEquals(48.0, verdict.proDebaterTotal());
        assertEquals(30.0, verdict.conDebaterTotal());
    }

    @Test
    void nullAndIncompleteResponsesAreExcluded() {
        var verdict = service.findTheWinner(List.of("null", "{}", scores(9, 6)));
        assertEquals(54.0, verdict.proDebaterTotal());
        assertEquals(36.0, verdict.conDebaterTotal());
    }
}
