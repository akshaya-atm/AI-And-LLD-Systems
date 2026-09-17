initializeSetup();

let activeRun = null;
let finishSpeech = null;

document.getElementById("stop-debate-btn").addEventListener("click", resetSetup);

document.getElementById("start-btn").addEventListener("click", startDebate);

// Coordinate startup.
async function startDebate() {
    if (activeRun) return;
    const selection = validateDebateSetup();
    if (!selection) return;

    const request = buildDebateRequest(selection);
    const run = createDebateRun();
    showDebateScreen(selection);
    await streamDebate(run, request);
}

// Validate and resolve names.
function validateDebateSetup() {
    const topicInput = document.getElementById("topic");
    topicInput.setCustomValidity("");
    const topic = topicInput.value.trim();
    if (!topic) {
        topicInput.setCustomValidity("Please enter a topic for the debate.");
        topicInput.focus();
        topicInput.reportValidity();
        return;
    }
    const proParticipant = byId(sel.proDebater), conParticipant = byId(sel.conDebater);
    const proNameInput = document.getElementById("pro-debater-name");
    const conNameInput = document.getElementById("con-debater-name");
    proNameInput.setCustomValidity("");
    conNameInput.setCustomValidity("");

    const proName = proParticipant.type === "DEBATER_HUMAN"
        ? proNameInput.value.trim()
        : proParticipant.name;
    const conName = conParticipant.type === "DEBATER_HUMAN"
        ? conNameInput.value.trim()
        : conParticipant.name;

    if (proParticipant.type === "DEBATER_HUMAN" && !proName) {
        proNameInput.setCustomValidity("Please enter the PRO debater's name.");
        proNameInput.focus();
        proNameInput.reportValidity();
        return;
    }
    if (conParticipant.type === "DEBATER_HUMAN" && !conName) {
        conNameInput.setCustomValidity("Please enter the CON debater's name.");
        conNameInput.focus();
        conNameInput.reportValidity();
        return;
    }

    let resolvedProName = proName, resolvedConName = conName;
    if (resolvedProName === resolvedConName) {
        resolvedProName = proName + " (PRO)";
        resolvedConName = conName + " (CON)";
    }

    return { topic, proParticipant, conParticipant, resolvedProName, resolvedConName };
}

// Reset playback for this run.
function createDebateRun() {
    eventQueue.length = 0;
    isProcessing = false;
    onQueueDone = null;
    hideHumanInputPanel();
    const run = {
        id: crypto.randomUUID(),
        abort: new AbortController(),
        verdictReceived: false
    };
    activeRun = run;
    document.getElementById("start-btn").disabled = true;

    return run;
}

// Build the backend payload.
function buildDebateRequest(selection) {
    const { topic, proParticipant, conParticipant, resolvedProName, resolvedConName } = selection;
    return {
        topic,
        proDebaterId: sel.proDebater,
        proDebaterName: proParticipant.type === "DEBATER_HUMAN" ? resolvedProName : null,
        proPersonality: sel.proPersonality,
        conDebaterId: sel.conDebater,
        conDebaterName: conParticipant.type === "DEBATER_HUMAN" ? resolvedConName : null,
        conPersonality: sel.conPersonality,
        moderatorId: sel.moderator,
        moderatorPersonality: sel.moderatorPersonality,
        judgeIds: [sel.judgeOne, sel.judgeTwo, sel.judgeThree],
        numberOfRounds: sel.rounds
    };
}

// Prepare participant display data.
function createDebaterDisplay(participant, name) {
    return {
        id: participant.id,
        name,
        gender: participant.gender,
        label: participant.type === "DEBATER_HUMAN"
            ? name
            : name + " (" + participant.modelLabel + ")"
    };
}

// Prepare the debate screen.
function showDebateScreen(selection) {
    const { topic, proParticipant, conParticipant, resolvedProName, resolvedConName } = selection;
    proDebater = createDebaterDisplay(proParticipant, resolvedProName);
    conDebater = createDebaterDisplay(conParticipant, resolvedConName);

    document.getElementById("debate-motion").textContent = "“" + topic + "”";
    document.getElementById("proAvatar").textContent = resolvedProName[0];
    document.getElementById("proName").textContent = resolvedProName;
    document.getElementById("proModel").textContent = proParticipant.modelLabel;
    document.getElementById("proPersonalityLabel").textContent = proParticipant.type === "DEBATER_HUMAN" ? "" : personalityLabel(sel.proPersonality) + " · PRO";
    document.getElementById("conAvatar").textContent = resolvedConName[0];
    document.getElementById("conName").textContent = resolvedConName;
    document.getElementById("conModel").textContent = conParticipant.modelLabel;
    document.getElementById("conPersonalityLabel").textContent = conParticipant.type === "DEBATER_HUMAN" ? "" : "CON · " + personalityLabel(sel.conPersonality);
    roundCount = 0;
    document.getElementById("round-badge").textContent = "ROUND 1 OF " + sel.rounds;
    document.getElementById("stage-status").textContent = "CONVENING…";

    document.getElementById("setup-screen").hidden = true;
    document.getElementById("debate-screen").hidden = false;
    window.scrollTo(0, 0);

    const output = document.getElementById("debate-output");
    output.innerHTML = '<div id="debate-not-started">Please wait… the debate will begin shortly.</div>';
}

