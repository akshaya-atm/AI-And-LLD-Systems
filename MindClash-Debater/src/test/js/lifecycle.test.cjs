const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function deferred() {
    let resolve, reject;
    const promise = new Promise((yes, no) => { resolve = yes; reject = no; });
    return { promise, resolve, reject };
}
function harness(fetchStart, fetchReady = () => Promise.resolve({ok:true})) {
    const elements = new Map(), alerts = [], cancellations = [];
    function element(id) {
        if (!elements.has(id)) {
            const classes = new Set();
            elements.set(id, {
                value: '', dataset: {}, disabled: false, hidden: false, textContent: '', style: {}, children: [],
                classList: { add: x => classes.add(x), remove: x => classes.delete(x),
                    contains: x => classes.has(x), toggle() {} },
                addEventListener(type, callback) { this[type] = callback; },
                appendChild(child) { this.children.push(child); },
                focus() { this.focused = true; }, reportValidity() {},
                setCustomValidity(message) { this.validationMessage = message; }, scrollIntoView() {}
            });
        }
        return elements.get(id);
    }
    let serial = 0;
    const context = vm.createContext({
        document: { getElementById: element, createElement: () => element('element' + serial++), documentElement: {} },
        window: { scrollTo() {}, speechSynthesis: { getVoices: () => [], cancel() {} } },
        navigator: { mediaDevices: {} },
        crypto: { randomUUID: () => 'debate-' + serial++ },
        AbortController, TextDecoder, setTimeout, clearTimeout, Blob, FormData,
        alert: x => alerts.push(x), console,
        fetch: (url, options) => {
            if (url === '/start') return fetchStart(options);
            if (url === '/human-ready') return fetchReady(options);
            if (url === '/cancel-debate') cancellations.push(options.headers['X-Debate-Id']);
            return Promise.resolve({ ok: true, text: async () => 'words' });
        },
        initializeSetup() {}, applyDefaultSelections() {}, renderTiles() {}, renderChips() {}, renderRounds() {}, renderSelects() {}
    });
    const root = path.join(__dirname, '../../main/resources/static');
    vm.runInContext(fs.readFileSync(path.join(root, 'state.js'), 'utf8'), context);
    vm.runInContext(`participants = [{id:'ai-debater-1',name:'Alice',modelLabel:'Model',gender:'female'},
        {id:'ai-debater-2',name:'Bob',modelLabel:'Model',gender:'male'}];
        sel.proDebater='ai-debater-1'; sel.conDebater='ai-debater-2';`, context);
    vm.runInContext(fs.readFileSync(path.join(root, 'app.js'), 'utf8'), context);
    const start = () => { element('topic').value = 'Demo'; return element('start-btn').click(); };
    return { context, element, start, alerts, cancellations };
}

test('startup network failure restores a usable setup', async () => {
    const h = harness(() => Promise.reject(new Error('offline')));
    await h.start();
    assert.equal(h.element('setup-screen').hidden, false);
    assert.equal(h.element('debate-screen').hidden, true);
    assert.equal(h.alerts.length, 1);
    assert.equal(h.element('start-btn').disabled, false);
});

test('a selected human must enter a name before the request is sent', async () => {
    let requests = 0;
    const h = harness(async () => {
        requests++;
        throw new Error('request should not be sent');
    });
    vm.runInContext(`participants.push({id:'human-debater-pro',type:'DEBATER_HUMAN',
        name:'Live Debater',modelLabel:'Human participant',gender:'human'});
        sel.proDebater='human-debater-pro';`, h.context);
    await h.start();
    assert.equal(requests, 0);
    assert.equal(h.element('pro-debater-name').focused, true);
    assert.equal(h.element('pro-debater-name').validationMessage,
        "Please enter the PRO debater's name.");
});

