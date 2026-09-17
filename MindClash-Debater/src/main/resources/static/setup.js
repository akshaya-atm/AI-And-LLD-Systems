// Setup form: load backend options, render controls, and restore defaults.
function renderTiles() {
    const debateSides = [
        { name: "PRO", gridId: "pro-debater-grid", ownKey: "proDebater", otherKey: "conDebater", nameSectionId: "pro-debater-name-section", personalitySectionId: "pro-personality-section", style: "for-motion" },
        { name: "CON", gridId: "con-debater-grid", ownKey: "conDebater", otherKey: "proDebater", nameSectionId: "con-debater-name-section", personalitySectionId: "con-personality-section", style: "against-motion" }
    ];

    debateSides.forEach(side => {
        const grid = document.getElementById(side.gridId);
        grid.className = "debater-grid " + side.style;
        grid.innerHTML = "";
        const ownId = selection[side.ownKey];
        const otherId = selection[side.otherKey];
        const humanDebater = byType("DEBATER_HUMAN").find(participant => participant.side === side.name);

        [humanDebater].concat(byType("DEBATER_AI")).forEach(participant => {
            const card = document.createElement("button");
            card.type = "button";
            card.className = "debater-card" + (participant.id === ownId ? " selected" : "") + (participant.id === otherId ? " taken" : "");
            card.innerHTML = '<span class="avatar">' + participant.name[0] + '</span><span class="debater-info"><span class="debater-name">' + participant.name + '</span><span class="model-name">' + participant.modelLabel + "</span></span>";
            card.addEventListener("click", () => {
                if (participant.id === otherId) return;
                selection[side.ownKey] = participant.id;
                renderTiles();
            });
            grid.appendChild(card);
        });

        const isHuman = byId(ownId).type === "DEBATER_HUMAN";
        document.getElementById(side.nameSectionId).hidden = !isHuman;
        document.getElementById(side.personalitySectionId).hidden = isHuman;
    });
}

function renderChips(elementId, key) {
    const container = document.getElementById(elementId);
    container.innerHTML = "";
    personalities.forEach(({ value, label }) => {
        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = "chip" + (value === selection[key] ? " selected" : "");
        chip.textContent = label;
        chip.addEventListener("click", () => { selection[key] = value; renderChips(elementId, key); });
        container.appendChild(chip);
    });
}

function renderRounds() { document.getElementById("rounds-value").textContent = selection.rounds; }

function renderSelects() {
    const moderatorSelect = document.getElementById("moderator-select");
    moderatorSelect.innerHTML = byType("MODERATOR").map(participant => `<option value="${participant.id}">${participant.modelLabel}</option>`).join("");
    moderatorSelect.value = selection.moderator;
    moderatorSelect.onchange = () => { selection.moderator = moderatorSelect.value; };

    ["judgeOne", "judgeTwo", "judgeThree"].forEach((key, index) => {
        const judgeSelect = document.getElementById("judge-" + (index + 1) + "-select");
        judgeSelect.innerHTML = byType("JUDGE").map(participant => `<option value="${participant.id}">${participant.name} · ${participant.modelLabel}</option>`).join("");
        judgeSelect.value = selection[key];
        judgeSelect.onchange = () => { selection[key] = judgeSelect.value; };
    });
}

function applyDefaultSelections() {
    selection.proDebater = defaultSelections.proDebater;
    selection.conDebater = defaultSelections.conDebater;
    selection.moderator = defaultSelections.moderator;
    [selection.judgeOne, selection.judgeTwo, selection.judgeThree] = defaultSelections.judges;
    selection.proPersonality = personalityDefaults.pro;
    selection.conPersonality = personalityDefaults.con;
    selection.moderatorPersonality = personalityDefaults.moderator;
    selection.rounds = roundSettings.defaultRounds;
}

function renderSetup() {
    renderTiles();
    renderChips("pro-personality-options", "proPersonality");
    renderChips("con-personality-options", "conPersonality");
    renderChips("moderator-personality-options", "moderatorPersonality");
    renderRounds();
    renderSelects();
}

async function loadDebateOptions() {
    const startButton = document.getElementById("start-btn");
    try {
        const response = await fetch("/api/debate-options");
        if (!response.ok) throw new Error("Unable to load debate options.");
        const options = await response.json();
        participants = options.participants;
        personalities = options.personalities;
        roundSettings = options.roundSettings;
        personalityDefaults = options.personalityDefaults;
        defaultSelections = options.defaultSelections;
        applyDefaultSelections();
        renderSetup();
        startButton.disabled = false;
    } catch (error) {
        console.error(error);
        startButton.textContent = "Unable to load debate options";
    }
}

function initializeSetup() {
    loadDebateOptions();
    document.getElementById("rounds-minus").addEventListener("click", () => {
        selection.rounds = Math.max(roundSettings.min, selection.rounds - 1);
        renderRounds();
    });
    document.getElementById("rounds-plus").addEventListener("click", () => {
        selection.rounds = Math.min(roundSettings.max, selection.rounds + 1);
        renderRounds();
    });
}