// Own the request and cleanup.
async function streamDebate(run, request) {
    let reader;
    try {
        const response = await fetch("/start", {
            method: "POST",
            headers: { "Content-Type": "application/json", "X-Debate-Id": run.id },
            signal: run.abort.signal,
            body: JSON.stringify(request)
        });

        if (activeRun !== run) return;
        if (!response.ok) {
            const message = await readStartError(response);
            if (activeRun !== run) return;
            resetSetup();
            alert(message);
            return;
        }
        reader = response.body.getReader();
        await readDebateStream(run, reader);
    } catch (error) {
        if (activeRun === run) {
            resetSetup();
            alert(run.failureMessage || "The debate could not finish. Please try again.");
        }
    } finally {
        if (reader) {
            try { await reader.cancel(); } catch (_) { }
            reader.releaseLock();
        }
    }
}

// Read a safe startup message.
async function readStartError(response) {
    if (response.status === 400) {
        try {
            const error = await response.json();
            if (typeof error.message === "string" && error.message.trim()) return error.message;
        } catch (_) { }
    }
    return response.status === 429
        ? "The demo is busy. Please try again shortly."
        : "Unable to start the debate. Please try again.";
}

// Read complete streamed events.
async function readDebateStream(run, reader) {
    const decoder = new TextDecoder();
    let buffer = "";

    while (true) {
        const { value, done } = await reader.read();
        if (activeRun !== run) return;
        if (done) {
            if (!run.verdictReceived) throw new Error("The debate ended before a verdict. Please try again.");
            if (isProcessing) { onQueueDone = appendBackButton; } else { appendBackButton(); }
            break;
        }
        buffer += decoder.decode(value, { stream: true });
        const events = buffer.split("\n\n");
        buffer = events.pop();
        for (const rawEvent of events) {
            handleDebateEvent(run, rawEvent);
        }
    }
}

// Route one event to the UI.
function handleDebateEvent(run, rawEvent) {
    const lines = rawEvent.split("\n");
    let eventName = "message", data = "";
    for (const line of lines) {
        if (line.startsWith("event:")) eventName = line.replace("event:", "").trim();
        if (line.startsWith("data:")) data += line.replace("data:", "").trim();
    }
    if (!data) return;
    const placeholder = document.getElementById("debate-not-started");
    if (placeholder) placeholder.style.display = "none";
    const payload = JSON.parse(data);

    if (eventName === SseEvent.ERROR) {
        run.failureMessage = payload.text;
        throw new Error("Debate failed.");
    }
    if (eventName === SseEvent.DEBATER_HUMAN) {
        if (isProcessing) onQueueDone = () => showHumanInputPanel(payload.id, payload.text);
        else showHumanInputPanel(payload.id, payload.text);
    } else {
        if (eventName === SseEvent.VERDICT) run.verdictReceived = true;
        enqueue(eventName, payload);
    }
}

// ---- Speech + Queue ----
const synth = window.speechSynthesis;
const eventQueue = [];
let isProcessing = false;
let onQueueDone = null;
let voices = [];

function loadVoices() { voices = synth.getVoices(); }
loadVoices();
synth.onvoiceschanged = loadVoices;

function setSpeaking(eventName, id) {
    document.getElementById("proCard").classList.toggle("speaking", !!id && id === proDebater?.id);
    document.getElementById("conCard").classList.toggle("speaking", !!id && id === conDebater?.id);
    const status = document.getElementById("stage-status");
    if (!eventName) { status.textContent = ""; return; }
    if (eventName === SseEvent.MODERATOR) status.textContent = "MODERATOR SPEAKING";
    else if (id === proDebater?.id) { status.textContent = "PRO HAS THE FLOOR"; roundCount++; document.getElementById("round-badge").textContent = "ROUND " + Math.min(roundCount, sel.rounds) + " OF " + sel.rounds; }
    else if (id === conDebater?.id) status.textContent = "CON HAS THE FLOOR";
    else if (eventName === SseEvent.VERDICT) status.textContent = "FLOOR CLOSED";
}

