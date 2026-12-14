const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const source = fs.readFileSync(path.join(__dirname, '../AiInteraction/interview.js'), 'utf8');

function createApp(session, responses, persistent = {}, student = { name: 'Test', techStack: 'Java', skillLevel: 'beginner', email: 'test@example.com' }, speechOptions = {}) {
  const elements = {};
  for (const id of ['question', 'question-label', 'result', 'status', 'nextQuestionBtn', 'answerButton', 'feedBack', 'overallFeedback', 'overallFeedbackPanel', 'overallFeedbackResult', 'voiceSelect', 'previewVoice', 'voiceHint', 'languageSelect', 'interviewLevel', 'studentName', 'studentRole', 'studentSkills']) {
    elements[id] = { textContent: '', value: '', disabled: false, children: [], handlers: {}, addEventListener(event, handler) { this.handlers[event] = handler; }, replaceChildren() { this.children = []; }, appendChild(option) { this.children.push(option); } };
  }
  elements.nextQuestionBtn.textContent = 'Start →';
  const requests = [];
  let recognizer;
  class FakeSpeechRecognition {
    constructor() { recognizer = this; }
    start() {}
    stop() { if (this.onend) this.onend(); }
  }
  const context = {
    document: { getElementById: id => elements[id], createElement: () => ({ value: '', textContent: '' }) },
    localStorage: { getItem: key => key === 'formData' ? JSON.stringify(student) : persistent[key] ?? null, setItem: (key, value) => { persistent[key] = value; } },
    sessionStorage: { getItem: key => session[key] ?? null, setItem: (key, value) => { session[key] = value; } },
    window: { SpeechRecognition: FakeSpeechRecognition, ...speechOptions },
    apiPost: async (url, body) => {
      requests.push({ url, method: 'POST', body });
      const answer = responses.shift();
      if (answer === undefined) throw new Error('Unexpected request');
      return { ok: true, text: async () => answer };
    }
  };
  vm.runInNewContext(source, context);
  return {
    elements, requests, getRecognizer: () => recognizer,
    next: () => elements.nextQuestionBtn.handlers.click(),
    overall: () => elements.overallFeedback.handlers.click(),
    startAnswer: () => elements.answerButton.handlers.click(),
    stopAnswer: () => elements.answerButton.handlers.click(),
    record: text => { elements.answerButton.handlers.click(); recognizer.onresult({ resultIndex: 0, results: [{ 0: { transcript: text }, isFinal: true }] }); elements.answerButton.handlers.click(); }
  };
}

test('retries exact repeats and keeps history after refresh', async () => {
  const session = {}, persistent = {};
  const app = createApp(session, ['What is Java?', 'WHAT is Java!', 'What is inheritance?', 'NEW'], persistent);
  await app.next(); await app.next();
  assert.equal(app.elements.question.textContent, 'What is inheritance?');
  assert.equal(app.requests.length, 4);
  assert.equal(app.requests[1].method, 'POST');
  assert.match(app.requests[1].body.prompt, /What is Java\?/);
  assert.deepEqual(JSON.parse(session.interviewQuestionHistory).questions, ['What is Java?', 'What is inheritance?']);
  const reloaded = createApp(session, ['Explain polymorphism.', 'NEW'], persistent);
  await reloaded.next();
  assert.match(reloaded.requests[0].body.prompt, /What is Java\?/);
  assert.match(reloaded.requests[0].body.prompt, /What is inheritance\?/);
  assert.equal(JSON.parse(session.interviewQuestionHistory).questions.length, 3);
});

test('recognizes a paraphrased question and requests a different concept', async () => {
  const app = createApp({}, ['What is inheritance?', 'How does a class inherit from another?', 'REPEAT', 'Explain polymorphism.', 'NEW']);
  await app.next(); await app.next();
  assert.equal(app.elements.question.textContent, 'Explain polymorphism.');
  assert.match(app.requests[3].body.prompt, /How does a class inherit from another/);
  assert.equal(app.requests.length, 5);
});

test('keeps history in a new tab and separates different students', async () => {
  const persistent = {};
  const first = createApp({}, ['What is Java?'], persistent);
  await first.next();
  const sameStudent = createApp({}, ['Explain inheritance.', 'NEW'], persistent);
  await sameStudent.next();
  assert.match(sameStudent.requests[0].body.prompt, /What is Java\?/);
  const other = createApp({}, ['Explain classes.'], persistent, { name: 'Other', techStack: 'Java', skillLevel: 'beginner', email: 'other@example.com' });
  await other.next();
  assert.doesNotMatch(other.requests[0].body.prompt, /What is Java\?/);
});

