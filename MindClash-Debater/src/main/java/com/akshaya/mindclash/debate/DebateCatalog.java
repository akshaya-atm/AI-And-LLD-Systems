package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.agents.ParticipantType;
import com.akshaya.mindclash.config.ModelProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class DebateCatalog {
    private final List<ModelProperties.ModelOption> models;

    public DebateCatalog(ModelProperties modelProperties) {
        if (modelProperties.models() == null || modelProperties.models().isEmpty()) {
            throw new IllegalStateException("Configure at least one chat model.");
        }
        this.models = new ArrayList<>(modelProperties.models());
        Collections.shuffle(this.models);
    }

    public DebateOptions options() {
        return new DebateOptions(
                List.of(
                        humanParticipant("human-debater-pro", "PRO"),
                        humanParticipant("human-debater-con", "CON"),
                        participant("ai-debater-1", ParticipantType.DEBATER_AI, "Alice", 0, "female", null),
                        participant("ai-debater-2", ParticipantType.DEBATER_AI, "Priya", 1, "female", null),
                        participant("ai-debater-3", ParticipantType.DEBATER_AI, "Rishi", 2, "male", null),
                        participant("ai-debater-4", ParticipantType.DEBATER_AI, "Arjun", 3, "male", null),
                        participant("moderator-1", ParticipantType.MODERATOR, "Moderator", 0, "neutral", null),
                        participant("moderator-2", ParticipantType.MODERATOR, "Moderator", 1, "neutral", null),
                        participant("moderator-3", ParticipantType.MODERATOR, "Moderator", 2, "neutral", null),
                        participant("judge-1", ParticipantType.JUDGE, "Judge I", 0, "neutral", null),
                        participant("judge-2", ParticipantType.JUDGE, "Judge II", 1, "neutral", null),
                        participant("judge-3", ParticipantType.JUDGE, "Judge III", 2, "neutral", null)
                ),
                List.of(new DebateOptions.PersonalityOption("calm and analytical", "Calm & analytical"), new DebateOptions.PersonalityOption("aggressive and blunt", "Aggressive & blunt"), new DebateOptions.PersonalityOption("charismatic and persuasive", "Charismatic & persuasive"), new DebateOptions.PersonalityOption("skeptical and questioning", "Skeptical & questioning"), new DebateOptions.PersonalityOption("diplomatic and balanced", "Diplomatic & balanced"), new DebateOptions.PersonalityOption("witty and sarcastic", "Witty & sarcastic"), new DebateOptions.PersonalityOption("passionate and idealistic", "Passionate & idealistic")),
                new DebateOptions.PersonalityDefaults("charismatic and persuasive", "skeptical and questioning", "diplomatic and balanced"),
                new DebateOptions.RoundSettings(1, 6, 3),
                new DebateOptions.DefaultSelections("ai-debater-1", "ai-debater-2", "moderator-1", List.of("judge-1", "judge-2", "judge-3"))
        );
    }

    private DebateOptions.ParticipantOption participant(String id, ParticipantType type, String name, int modelIndex, String gender, String side) {
        ModelProperties.ModelOption model = models.get(modelIndex % models.size());
        return new DebateOptions.ParticipantOption(id, type, name, model, gender, side);
    }

    private DebateOptions.ParticipantOption humanParticipant(String id, String side) {
        return new DebateOptions.ParticipantOption(id, ParticipantType.DEBATER_HUMAN, "Live Debater", null, "human", side);
    }
}
