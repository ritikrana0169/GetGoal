const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

test('signup sends a role and comma-separated skills without age or phone', async () => {
  const source = fs.readFileSync(path.join(__dirname, '../student/signup.js'), 'utf8');
  const fields = Object.fromEntries(Object.entries({
    name: 'Ritik', email: 'person@example.invalid', role: 'HR Manager',
    skills: 'Hiring, Conflict resolution, ', skillLevel: 'intermediate', password: 'test-password'
  }).map(([key, value]) => [key, { value }]));
  const button = {};
  const form = { addEventListener: (_, fn) => { form.submit = fn; }, querySelector: () => button };
  fields.signupForm = form;
  fields['error-message'] = { textContent: '' };
  let submitted;
  const context = {
    document: { getElementById: id => fields[id] },
    window: { location: { href: '' } },
    apiPost: async (url, body) => { submitted = JSON.parse(JSON.stringify({ url, body })); return { ok: true }; }
  };
  vm.runInNewContext(source, context);
  await form.submit({ preventDefault() {} });
  assert.equal(submitted.url, '/add');
  assert.equal(submitted.body.role, 'HR Manager');
  assert.deepEqual(submitted.body.skills, ['Hiring', 'Conflict resolution']);
  assert.equal('age' in submitted.body, false);
  assert.equal('mobile' in submitted.body, false);
  assert.equal(context.window.location.href, './loginForm.html?registered=1');
});
