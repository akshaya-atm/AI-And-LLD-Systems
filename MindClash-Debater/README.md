# MindClash Debater

Run a debate between two AI speakers or take either side yourself. A moderator introduces the topic, the speakers alternate arguments, and three AI judges score the finished debate. The browser shows each completed turn as it arrives.

**Java 25 · Spring Boot 4.1 · OpenAI Java SDK · Server-Sent Events (SSE) · Vanilla JavaScript**

## System architecture

[DebateController](src/main/java/com/akshaya/mindclash/web/DebateController.java) runs up to four debates concurrently. Each session has its own worker, human input queue and event stream. The [orchestrator](src/main/java/com/akshaya/mindclash/debate/DebateOrchestrator.java) keeps a separate transcript for each debate.

```mermaid
flowchart TD
    UI["Browser"] -->|Start, submit input or cancel| API["DebateController"]
    API -->|Start worker| Run["DebateOrchestrator"]
    API -->|Human argument| Queue["HumanTurnInput"]
    Queue --> Run
    Run -->|SSE| UI
    Run <--> History["TranscriptStore"]
    Run --> Agents["Moderator, AI speakers and judges"]
    Agents --> Client["LLMClient"]
    Client --> Provider["Groq via OpenAI Java SDK"]
    Run <--> Score["ScoringService"]
```

The browser sends commands over HTTP. The server uses the open SSE response to deliver moderator messages, completed AI arguments, human turn prompts, the verdict and any debate errors.

## How a debate runs

Choose a topic and one to six rounds. Each round starts with the **pro** speaker. The **con** speaker sees that argument in the transcript before responding.

```mermaid
flowchart TD
    Start["Moderator introduces the topic"] --> Turn["Select the next speaker"]
    Turn --> Kind{"Human or AI?"}
    Kind -->|Human| Human["Prompt the speaker and wait for input"]
    Kind -->|AI| AI["Generate a reply using the transcript"]
    Human --> Log["Append the argument to the transcript"]
    AI --> Log
    Log --> More{"Any turns left?"}
    More -->|Yes| Turn
    More -->|No| End["Moderator summarizes the debate"]
    End --> Judges["Three judges evaluate the transcript"]
    Judges --> Verdict["Validate scores and publish the verdict"]
```

For a human turn, the browser acknowledges the turn ID when the input panel opens. The worker waits for the speaker to submit an argument. Speakers can type or use microphone transcription.

## How the judges score

Each judge scores both sides from **0 to 10** on logic, evidence, persuasion, consistency, clarity and respectfulness. [ScoringService](src/main/java/com/akshaya/mindclash/scoring/ScoringService.java) validates each scorecard as a whole. An incomplete or out-of-range scorecard is excluded, while a genuine zero counts.

For each side, the service averages the valid scores in each category and adds the six averages for a total out of **60**. The higher total wins. Equal totals produce a tie. If no scorecard passes validation, the browser receives an error.

## Run locally

Install JDK 25 and Maven 3.9, then open a terminal in `MindClash-Debater/`. The default [configuration](src/main/resources/application.yaml) uses Groq for chat and transcription.

```bash
export LLM_API_KEY="your_groq_api_key"
mvn spring-boot:run
```

Open [localhost:8080](http://localhost:8080/). Spring Boot serves the browser interface and API together. To try a short debate, keep the default AI speakers, select one round and enter “Should cities make public transport free?”

To use a separate key for voice input, set `TRANSCRIPTION_API_KEY` before starting the server. Otherwise transcription uses `LLM_API_KEY`.
