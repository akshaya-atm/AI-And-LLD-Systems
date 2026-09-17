// Shared application state and values supplied by the backend.
let participants = [];
let personalities = [];
let personalityDefaults = null;
let roundSettings = null;
let defaultSelections = null;

const selection = {
    proDebater: null, conDebater: null, moderator: null,
    judgeOne: null, judgeTwo: null, judgeThree: null,
    proPersonality: null, conPersonality: null,
    moderatorPersonality: null, rounds: null
};
const sel = selection;

let proDebater = null;
let conDebater = null;
let roundCount = 0;

const SseEvent = {
    MODERATOR: "MODERATOR",
    DEBATER_AI: "DEBATER_AI",
    DEBATER_HUMAN: "DEBATER_HUMAN",
    ERROR: "ERROR",
    VERDICT: "VERDICT"
};
const TURN_BREAK_MS = 800;

function byId(id) { return participants.find(participant => participant.id === id); }
function byType(type) { return participants.filter(participant => participant.type === type); }
function personalityLabel(value) {
    return personalities.find(personality => personality.value === value)?.label || value;
}