function stripMarkdown(text) {
    return text.replace(/\*\*(.*?)\*\*/g, "$1").replace(/\*(.*?)\*/g, "$1").trim();
}

function pickVoice(eventName, id) {
    if (eventName === SseEvent.MODERATOR) return voices.find(v => v.name === "Daniel") || voices[0];
    const gender = byId(id)?.gender;
    if (gender === "female") return voices.find(v => v.name === "Samantha") || voices.find(v => v.name === "Karen") || voices[0];
    if (gender === "male") return voices.find(v => v.lang === "en-IN") || voices.find(v => v.name === "Daniel") || voices[0];
    return voices[0];
}

function pickRate(eventName, id) {
    if (eventName === SseEvent.MODERATOR) return { pitch: 1.0, rate: 0.92 };
    const gender = byId(id)?.gender;
    if (gender === "female") return { pitch: 1.1, rate: 1.05 };
    return { pitch: 0.9, rate: 1.0 };
}

async function speak(text, eventName, id, textEl, run) {
    const clean = stripMarkdown(text);
    if (!voices.length) {
        if (textEl) textEl.textContent = clean;
        return;
    }
    const voice = pickVoice(eventName, id);
    const { pitch, rate } = pickRate(eventName, id);
    const sentences = clean.match(/[^.!?]+[.!?]*/g) || [clean];
    let shown = "";
    for (const sentence of sentences) {
        if (activeRun !== run) return;
        await new Promise(resolve => {
            let timer;
            let finished = false;
            const done = () => {
                finished = true;
                clearTimeout(timer);
                if (finishSpeech === done) finishSpeech = null;
                resolve();
            };
            finishSpeech = done;
            const utt = new SpeechSynthesisUtterance(sentence.trim());
            utt.voice = voice;
            utt.pitch = pitch;
            utt.rate = rate;
            if (textEl) {
                utt.onboundary = (e) => {
                    if (activeRun === run && e.name === "word") {
                        textEl.textContent = shown + sentence.slice(0, e.charIndex + e.charLength);
                        window.scrollTo(0, document.documentElement.scrollHeight);
                    }
                };
            }
            const complete = () => {
                if (finished) return;
                if (activeRun === run) {
                    shown += sentence;
                    if (textEl) textEl.textContent = shown;
                }
                done();
            };
            utt.onend = complete;
            utt.onerror = complete;
            // Some browsers omit speech callbacks; never leave the event queue stuck.
            timer = setTimeout(() => { synth.cancel(); complete(); }, 60000);
            synth.speak(utt);
        });
    }
}

// payload is { id, text } for MODERATOR/DEBATER_AI/DEBATER_HUMAN, or DebateVerdict for VERDICT
function enqueue(eventName, payload) {
    eventQueue.push({ eventName, payload });
    if (!isProcessing) processQueue();
}

async function processQueue() {
    const run = activeRun;
    isProcessing = true;
    while (activeRun === run && eventQueue.length > 0) {
        const { eventName, payload } = eventQueue.shift();
        if (eventName === SseEvent.VERDICT) {
            setSpeaking(SseEvent.VERDICT, null);
            appendToOutput(SseEvent.VERDICT, payload);
        } else {
            const { id, text } = payload;
            setSpeaking(eventName, id);
            const textEl = appendToOutput(eventName, payload);
            const gender = byId(id)?.gender;
            if (gender === "human") {
                if (textEl) textEl.textContent = stripMarkdown(text);
            } else {
                await speak(text, eventName, id, textEl, run);
            }
            await new Promise(resolve => setTimeout(resolve, TURN_BREAK_MS));
        }
    }
    if (activeRun !== run) return;
    isProcessing = false;
    setSpeaking(null, null);
    if (onQueueDone) { onQueueDone(); onQueueDone = null; }
}

