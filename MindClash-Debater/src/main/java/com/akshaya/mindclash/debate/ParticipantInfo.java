package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.agents.ArgumentType;
import com.akshaya.mindclash.agents.ParticipantType;

public record ParticipantInfo(
        String id,
        ParticipantType type,
        String name,
        ModelOption model,
        String personality,
        ArgumentType position
) {}
