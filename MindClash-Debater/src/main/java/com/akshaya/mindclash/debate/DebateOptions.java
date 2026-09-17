package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.agents.ParticipantType;

import java.util.List;

public record DebateOptions(
        List<ParticipantOption> participants,
        List<PersonalityOption> personalities,
        PersonalityDefaults personalityDefaults,
        RoundSettings roundSettings,
        DefaultSelections defaultSelections
) {
    public record ParticipantOption(String id, ParticipantType type, String name,
                                    @com.fasterxml.jackson.annotation.JsonIgnore ModelOption model,
                                    String gender, String side) {
        @com.fasterxml.jackson.annotation.JsonProperty("modelId")
        public String modelId() { return model == null ? null : model.id(); }

        @com.fasterxml.jackson.annotation.JsonProperty("modelLabel")
        public String modelLabel() { return model == null ? "Human participant" : model.label(); }
    }
    public record PersonalityOption(String value, String label) {}
    public record PersonalityDefaults(String pro, String con, String moderator) {}
    public record RoundSettings(int min, int max, int defaultRounds) {}
    public record DefaultSelections(String proDebater, String conDebater, String moderator, List<String> judges) {}
}
