package com.akshaya.mindclash.debate;

import com.akshaya.mindclash.config.ModelProperties;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DebateCatalogTests {
    @Test void catalogKeepsConfigurationAndPreservesFrontendFields() {
        var model = new ModelProperties.ModelOption("custom/model", "Custom", 1200L, "low");
        var options = new DebateCatalog(new ModelProperties(List.of(model))).options();
        var ai = options.participants().stream().filter(p -> p.id().equals("ai-debater-1")).findFirst().orElseThrow();
        assertSame(model, ai.model());
        var mapper = new tools.jackson.databind.ObjectMapper();
        var json = mapper.readTree(mapper.writeValueAsString(ai));
        assertEquals("custom/model", json.get("modelId").asText());
        assertEquals("Custom", json.get("modelLabel").asText());
        assertFalse(json.has("model"));
        var human = options.participants().getFirst();
        assertNull(human.model());
        var humanJson = mapper.readTree(mapper.writeValueAsString(human));
        assertTrue(humanJson.get("modelId").isNull());
        assertEquals("Human participant", humanJson.get("modelLabel").asText());
    }
}