function appendToOutput(eventName, payload) {
    const output = document.getElementById("debate-output");
    const entry = document.createElement("div");

    if (eventName === SseEvent.VERDICT) {
        const v = payload;
        const winnerName = v.winner === "PRO" ? proDebater.name : v.winner === "CON" ? conDebater.name : v.winner;
        entry.className = "entry verdict";
        function addElement(parent, className, text) {
            const element = document.createElement("div");
            element.className = className;
            if (text !== undefined) element.textContent = text;
            parent.appendChild(element);
            return element;
        }
        addElement(entry, "verdict-eyebrow", "THE VERDICT");
        addElement(entry, "verdict-rule");
        addElement(entry, "verdict-winner", winnerName);
        const grid = addElement(entry, "score-grid");
        const heading = addElement(grid, "score-head");
        addElement(heading, "", "CATEGORY");
        addElement(heading, "h-pro", proDebater.label);
        addElement(heading, "h-con", conDebater.label);
        Object.keys(v.proDebaterCategoryAverages).forEach(category => {
            const row = addElement(grid, "score-row");
            addElement(row, "", category);
            [v.proDebaterCategoryAverages[category], v.conDebaterCategoryAverages[category]]
                .forEach((score, index) => {
                    const cell = addElement(row, "bar-cell");
                    const bar = addElement(cell, "bar " + (index === 0 ? "pro" : "con"));
                    addElement(bar, "").style.width = (score * 10).toFixed(0) + "%";
                    const number = document.createElement("span");
                    number.className = "bar-num";
                    number.textContent = score.toFixed(1);
                    cell.appendChild(number);
                });
        });
        const total = addElement(grid, "score-total");
        addElement(total, "", "Total");
        addElement(total, "tot pro", v.proDebaterTotal.toFixed(0));
        addElement(total, "tot con", v.conDebaterTotal.toFixed(0));
        output.appendChild(entry);
        entry.scrollIntoView({ behavior: "smooth", block: "center" });
        return null;
    }

    const { id, text } = payload;
    const cssClass = eventName === SseEvent.MODERATOR ? "moderator"
        : id === proDebater.id ? "proDebater" : "conDebater";
    entry.className = "entry " + cssClass;

    const who = document.createElement("div");
    who.className = "who";
    if (eventName === SseEvent.MODERATOR) {
        who.textContent = "THE MODERATOR";
    } else {
        const displayName = cssClass === "proDebater" ? proDebater.name : conDebater.name;
        who.textContent = (cssClass === "proDebater" ? displayName + " — FOR" : displayName + " — AGAINST").toUpperCase();
    }
    const textEl = document.createElement("div");
    textEl.className = "text";
    entry.appendChild(who);
    entry.appendChild(textEl);
    output.appendChild(entry);
    return textEl;
}

async function showHumanInputPanel(speakerId, turnId) {
    const run = activeRun;
    if (!run) return;
    const panel = document.getElementById("human-input-panel");
    panel.dataset.speakerId = speakerId;
    panel.dataset.turnId = turnId;
    const submitButton = document.getElementById("human-submit-btn");
    submitButton.disabled = true;
    const displayName = speakerId === proDebater.id ? proDebater.name : conDebater.name;
    document.getElementById("human-input-label").textContent = displayName.toUpperCase() + " — YOUR TURN";
    document.getElementById("human-input-text").value = "";
    panel.classList.add("visible");
    document.getElementById("human-input-text").focus();
    window.scrollTo(0, document.documentElement.scrollHeight);
    try {
        const response = await fetch("/human-ready", {
            method: "POST",
            headers: { "X-Debate-Id": run.id, "X-Turn-Id": turnId },
            signal: run.abort.signal
        });
        if (activeRun !== run || panel.dataset.turnId !== turnId) return;
        if (!response.ok) throw new Error("Human turn readiness failed.");
        submitButton.disabled = false;
    } catch (error) {
        if (activeRun === run && panel.dataset.turnId === turnId) {
            resetSetup();
            alert("Unable to start your turn. Please try again.");
        }
    }
}

function hideHumanInputPanel() {
    document.getElementById("human-input-panel").classList.remove("visible");
}

document.getElementById("human-submit-btn").addEventListener("click", async function () {
    const run = activeRun;
    const input = document.getElementById("human-input-text");
    const text = input.value.trim();
    if (!text || !run || this.disabled) return;
    const speakerId = document.getElementById("human-input-panel").dataset.speakerId;
    this.disabled = true;
    hideHumanInputPanel();
    // Queue the local turn before the server can deliver the next speaker.
    enqueue(SseEvent.DEBATER_HUMAN, { id: speakerId, text });
    try {
        const response = await fetch("/human-input", {
            method: "POST",
            headers: { "Content-Type": "text/plain", "X-Debate-Id": run.id },
            signal: run.abort.signal,
            body: text
        });
        if (!response.ok) throw new Error("Argument was not accepted.");
    } catch (error) {
        if (activeRun === run) {
            resetSetup();
            document.getElementById("human-input-text").value = text;
            alert("Your argument could not be submitted. Please start a new debate.");
        }
    } finally {
        if (activeRun === run) this.disabled = false;
    }
});

