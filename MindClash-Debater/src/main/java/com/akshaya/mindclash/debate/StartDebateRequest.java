package com.akshaya.mindclash.debate;

import java.util.List;

public record StartDebateRequest(
        String topic,
        String proDebaterId,
        String proDebaterName,
        String proPersonality,
        String conDebaterId,
        String conDebaterName,
        String conPersonality,
        String moderatorId,
        String moderatorPersonality,
        List<String> judgeIds,
        int numberOfRounds
) {
}
