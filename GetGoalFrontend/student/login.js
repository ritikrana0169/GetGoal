const form = document.getElementById('loginForm');
const errorMessage = document.getElementById('error-message');
const successMessage = document.getElementById('success-message');
if (new URLSearchParams(window.location.search).get('registered') === '1') {
  successMessage.textContent = 'Account created. Log in to start practicing.';
}
form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = form.querySelector('button');
  errorMessage.textContent = '';
  successMessage.textContent = '';
  button.disabled = true;
  button.textContent = 'Logging in…';
  try {
    const response = await apiPost('/login', { email: document.getElementById('username').value.trim(), password: document.getElementById('password').value });
    if (response.status === 400 || response.status === 401) {
      errorMessage.textContent = 'Email or password is incorrect.';
      return;
    }
    if (response.status === 429) {
      errorMessage.textContent = 'Too many attempts. Please try again later.';
      return;
    }
    if (!response.ok) {
      errorMessage.textContent = 'Login is temporarily unavailable. Please try again.';
      return;
    }
    const student = await response.json();
    localStorage.setItem('formData', JSON.stringify({ name: student.name, role: student.role || '', skills: Array.isArray(student.skills) ? student.skills : (student.tech || '').split(',').map(skill => skill.trim()).filter(Boolean), techStack: student.tech, skillLevel: student.level, email: document.getElementById('username').value.trim().toLowerCase() }));
    try { sessionStorage.removeItem('interviewAnswerHistory'); sessionStorage.removeItem('interviewPreferences'); } catch (_) { /* Storage is optional. */ }
    window.location.href = '../AiInteraction/interviewPannel.html';
  } catch (error) {
    errorMessage.textContent = 'Could not connect. Please check that the server is running.';
  } finally { button.disabled = false; button.textContent = 'Log in →'; }
});