document.getElementById("human-input-text").addEventListener("keydown", function (e) {
    if (e.key === "Enter" && !e.shiftKey) {
        e.preventDefault();
        document.getElementById("human-submit-btn").click();
    }
});

// ---- Voice Recording ----
let mediaRecorder = null;

document.getElementById("human-record-btn").addEventListener("click", async function () {
    const btn = this;
    const run = activeRun;
    const speakerId = document.getElementById("human-input-panel").dataset.speakerId;
    if (!run || btn.disabled) return;
    if (mediaRecorder && mediaRecorder.state === "recording") { mediaRecorder.stop(); return; }
    btn.disabled = true;
    let stream;
    try {
        stream = await navigator.mediaDevices.getUserMedia({ audio: true });
        if (activeRun !== run) { stream.getTracks().forEach(track => track.stop()); return; }
        const recorder = new MediaRecorder(stream);
        mediaRecorder = recorder;
        const chunks = [];
        recorder.ondataavailable = event => { if (event.data.size > 0) chunks.push(event.data); };
        recorder.onstop = async () => {
            stream.getTracks().forEach(track => track.stop());
            if (activeRun !== run) return;
            btn.classList.remove("recording");
            btn.textContent = "⏳ Transcribing…";
            btn.disabled = true;
            try {
                const formData = new FormData();
                formData.append("audio", new Blob(chunks, { type: recorder.mimeType }), "audio.webm");
                const response = await fetch("/transcribe", {
                    method: "POST", body: formData, signal: run.abort.signal
                });
                if (!response.ok) throw new Error("Transcription failed.");
                const text = await response.text();
                const panel = document.getElementById("human-input-panel");
                if (activeRun === run && panel.dataset.speakerId === speakerId && panel.classList.contains("visible")) {
                    document.getElementById("human-input-text").value = text;
                }
            } catch (error) {
                if (activeRun === run) alert("Unable to transcribe the recording. Please type your argument or try again.");
            } finally {
                if (activeRun === run) {
                    btn.textContent = "🎙 Record";
                    btn.disabled = false;
                }
            }
        };
        recorder.start();
        btn.textContent = "⏹ Stop";
        btn.classList.add("recording");
    } catch (error) {
        if (stream) stream.getTracks().forEach(track => track.stop());
        if (activeRun === run) alert("Unable to record. Check microphone permission or type your argument.");
    } finally {
        if (activeRun === run) btn.disabled = false;
    }
});

function appendBackButton() {
    const output = document.getElementById("debate-output");
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "back-btn";
    btn.textContent = "← Convene a New Debate";
    btn.addEventListener("click", function () {
        resetSetup();
    });
    output.appendChild(btn);
}

function resetSetup() {
    const run = activeRun;
    activeRun = null;
    document.getElementById("start-btn").disabled = false;
    if (run) {
        run.abort.abort();
        fetch("/cancel-debate", { method: "POST", headers: { "X-Debate-Id": run.id } }).catch(() => {});
    }
    if (mediaRecorder) {
        mediaRecorder.onstop = null;
        if (mediaRecorder.state === "recording") mediaRecorder.stop();
        mediaRecorder.stream.getTracks().forEach(track => track.stop());
        mediaRecorder = null;
    }
    if (finishSpeech) finishSpeech();
    synth.cancel();
    const recordButton = document.getElementById("human-record-btn");
    recordButton.disabled = false;
    recordButton.textContent = "🎙 Record";
    recordButton.classList.remove("recording");
    document.getElementById("human-submit-btn").disabled = false;
    eventQueue.length = 0;
    isProcessing = false;
    onQueueDone = null;
    proDebater = null;
    conDebater = null;
    roundCount = 0;
    hideHumanInputPanel();

    document.getElementById("topic").value = "";
    document.getElementById("pro-debater-name").value = "";
    document.getElementById("con-debater-name").value = "";
    applyDefaultSelections();
    renderTiles();
    renderChips("pro-personality-options", "proPersonality");
    renderChips("con-personality-options", "conPersonality");
    renderChips("moderator-personality-options", "moderatorPersonality");
    renderRounds();
    renderSelects();

    document.getElementById("debate-output").innerHTML = '<div id="debate-not-started">Please wait… the debate will begin shortly.</div>';
    document.getElementById("debate-screen").hidden = true;
    document.getElementById("setup-screen").hidden = false;
    window.scrollTo(0, 0);
}
