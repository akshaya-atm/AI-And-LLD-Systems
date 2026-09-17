package com.akshaya.mindclash.scoring;

public record JudgeScores(
        Score logic,
        Score evidence,
        Score persuasion,
        Score consistency,
        Score clarity,
        Score respectfulness
) {
    public record Score(Integer proDebater, Integer conDebater) {
    }
}
