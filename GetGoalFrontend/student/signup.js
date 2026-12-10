const form = document.getElementById('signupForm');
const errorMessage = document.getElementById('error-message');
form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = form.querySelector('button');
  errorMessage.textContent = '';
  const data = {
    name: document.getElementById('name').value.trim(),
    email: document.getElementById('email').value.trim(),
    role: document.getElementById('role').value.trim(),
    skills: document.getElementById('skills').value.split(',').map(skill => skill.trim()).filter(Boolean),
    level: document.getElementById('skillLevel').value,
    password: document.getElementById('password').value,
    status: true
  };
  if (!data.name || !data.email || !data.role || !data.level) {
    errorMessage.textContent = 'Please complete the required fields.';
    return;
  }
  button.disabled = true;
  button.textContent = 'Creating account…';
  try {
    const response = await apiPost('/add', data);
    if (!response.ok) {
      if (response.status === 409) errorMessage.textContent = 'An account with this email already exists. Please log in.';
      else if (response.status === 429) errorMessage.textContent = 'Too many attempts. Please try again later.';
      else if (response.status === 400) errorMessage.textContent = 'Check your details and use a password of at least 8 characters.';
      else errorMessage.textContent = 'Could not create your account. Please try again.';
      return;
    }
    window.location.href = './loginForm.html?registered=1';
  } catch (error) {
    errorMessage.textContent = 'Could not connect. Please check that the server is running.';
  } finally { button.disabled = false; button.textContent = 'Create account →'; }
});
