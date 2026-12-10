const API_BASE = window.location && window.location.port === '8765'
  ? `${window.location.protocol}//${window.location.hostname}:8080` : '';

async function apiPost(path, body) {
  const csrfResponse = await fetch(`${API_BASE}/csrf`, { credentials: 'include', cache: 'no-store' });
  if (!csrfResponse.ok) throw new Error('Could not prepare request');
  const csrf = await csrfResponse.json();
  return fetch(`${API_BASE}${path}`, {
    method: 'POST', credentials: 'include',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify(body)
  });
}