test('stop works before response headers and stale failure cannot reset the next debate', async () => {
    const first = deferred(), second = deferred();
    let count = 0, signal;
    const h = harness(options => { signal = options.signal; return count++ ? second.promise : first.promise; });
    const oldStart = h.start();
    const oldSignal = signal;
    assert.equal(h.element('start-btn').disabled, true);
    h.element('stop-debate-btn').click();
    assert.equal(oldSignal.aborted, true);
    assert.equal(h.element('start-btn').disabled, false);
    const newStart = h.start();
    first.reject(new Error('old failure'));
    await oldStart;
    assert.equal(h.element('debate-screen').hidden, false);
    assert.equal(h.alerts.length, 0);
    assert.equal(h.element('start-btn').disabled, true);
    h.element('stop-debate-btn').click();
    second.reject(new Error('cancelled'));
    await newStart;
});

test('stream ending without a verdict reports failure instead of successful completion', async () => {
    const h = harness(async () => ({ ok: true, body: { getReader: () => ({
        read: async () => ({done:true}), cancel: async () => {}, releaseLock() {}
    }) } }));
    await h.start();
    assert.equal(h.alerts.length, 1);
    assert.equal(h.element('start-btn').disabled, false);
    assert.equal(h.element('setup-screen').hidden, false);
});

test('ending a debate stops microphone tracks and prevents transcription', async () => {
    const pending = deferred();
    const h = harness(() => pending.promise);
    const running = h.start();
    let stopped = 0;
    const stream = { getTracks: () => [{stop: () => stopped++}] };
    h.context.navigator.mediaDevices.getUserMedia = async () => stream;
    h.context.MediaRecorder = class {
        constructor(stream) { this.stream = stream; this.state = 'inactive'; }
        start() { this.state = 'recording'; }
        stop() { this.state = 'inactive'; if (this.onstop) this.onstop(); }
    };
    await h.element('human-record-btn').click.call(h.element('human-record-btn'));
    h.element('stop-debate-btn').click();
    assert.equal(stopped, 1);
    assert.equal(h.element('human-record-btn').disabled, false);
    assert.equal(h.element('human-record-btn').textContent, '🎙 Record');
    pending.reject(new Error('cancelled'));
    await running;
});

test('late microphone permission after stopping immediately releases the microphone', async () => {
    const pending = deferred(), permission = deferred();
    const h = harness(() => pending.promise);
    const running = h.start();
    h.context.navigator.mediaDevices.getUserMedia = () => permission.promise;
    const recording = h.element('human-record-btn').click.call(h.element('human-record-btn'));
    h.element('stop-debate-btn').click();
    let stopped = 0;
    permission.resolve({getTracks: () => [{stop: () => stopped++}]});
    await recording;
    assert.equal(stopped, 1);
    pending.reject(new Error('cancelled'));
    await running;
});

test('a complete verdict stream renders successfully and offers another debate', async () => {
    let sent = false;
    const verdict = {winner:'PRO',proDebaterTotal:8,conDebaterTotal:5,
        proDebaterCategoryAverages:{Logic:8},conDebaterCategoryAverages:{Logic:5}};
    const h = harness(async () => ({ok:true,body:{getReader:()=>({
        read:async()=> sent ? {done:true} : (sent=true, {done:false,
            value:Buffer.from('event:VERDICT\ndata:'+JSON.stringify(verdict)+'\n\n')}),
        cancel:async()=>{},releaseLock(){}
    })}}));
    await h.start();
    assert.equal(h.alerts.length,0);
    assert.equal(h.element('debate-output').children[0].className,'entry verdict');
    assert.equal(h.element('debate-output').children[1].textContent,'← Convene a New Debate');
});

