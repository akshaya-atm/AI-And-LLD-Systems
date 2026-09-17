package com.akshaya.mindclash.provider;

import com.akshaya.mindclash.config.ModelProperties.ModelOption;
import com.akshaya.mindclash.debate.DebateFailureException;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class AiResponseReaderTests {
    private final ModelOption configuration = new ModelOption("demo", "Demo", 900L, "low");
    @Test void malformedResponseGetsOneCorrectionAttempt() {
        AtomicInteger calls = new AtomicInteger();
        LLMClient client = (model, messages) -> {
            assertSame(configuration, model);
            if (calls.incrementAndGet() == 1) return "not json";
            assertTrue(messages.getLast().content().contains("argument"));
            return "{\"argument\":\"Recovered\"}";
        };
        assertEquals("Recovered", AiResponseReader.requestText(client,configuration,List.of(),"argument"));
        assertEquals(2,calls.get());
    }
    @Test void repeatedMalformedOutputStopsAfterTwoAttempts() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(DebateFailureException.class, () -> AiResponseReader.requestText((model,messages) -> {
            calls.incrementAndGet(); return "{\"argument\":\"  \"}";
        },configuration,List.of(),"argument"));
        assertEquals(2,calls.get());
    }
    @Test void validOutputNeedsNoRetryAndEmptyResponsesAreHandled() {
        AtomicInteger calls = new AtomicInteger();
        assertEquals("Hello",AiResponseReader.requestText((model,messages)->{
            calls.incrementAndGet(); return "{\"message\":\"Hello\"}";
        },configuration,List.of(),"message"));
        assertEquals(1,calls.get());
        assertEquals("",AiResponseReader.extractText("","message"));
        assertEquals("",AiResponseReader.extractText("null","message"));
    }
}