test('does not show a duplicate after three attempts', async () => {
  const session = {};
  const app = createApp(session, ['Explain Java?', 'Explain Java!', 'EXPLAIN JAVA', 'Explain Java.']);
  await app.next(); await app.next();
  assert.equal(app.requests.length, 4);
  assert.equal(app.elements.question.textContent, 'Explain Java?');
  assert.match(app.elements.status.textContent, /Could not find a new question/);
  assert.deepEqual(JSON.parse(session.interviewQuestionHistory).questions, ['Explain Java?']);
  assert.equal(app.elements.nextQuestionBtn.disabled, false);
});

test('fails safely when the repetition check returns an unexpected response', async () => {
  const app = createApp({}, ['What is Java?', 'What is inheritance?', 'MAYBE']);
  await app.next(); await app.next();
  assert.equal(app.elements.question.textContent, 'What is Java?');
  assert.match(app.elements.status.textContent, /Could not load a question/);
});

test('does not confuse language names such as C++ and C#', async () => {
  const app = createApp({}, ['Explain C++.', 'Explain C#.', 'NEW']);
  await app.next(); await app.next();
  assert.equal(app.elements.question.textContent, 'Explain C#.');
  assert.equal(app.requests.length, 3);
});

test('does not mix tab history between accounts with the same profile', async () => {
  const session = {}, persistent = {};
  const first = createApp(session, ['What is Java?'], persistent);
  await first.next();
  const other = createApp(session, ['Explain classes.'], persistent, { name: 'Test', techStack: 'Java', skillLevel: 'beginner', email: 'other@example.com' });
  await other.next();
  assert.doesNotMatch(other.requests[0].body.prompt, /What is Java\?/);
});


test('requires an answer before requesting overall feedback', async () => {
  const app = createApp({}, []);
  await app.overall();
  assert.equal(app.requests.length, 0);
  assert.match(app.elements.status.textContent, /Answer at least one question/);
});

test('overall feedback uses all answered questions and keeps the current question visible', async () => {
  const session = {};
  const app = createApp(session, ['What is Java?', 'What is inheritance?', 'NEW', 'Strengths\n- Clear structure\nAreas to improve\n- Explain tradeoffs']);
  await app.next(); app.record('Java runs on the JVM.');
  await app.next(); app.record('A subclass extends a parent class.');
  await app.overall();
  const prompt = app.requests.at(-1).body.prompt;
  assert.match(prompt, /What is Java/);
  assert.match(prompt, /Java runs on the JVM/);
  assert.match(prompt, /What is inheritance/);
  assert.match(prompt, /A subclass extends a parent class/);
  assert.match(prompt, /Do not mention, quote, identify, or evaluate any individual question or answer/);
  assert.match(prompt, /Strengths/);
  assert.match(prompt, /Areas to improve/);
  assert.equal(app.elements.overallFeedbackPanel.hidden, false);
  assert.match(app.elements.overallFeedbackResult.textContent, /Clear structure/);
  assert.equal(app.elements.question.textContent, 'What is inheritance?');
  assert.match(app.elements.status.textContent, /2 answered questions/);
});

test('answered questions survive refresh within the session', async () => {
  const session = {};
  const app = createApp(session, ['What is Java?']);
  await app.next(); app.record('A programming language.');
  const refreshed = createApp(session, ['Strengths: clear. Areas to improve: add context.']);
  await refreshed.overall();
  assert.match(refreshed.requests[0].body.prompt, /A programming language/);
  assert.match(refreshed.elements.status.textContent, /1 answered question/);
});

test('does not request overall feedback while recording', async () => {
  const app = createApp({}, ['What is Java?']);
  await app.next(); app.startAnswer(); await app.overall();
  assert.equal(app.requests.length, 1);
  assert.match(app.elements.status.textContent, /Stop recording/);
});

test('a repeated recording replaces the answer for that question', async () => {
  const session = {};
  const app = createApp(session, ['What is Java?', 'Strengths: clear. Areas to improve: structure.']);
  await app.next(); app.record('First attempt.'); app.record('Better answer.'); await app.overall();
  assert.match(app.requests.at(-1).body.prompt, /Better answer/);
  assert.doesNotMatch(app.requests.at(-1).body.prompt, /First attempt/);
  assert.equal(JSON.parse(session.interviewAnswerHistory).answers.length, 1);
});

