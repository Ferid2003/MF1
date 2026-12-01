// Storage Console
// Login: Keycloak Authorization Code flow + PKCE (public client "storage-ui", no secret in the browser).
// API:   every request to /storages carries "Authorization: Bearer <access token>". nginx forwards it to the gateway.

const keycloak = new Keycloak({ url: 'http://localhost:7777', realm: 'test', clientId: 'storage-ui' });
const $ = (selector) => document.querySelector(selector);
let isAdmin = false;

// ---------- API ----------
async function api(method, path, body) {
  try {
    await keycloak.updateToken(30); // refresh first if the token expires within 30 s
  } catch {
    return keycloak.login(); // refresh token expired too: back to the login page
  }
  const res = await fetch(path, {
    method,
    headers: {
      Authorization: `Bearer ${keycloak.token}`,
      ...(body && { 'Content-Type': 'application/json' }),
    },
    body: body && JSON.stringify(body),
  });
  if (res.status === 401) return keycloak.login();
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new Error(errorText(res.status, data));
  return data;
}

function errorText(status, data) {
  if (status === 403) return 'ACCESS DENIED: ADMIN ROLE REQUIRED';
  const details = data?.details
    ? ': ' + Object.entries(data.details).map(([field, msg]) => `${field} ${msg}`).join(', ')
    : '';
  return (data?.errorMessage || `REQUEST FAILED (${status})`) + details;
}

function setStatus(message, kind = 'info') {
  const el = $('#status');
  el.textContent = message;
  el.dataset.kind = kind;
}

// ---------- table ----------
async function loadStorages() {
  const storages = await api('GET', '/storages');
  if (!storages) return;
  storages.sort((a, b) => a.id - b.id);
  $('#rows').replaceChildren(...storages.map(storageRow));
  $('#empty').hidden = storages.length > 0;
  $('#count').textContent = storages.length;
}

function cell(text, className) {
  const td = document.createElement('td');
  td.textContent = text; // textContent, never innerHTML: bucket/path are user input
  if (className) td.className = className;
  return td;
}

function storageRow(storage) {
  const tr = document.createElement('tr');
  const badge = document.createElement('span');
  badge.className = `badge ${storage.storageType.toLowerCase()}`;
  badge.textContent = storage.storageType;
  const type = cell('');
  type.append(badge);
  tr.append(cell(`#${storage.id}`, 'num'), type, cell(storage.bucket), cell(storage.path));
  if (isAdmin) {
    const actions = cell('', 'actions');
    actions.append(deleteButton(storage));
    tr.append(actions);
  }
  return tr;
}

// Two-step delete: first click arms the button ("CONFIRM?"), second click within 3 s deletes.
function deleteButton(storage) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'btn danger small';
  btn.textContent = 'DELETE';
  btn.setAttribute('aria-label', `Delete storage ${storage.id}`);
  btn.onclick = async () => {
    if (!btn.dataset.armed) {
      btn.dataset.armed = 'true';
      btn.textContent = 'CONFIRM?';
      setTimeout(() => { delete btn.dataset.armed; btn.textContent = 'DELETE'; }, 3000);
      return;
    }
    btn.disabled = true;
    try {
      await api('DELETE', `/storages?id=${storage.id}`);
      setStatus(`STORAGE #${storage.id} DELETED`, 'ok');
      await loadStorages();
    } catch (e) {
      setStatus(e.message, 'error');
      btn.disabled = false;
    }
  };
  return btn;
}

// ---------- form ----------
$('#form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const submit = form.querySelector('button');
  submit.disabled = true;
  try {
    const created = await api('POST', '/storages', Object.fromEntries(new FormData(form)));
    form.reset();
    setStatus(`STORAGE #${created.id} CREATED`, 'ok');
    await loadStorages();
  } catch (e) {
    setStatus(e.message, 'error');
  } finally {
    submit.disabled = false;
  }
});

// ---------- token countdown in the status bar ----------
function showTokenTtl() {
  const seconds = Math.max(0, keycloak.tokenParsed.exp - Math.ceil(Date.now() / 1000) + keycloak.timeSkew);
  $('#ttl').textContent = `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`;
}

// ---------- start: unauthenticated users are redirected to the Keycloak login page ----------
(async () => {
  try {
    await keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false });
  } catch {
    document.body.dataset.state = 'ready';
    setStatus('CANNOT REACH LOGIN SERVER', 'error');
    return;
  }
  keycloak.onTokenExpired = () => keycloak.updateToken(30).catch(() => keycloak.login());

  isAdmin = keycloak.hasRealmRole('ADMIN');
  document.body.classList.toggle('is-admin', isAdmin);
  $('#user').textContent = keycloak.tokenParsed.preferred_username;
  $('#role').textContent = isAdmin ? 'ADMIN' : 'USER';
  $('#logout').onclick = () => keycloak.logout({ redirectUri: `${location.origin}/` });
  $('#refresh').onclick = () => loadStorages().then(() => setStatus('LIST REFRESHED', 'ok'), (e) => setStatus(e.message, 'error'));

  document.body.dataset.state = 'ready';
  showTokenTtl();
  setInterval(showTokenTtl, 1000);
  loadStorages().catch((e) => setStatus(e.message, 'error'));
})();