test('speech callbacks from a cancelled debate do not resume old sentences', async () => {
    const first = deferred(), second = deferred();
    let count=0;
    const h = harness(() => count++ ? second.promise : first.promise);
    const utterances=[];
    h.context.window.speechSynthesis.getVoices=()=>[{name:'Samantha'}];
    h.context.window.speechSynthesis.speak=utterance=>utterances.push(utterance);
    h.context.SpeechSynthesisUtterance=class {constructor(text){this.text=text;}};
    h.context.loadVoices();
    const oldStart=h.start();
    h.context.enqueue('DEBATER_AI',{id:'ai-debater-1',text:'Old first. Old second.'});
    assert.equal(utterances.length,1);
    h.element('stop-debate-btn').click();
    const newStart=h.start();
    h.context.enqueue('DEBATER_AI',{id:'ai-debater-1',text:'New debate.'});
    assert.equal(utterances.length,2);
    utterances[0].onend();
    await new Promise(resolve=>setImmediate(resolve));
    assert.equal(utterances.length,2);
    h.element('stop-debate-btn').click();
    first.reject(new Error('cancelled')); second.reject(new Error('cancelled'));
    await Promise.all([oldStart,newStart]);
});

test('business failure from the server is shown without rendering a verdict', async () => {
    let sent=false;
    const h=harness(async()=>({ok:true,body:{getReader:()=>({
        read:async()=>sent ? {done:true} : (sent=true,{done:false,
            value:Buffer.from('event:ERROR\ndata:{"id":"","text":"Unable to score this debate. Please try again."}\n\n')}),
        cancel:async()=>{},releaseLock(){}
    })}}));
    await h.start();
    assert.deepEqual(h.alerts,['Unable to score this debate. Please try again.']);
    assert.equal(h.element('setup-screen').hidden,false);
});


test('startup sends human names and selected IDs in the request', async () => {
    const pending = deferred();
    let options;
    const h = harness(value => { options = value; return pending.promise; });
    vm.runInContext(`participants.push({id:'human-debater-pro',type:'DEBATER_HUMAN',
        name:'Live Debater',modelLabel:'Human participant',gender:'human'});
        sel.proDebater='human-debater-pro'; sel.proPersonality='calm';
        sel.conPersonality='bold'; sel.moderator='moderator-2';
        sel.moderatorPersonality='neutral'; sel.judgeOne='judge-1';
        sel.judgeTwo='judge-2'; sel.judgeThree='judge-3'; sel.rounds=2;`, h.context);
    h.element('pro-debater-name').value = '  Akshaya  ';
    const running = h.start();
    assert.deepEqual(JSON.parse(options.body), {
        topic:'Demo', proDebaterId:'human-debater-pro', proDebaterName:'Akshaya',
        proPersonality:'calm', conDebaterId:'ai-debater-2', conDebaterName:null,
        conPersonality:'bold', moderatorId:'moderator-2', moderatorPersonality:'neutral',
        judgeIds:['judge-1','judge-2','judge-3'], numberOfRounds:2
    });
    assert.equal(h.element('proName').textContent, 'Akshaya');
    assert.equal(options.signal.aborted, false);
    h.element('stop-debate-btn').click();
    assert.equal(h.cancellations[0], options.headers['X-Debate-Id']);
    pending.reject(new Error('cancelled'));
    await running;
});

test('stream reading preserves events split across chunks', async () => {
    const chunks = [
        'event:DEBATER_HU',
        'MAN\ndata:{"id":"human-debater-pro","text":"turn-1"}\n\nevent:VER',
        'DICT\ndata:{"winner":"Tie","proDebaterTotal":5,"conDebaterTotal":5,',
        '"proDebaterCategoryAverages":{},"conDebaterCategoryAverages":{}}\n\n'
    ];
    const h = harness(async () => ({ok:true,body:{getReader:()=>({
        read:async()=>chunks.length ? {done:false,value:Buffer.from(chunks.shift())} : {done:true},
        cancel:async()=>{},releaseLock(){}
    })}}));
    await h.start();
    assert.equal(h.alerts.length, 0);
    assert.equal(h.element('human-input-panel').dataset.speakerId, 'human-debater-pro');
    assert.equal(h.element('debate-output').children[0].className, 'entry verdict');
    assert.equal(h.element('debate-output').children[1].textContent, '← Convene a New Debate');
});


