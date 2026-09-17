package com.akshaya.mindclash.scoring;

import java.util.Map;

public record DebateVerdict(
        String winner,
        double proDebaterTotal,
        double conDebaterTotal,
        Map<String, Double> proDebaterCategoryAverages,
        Map<String, Double> conDebaterCategoryAverages
) { }