test('overall feedback reports service failures and reenables controls', async () => {
  const app = createApp({}, ['What is Java?']);
  await app.next(); app.record('A programming language.'); await app.overall();
  assert.match(app.elements.status.textContent, /Could not load overall feedback/);
  assert.equal(app.elements.overallFeedback.disabled, false);
});


test('hides outdated overall feedback when an answer changes', async () => {
  const app = createApp({}, ['What is Java?', 'Strengths: clear. Areas to improve: examples.']);
  await app.next(); app.record('First answer.'); await app.overall();
  assert.equal(app.elements.overallFeedbackPanel.hidden, false);
  app.record('Updated answer.');
  assert.equal(app.elements.overallFeedbackPanel.hidden, true);
  assert.equal(app.elements.overallFeedbackResult.textContent, '');
});


test('disables voice controls when speech playback is unavailable', () => {
  const app = createApp({}, []);
  assert.equal(app.elements.voiceSelect.disabled, true);
  assert.equal(app.elements.previewVoice.disabled, true);
  assert.match(app.elements.voiceHint.textContent, /not available/);
});

test('selects an enhanced voice and remembers a different voice for previews', async () => {
  const persistent = {};
  const played = [];
  const voices = [{ name: 'Standard', voiceURI: 'standard', lang: 'en-US' }, { name: 'Natural India', voiceURI: 'natural', lang: 'en-IN' }];
  const speech = { getVoices: () => voices, cancel() {}, speak: utterance => played.push(utterance), addEventListener() {} };
  function Utterance(text) { this.text = text; }
  const app = createApp({}, ['What is Java?'], persistent, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  assert.equal(app.elements.voiceSelect.value, 'natural');
  app.elements.voiceSelect.value = 'standard'; app.elements.voiceSelect.handlers.change();
  app.elements.previewVoice.handlers.click();
  assert.equal(persistent.interviewVoice, 'standard');
  assert.equal(played[0].voice.voiceURI, 'standard');
  assert.equal(played[0].rate, 0.98);
  await app.next();
  assert.equal(played[1].voice.voiceURI, 'standard');
  const reopened = createApp({}, [], persistent, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  assert.equal(reopened.elements.voiceSelect.value, 'standard');
});

test('restores the selected voice when voices load asynchronously', () => {
  const persistent = { interviewVoice: 'preferred' }, voices = [];
  let onChange;
  const speech = { getVoices: () => voices, cancel() {}, speak() {}, addEventListener: (_, fn) => { onChange = fn; } };
  function Utterance(text) { this.text = text; }
  const app = createApp({}, [], persistent, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  assert.equal(app.elements.voiceSelect.disabled, true);
  voices.push({ name: 'Preferred', voiceURI: 'preferred', lang: 'en-US' });
  onChange();
  assert.equal(app.elements.voiceSelect.disabled, false);
  assert.equal(app.elements.voiceSelect.value, 'preferred');
});

test('spoken Hindi request explains the current question and is not saved as an answer', async () => {
  const session = {}, played = [];
  const voices = [{ name: 'English', voiceURI: 'en', lang: 'en-IN' }, { name: 'Hindi', voiceURI: 'hi', lang: 'hi-IN' }];
  const speech = { getVoices: () => voices, cancel() {}, speak: utterance => played.push(utterance), addEventListener() {} };
  function Utterance(text) { this.text = text; }
  const app = createApp(session, ['What is Java?', 'यह सवाल जावा के बारे में है।', 'एक नया सवाल?','NEW'], {}, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  await app.next();
  app.record('Java is a programming language.');
  app.record('Please explain me in Hindi');
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(app.elements.languageSelect.value, 'hi');
  assert.equal(app.elements.question.textContent, 'यह सवाल जावा के बारे में है।');
  assert.equal(played.at(-1).voice.voiceURI, 'hi');
  assert.equal(JSON.parse(session.interviewAnswerHistory).answers[0].answer, 'Java is a programming language.');
  assert.match(app.requests[1].body.prompt, /without answering it/);
  await app.next();
  assert.match(app.requests[2].body.prompt, /Devanagari/);
  app.startAnswer();
  assert.equal(app.getRecognizer().lang, 'hi-IN');
  app.stopAnswer();
});

test('supports Hindi selection when no Hindi voice is installed', async () => {
  const speech = { getVoices: () => [{ name: 'English', voiceURI: 'en', lang: 'en-US' }], cancel() {}, speak() {}, addEventListener() {} };
  function Utterance(text) { this.text = text; }
  const app = createApp({}, [], {}, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  app.elements.languageSelect.value = 'hi';
  app.elements.languageSelect.handlers.change();
  assert.match(app.elements.voiceHint.textContent, /No Hindi voice/);
  assert.equal(app.elements.voiceSelect.disabled, true);
  assert.match(app.elements.status.textContent, /Hindi selected/);
});

test('an answer mentioning Hindi without a language request remains an answer', async () => {
  const session = {};
  const app = createApp(session, ['What language do you speak?']);
  await app.next();
  app.record('I speak Hindi and English.');
  assert.equal(app.requests.length, 1);
  assert.equal(JSON.parse(session.interviewAnswerHistory).answers[0].answer, 'I speak Hindi and English.');
});

test('uses role, multiple skills and the selected level in the next question', async () => {
  const session = {}, persistent = {};
  const student = { name: 'Test', role: 'HR Manager', skills: ['Recruitment', 'Conflict resolution'], skillLevel: 'beginner', email: 'hr@example.com' };
  const app = createApp(session, ['First question?', 'Second question?', 'NEW'], persistent, student);
  assert.equal(app.elements.interviewLevel.value, 'beginner');
  await app.next();
  app.elements.interviewLevel.value = 'advanced';
  app.elements.interviewLevel.handlers.change();
  await app.next();
  assert.match(app.requests[1].body.prompt, /HR Manager/);
  assert.match(app.requests[1].body.prompt, /Recruitment/);
  assert.match(app.requests[1].body.prompt, /Conflict resolution/);
  assert.match(app.requests[1].body.prompt, /"level":"advanced"/);
  assert.equal(student.skillLevel, 'beginner');
  const refresh = createApp(session, [], persistent, student);
  assert.equal(refresh.elements.interviewLevel.value, 'advanced');
  const newInterview = createApp({}, [], persistent, student);
  assert.equal(newInterview.elements.interviewLevel.value, 'beginner');
});

test('new interviews start in English even when old local storage says Hindi', () => {
  const app = createApp({}, [], { interviewLanguage: 'hi' });
  assert.equal(app.elements.languageSelect.value, 'en');
});

test('legacy tech stack becomes skills without inventing a role', async () => {
  const app = createApp({}, ['Question?'], {}, { name: 'Test', techStack: 'Java, Spring Boot', skillLevel: 'beginner' });
  await app.next();
  assert.equal(app.elements.studentRole.textContent, 'Not specified');
  assert.equal(app.elements.studentSkills.textContent, 'Java, Spring Boot');
  assert.match(app.requests[0].body.prompt, /"skills":\["Java","Spring Boot"\]/);
});

test('speaks questions without Markdown markers while preserving the displayed text', async () => {
  const played = [];
  const voice = { name: 'Natural India', voiceURI: 'natural', lang: 'en-IN' };
  const speech = { getVoices: () => [voice], cancel() {}, speak: utterance => played.push(utterance), addEventListener() {} };
  function Utterance(text) { this.text = text; }
  const original = 'What is the difference between `==` and `.equals()` in C++ and C#?';
  const app = createApp({}, [original], {}, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  await app.next();
  assert.equal(app.elements.question.textContent, original);
  assert.equal(played[0].text, 'What is the difference between == and .equals() in C++ and C#?');
});

test('starts with Start and changes to Next question only after a question succeeds', async () => {
  const app = createApp({}, []);
  assert.equal(app.elements.nextQuestionBtn.textContent, 'Start →');
  await app.next();
  assert.equal(app.elements.nextQuestionBtn.textContent, 'Start →');
  const successful = createApp({}, ['What is Java?']);
  await successful.next();
  assert.equal(successful.elements.nextQuestionBtn.textContent, 'Next question →');
});

test('does not select novelty voices over a standard voice by default', () => {
  const voices = [{ name: 'Bad News', voiceURI: 'bad', lang: 'en-IN' }, { name: 'Standard', voiceURI: 'standard', lang: 'en-US' }];
  const speech = { getVoices: () => voices, cancel() {}, speak() {}, addEventListener() {} };
  function Utterance(text) { this.text = text; }
  const app = createApp({}, [], {}, undefined, { speechSynthesis: speech, SpeechSynthesisUtterance: Utterance });
  assert.equal(app.elements.voiceSelect.value, 'standard');
});