test('backend validation message is displayed and setup is restored', async () => {
    const h = harness(async () => ({ok:false,status:400,
        json:async()=>({message:'The selected participant is unavailable.'})}));
    await h.start();
    assert.deepEqual(h.alerts, ['The selected participant is unavailable.']);
    assert.equal(h.element('setup-screen').hidden, false);
    assert.equal(h.element('start-btn').disabled, false);
});

test('invalid error JSON uses the generic startup message', async () => {
    const h = harness(async () => ({ok:false,status:400,
        json:async()=>{throw new Error('invalid JSON');}}));
    await h.start();
    assert.deepEqual(h.alerts, ['Unable to start the debate. Please try again.']);
});

test('late validation error cannot reset a newer debate', async () => {
    const errorBody = deferred(), next = deferred(), reading = deferred();
    let count = 0;
    const h = harness(() => count++ ? next.promise : Promise.resolve({ok:false,status:400,
        json:()=>{reading.resolve(); return errorBody.promise;}}));
    const oldStart = h.start();
    await reading.promise;
    h.element('stop-debate-btn').click();
    const newStart = h.start();
    errorBody.resolve({message:'Old error'});
    await oldStart;
    assert.deepEqual(h.alerts, []);
    assert.equal(h.element('debate-screen').hidden, false);
    assert.equal(h.element('start-btn').disabled, true);
    h.element('stop-debate-btn').click();
    next.reject(new Error('cancelled'));
    await newStart;
});


test('readiness is sent only after queued playback and enables submission after acknowledgement', async () => {
    const pending = deferred(), acknowledgement = deferred();
    let readyOptions;
    const h = harness(() => pending.promise, options => {readyOptions=options; return acknowledgement.promise;});
    const running = h.start();
    vm.runInContext(`isProcessing = true;
        handleDebateEvent(activeRun, 'event:DEBATER_HUMAN\\ndata:{"id":"human-debater-pro","text":"turn-1"}');`, h.context);
    assert.equal(readyOptions, undefined);
    const shown = vm.runInContext('isProcessing = false; onQueueDone();', h.context);
    assert.equal(h.element('human-input-panel').classList.contains('visible'), true);
    assert.equal(readyOptions.headers['X-Turn-Id'], 'turn-1');
    assert.equal(h.element('human-submit-btn').disabled, true);
    acknowledgement.resolve({ok:true});
    await shown;
    assert.equal(h.element('human-submit-btn').disabled, false);
    h.element('stop-debate-btn').click();
    pending.reject(new Error('cancelled'));
    await running;
});

test('readiness failure restores setup', async () => {
    const pending = deferred();
    const h = harness(() => pending.promise, async()=>({ok:false}));
    const running = h.start();
    await h.context.showHumanInputPanel('human-debater-pro','turn-1');
    assert.deepEqual(h.alerts, ['Unable to start your turn. Please try again.']);
    assert.equal(h.element('setup-screen').hidden, false);
    pending.reject(new Error('cancelled'));
    await running;
});


test('late readiness acknowledgement cannot affect the next debate', async () => {
    const first=deferred(), second=deferred(), ready=deferred();
    let count=0;
    const h=harness(()=>count++ ? second.promise : first.promise, ()=>ready.promise);
    const oldStart=h.start();
    const shown=h.context.showHumanInputPanel('human-debater-pro','old-turn');
    h.element('stop-debate-btn').click();
    const newStart=h.start();
    ready.resolve({ok:false});
    await shown;
    assert.deepEqual(h.alerts, []);
    assert.equal(h.element('debate-screen').hidden, false);
    h.element('stop-debate-btn').click();
    first.reject(new Error('cancelled')); second.reject(new Error('cancelled'));
    await Promise.all([oldStart,newStart]);
});
