const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

test('verdict renders names and labels as text without HTML parsing', () => {
    class Element {
        children = [];
        style = {};
        textContent = '';
        appendChild(child) { this.children.push(child); }
        scrollIntoView() {}
        set innerHTML(value) { throw new Error('Verdict must not parse HTML'); }
    }
    const output = new Element();
    const maliciousName = '<img src=x onerror="alert(1)">';
    const source = fs.readFileSync(path.join(__dirname, '../../main/resources/static/app.js'), 'utf8');
    const renderFunction = source.slice(source.indexOf('function appendToOutput('),
        source.indexOf('async function showHumanInputPanel('));
    const context = vm.createContext({
        document: { createElement: () => new Element(), getElementById: () => output },
        SseEvent: { VERDICT: 'VERDICT' },
        proDebater: { id: 'ai-debater-1', name: maliciousName, label: maliciousName },
        conDebater: { id: 'ai-debater-2', name: 'Other', label: '<svg onload="alert(2)">' },
    });
    vm.runInContext(renderFunction, context);
    context.appendToOutput('VERDICT', {
        winner: 'PRO', proDebaterTotal: 8, conDebaterTotal: 5,
        proDebaterCategoryAverages: { Logic: 8 }, conDebaterCategoryAverages: { Logic: 5 }
    });
    const entry = output.children[0];
    assert.equal(entry.children[2].textContent, maliciousName);
    const grid = entry.children[3];
    assert.equal(grid.children[0].children[1].textContent, maliciousName);
    assert.equal(grid.children[0].children[2].textContent, '<svg onload="alert(2)">');
    assert.equal(grid.children[1].children[1].children[0].children[0].style.width, '80%');
    assert.equal(grid.children[2].children[1].textContent, '8');
});
