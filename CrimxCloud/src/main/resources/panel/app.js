// CrimxCloud web panel - plain JavaScript, no build step. All texts are set with textContent,
// never as HTML, so nothing from servers or players can inject markup.

const state = { session: null, overview: null, socket: null, view: null, logServer: null, onLog: null };

// ------------------------------------------------------------------ helpers

function el(tag, attributes = {}, ...children) {
    const element = document.createElement(tag);
    for (const [key, value] of Object.entries(attributes)) {
        if (value === undefined || value === null || value === false) continue;
        if (key.startsWith('on')) element.addEventListener(key.substring(2), value);
        else if (key === 'class') element.className = value;
        else element.setAttribute(key, value === true ? '' : value);
    }
    for (const child of children.flat()) {
        if (child === null || child === undefined || child === false) continue;
        element.append(child instanceof Node ? child : document.createTextNode(String(child)));
    }
    return element;
}

const $ = (id) => document.getElementById(id);
const isAdmin = () => state.session && state.session.role === 'admin';

function toast(message, fail = false) {
    const box = $('toast');
    box.textContent = message;
    box.classList.toggle('fail', fail);
    box.classList.remove('hidden');
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => box.classList.add('hidden'), 4000);
}

function duration(seconds) {
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor((seconds % 3600) / 60);
    return hours > 0 ? `${hours} h ${minutes} min` : `${minutes} min ${seconds % 60} s`;
}

async function api(method, path, body) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (method !== 'GET' && state.session) headers['X-CSRF-Token'] = state.session.csrf;
    const response = await fetch(path, {
        method, headers, credentials: 'same-origin',
        body: body !== undefined ? JSON.stringify(body) : undefined,
    });
    let data = null;
    try { data = await response.json(); } catch { /* empty answer */ }
    if (response.status === 401 && path !== '/api/login') {
        showLogin();
    }
    if (!response.ok) {
        const error = new Error((data && data.error) || `HTTP ${response.status}`);
        error.data = data;
        throw error;
    }
    return data;
}

// runs an action and shows its result
async function act(method, path, body) {
    try {
        const result = await api(method, path, body);
        if (result && result.message) toast(result.message);
        return result;
    } catch (error) {
        toast(error.message, true);
        return null;
    }
}

// ------------------------------------------------------------------ login

function showLogin() {
    state.session = null;
    if (state.socket) state.socket.close();
    $('app').classList.add('hidden');
    $('login').classList.remove('hidden');
    $('login-password').value = '';
    $('login-name').focus();
}

async function login(event) {
    event.preventDefault();
    $('login-error').textContent = '';
    const body = { name: $('login-name').value, password: $('login-password').value };
    if (!$('login-code-row').classList.contains('hidden')) body.code = $('login-code').value;
    try {
        state.session = await api('POST', '/api/login', body);
        $('login-code').value = '';
        $('login-code-row').classList.add('hidden');
        start();
    } catch (error) {
        if (error.data && error.data.needsCode) {
            $('login-code-row').classList.remove('hidden');
            $('login-code').focus();
        }
        $('login-error').textContent = error.message;
    }
}

function start() {
    $('login').classList.add('hidden');
    $('app').classList.remove('hidden');
    $('whoami').textContent = `${state.session.name} (${state.session.role})`;
    document.querySelectorAll('.admin-only').forEach((node) => node.classList.toggle('hidden', !isAdmin()));
    connectLive();
    route();
}

// ------------------------------------------------------------------ live data

function connectLive() {
    if (state.socket) state.socket.close();
    const socket = new WebSocket(`${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/api/live`);
    state.socket = socket;
    socket.addEventListener('open', () => {
        if (state.logServer) socket.send(JSON.stringify({ log: state.logServer }));
    });
    socket.addEventListener('message', (event) => {
        const message = JSON.parse(event.data);
        if (message.type === 'overview') {
            state.overview = message.data;
            if (state.view && state.view.update) state.view.update();
        } else if (message.type === 'log' && state.onLog) {
            state.onLog(message.line);
        }
    });
    socket.addEventListener('close', (event) => {
        if (state.socket !== socket || !state.session) return;
        if (event.code === 4401) { showLogin(); return; }
        setTimeout(() => { if (state.socket === socket && state.session) connectLive(); }, 3000);
    });
}

function subscribeLog(server, onLine) {
    state.logServer = server;
    state.onLog = onLine;
    if (state.socket && state.socket.readyState === WebSocket.OPEN) {
        state.socket.send(JSON.stringify({ log: server }));
    }
}

// ------------------------------------------------------------------ routing

const views = { overview: overviewView, server: serverView, tasks: tasksView, players: playersView, console: consoleView, accounts: accountsView };

function route() {
    if (!state.session) return;
    const [name, argument] = (location.hash.substring(1) || 'overview').split('/');
    if (state.view && state.view.leave) state.view.leave();
    subscribeLog(null, null);
    const view = (views[name] || overviewView)(argument ? decodeURIComponent(argument) : undefined);
    state.view = view;
    document.querySelectorAll('header nav a').forEach((link) => link.classList.toggle('active', link.getAttribute('href') === `#${name}`));
    $('view').replaceChildren(...view.nodes);
    if (view.update) view.update();
}

// ------------------------------------------------------------------ overview

function overviewView() {
    const players = el('div', { class: 'value' }, '-');
    const servers = el('div', { class: 'value' }, '-');
    const memory = el('div', { class: 'value' }, '-');
    const maintenance = el('div', { class: 'value' }, '-');
    const maintenanceButton = el('button', { class: 'secondary small admin-only', onclick: () => {
        act('POST', '/api/maintenance', { enabled: !state.overview.maintenance });
    } }, 'Umschalten');
    const tbody = el('tbody');
    const taskSelect = el('select');
    const count = el('input', { type: 'number', min: 1, max: 50, value: 1 });
    const properties = el('input', { placeholder: 'property=wert …', size: 30 });
    const alertText = el('input', { placeholder: 'Nachricht an alle Spieler', size: 40, maxlength: 256 });

    const nodes = [
        el('div', { class: 'cards' },
            el('div', { class: 'card stat' }, el('span', { class: 'muted' }, 'Spieler'), players),
            el('div', { class: 'card stat' }, el('span', { class: 'muted' }, 'Server online'), servers),
            el('div', { class: 'card stat' }, el('span', { class: 'muted' }, 'RAM Controller'), memory),
            el('div', { class: 'card stat' }, el('span', { class: 'muted' }, 'Wartung'), maintenance, isAdmin() && maintenanceButton)),
        el('div', { class: 'card' }, el('h2', {}, 'Server'),
            el('table', {}, el('thead', {}, el('tr', {}, ['Name', 'Task', 'Zustand', 'Spieler', 'Port', 'MOTD', 'Laufzeit', ''].map((t) => el('th', {}, t)))), tbody)),
    ];
    if (isAdmin()) {
        nodes.push(el('div', { class: 'card' }, el('h2', {}, 'Server starten'),
            el('form', { class: 'inline', onsubmit: (event) => {
                event.preventDefault();
                const parsed = {};
                properties.value.trim().split(/\s+/).filter((part) => part.includes('=')).forEach((part) => {
                    const index = part.indexOf('=');
                    parsed[part.substring(0, index)] = part.substring(index + 1);
                });
                act('POST', '/api/servers/start', { task: taskSelect.value, count: Number(count.value), properties: parsed });
            } }, taskSelect, count, properties, el('button', { type: 'submit' }, 'Starten'))));
        nodes.push(el('div', { class: 'card' }, el('h2', {}, 'Nachricht an alle'),
            el('form', { class: 'inline', onsubmit: async (event) => {
                event.preventDefault();
                if (await act('POST', '/api/alert', { message: alertText.value })) alertText.value = '';
            } }, alertText, el('button', { type: 'submit' }, 'Senden'))));
    }

    function update() {
        const overview = state.overview;
        if (!overview) return;
        players.textContent = overview.players;
        const online = overview.servers.filter((server) => server.lifecycle === 'ONLINE').length;
        servers.textContent = `${online} / ${overview.servers.length}`;
        memory.textContent = `${overview.memoryUsed} / ${overview.memoryMax} MB`;
        maintenance.textContent = overview.maintenance ? 'an' : 'aus';
        tbody.replaceChildren(...overview.servers.map((server) => el('tr', {},
            el('td', {}, el('a', { href: `#server/${encodeURIComponent(server.name)}` }, server.name)),
            el('td', {}, server.task),
            el('td', {}, el('span', { class: `badge ${server.lifecycle}` }, server.lifecycle)),
            el('td', {}, `${server.players}${server.maxPlayers ? ' / ' + server.maxPlayers : ''}`),
            el('td', {}, server.port),
            el('td', { class: 'muted' }, server.motd),
            el('td', {}, server.uptime ? duration(server.uptime) : '-'),
            el('td', { class: 'actions' }, isAdmin() && [
                el('button', { class: 'secondary small', onclick: () => act('POST', `/api/servers/${encodeURIComponent(server.name)}/restart`) }, 'Neustart'),
                el('button', { class: 'secondary small', onclick: () => act('POST', `/api/servers/${encodeURIComponent(server.name)}/stop`) }, 'Stopp'),
                el('button', { class: 'danger small', onclick: () => {
                    if (confirm(`${server.name} sofort beenden? Nicht gespeicherte Daten gehen verloren.`)) {
                        act('POST', `/api/servers/${encodeURIComponent(server.name)}/kill`);
                    }
                } }, 'Kill'),
            ]))));
        const selected = taskSelect.value;
        const names = overview.tasks.map((task) => task.name);
        if (taskSelect.options.length !== names.length) {
            taskSelect.replaceChildren(...names.map((name) => el('option', { value: name }, name)));
            if (names.includes(selected)) taskSelect.value = selected;
        }
    }

    return { nodes, update };
}

// ------------------------------------------------------------------ server log

function serverView(name) {
    const log = el('pre', { class: 'log' });
    const input = el('input', { placeholder: 'Befehl an den Server', size: 60, maxlength: 1000 });
    const info = el('p', { class: 'muted' });
    const nodes = [el('div', { class: 'card' },
        el('div', { class: 'row' }, el('a', { href: '#overview' }, '← Übersicht'), el('h2', {}, name)), info, log,
        isAdmin() && el('form', { class: 'inline', onsubmit: async (event) => {
            event.preventDefault();
            if (await act('POST', `/api/servers/${encodeURIComponent(name)}/command`, { line: input.value })) input.value = '';
        } }, input, el('button', { type: 'submit' }, 'Senden')))];

    subscribeLog(name, (line) => {
        const atBottom = log.scrollTop + log.clientHeight >= log.scrollHeight - 20;
        log.append(line + '\n');
        while (log.childNodes.length > 2000) log.firstChild.remove();
        if (atBottom) log.scrollTop = log.scrollHeight;
    });

    function update() {
        const server = state.overview && state.overview.servers.find((entry) => entry.name === name);
        info.textContent = server
            ? `${server.task} · ${server.lifecycle} · Port ${server.port} · ${server.players} Spieler`
            : 'Der Server läuft nicht mehr';
    }

    return { nodes, update };
}

// ------------------------------------------------------------------ tasks

const TASK_KEYS = [
    ['software', 'Software (paper, asp, velocity)'], ['memory', 'Speicher (MB)'], ['jvm-flags', 'JVM-Flags'],
    ['min-services', 'Mindestens'], ['max-services', 'Höchstens (-1 = unbegrenzt)'], ['static', 'Statisch (true/false)'],
    ['lobby', 'Lobby (true/false)'], ['maintenance', 'Wartung (true/false)'], ['port', 'Fester Port (0 = automatisch)'],
];
const TASK_FIELDS = { software: 'software', memory: 'memory', 'jvm-flags': 'jvmFlags', 'min-services': 'minServices',
    'max-services': 'maxServices', static: 'static', lobby: 'lobby', maintenance: 'maintenance', port: 'port' };

function tasksView() {
    const tbody = el('tbody');
    const detail = el('div', { class: 'card hidden' });
    const name = el('input', { placeholder: 'Name', maxlength: 32, required: true });
    const software = el('select', {}, ['paper', 'asp', 'velocity'].map((id) => el('option', { value: id }, id)));
    const memory = el('input', { type: 'number', min: 256, value: 2048 });
    let shownTask = null;

    async function showTask(taskName) {
        shownTask = taskName;
        let task;
        try { task = await api('GET', `/api/tasks/${encodeURIComponent(taskName)}`); } catch (error) { toast(error.message, true); return; }
        const rows = TASK_KEYS.map(([key, label]) => {
            const input = el('input', { value: String(task[TASK_FIELDS[key]]), disabled: !isAdmin(), size: 30 });
            return el('tr', {}, el('td', {}, label), el('td', {}, input), el('td', {}, isAdmin()
                && el('button', { class: 'small', onclick: () => act('POST', `/api/tasks/${encodeURIComponent(taskName)}`, { key, value: input.value }) }, 'Speichern')));
        });
        const propertyKey = el('input', { placeholder: 'property', size: 16 });
        const propertyValue = el('input', { placeholder: 'wert (leer = entfernen)', size: 20 });
        detail.replaceChildren(
            el('h2', {}, `Task ${task.name}`),
            el('p', { class: 'muted' }, `Templates: ${task.templates.join(', ') || '-'} · Gruppen: ${task.groups.join(', ') || '-'} · Properties: ${JSON.stringify(task.properties)}`),
            el('table', {}, el('tbody', {}, rows)),
            isAdmin() && el('form', { class: 'inline', onsubmit: (event) => {
                event.preventDefault();
                act('POST', `/api/tasks/${encodeURIComponent(taskName)}`, { key: `properties.${propertyKey.value}`, value: propertyValue.value })
                    .then((result) => { if (result) showTask(taskName); });
            } }, propertyKey, propertyValue, el('button', { type: 'submit' }, 'Property setzen')),
            el('p', { class: 'muted' }, 'Templates und Gruppen änderst du in der Konsole (task template/group)'),
            isAdmin() && el('button', { class: 'danger', onclick: async () => {
                if (confirm(`Task ${task.name} löschen? Die Templates bleiben.`)
                    && await act('DELETE', `/api/tasks/${encodeURIComponent(taskName)}`)) {
                    detail.classList.add('hidden');
                }
            } }, 'Task löschen'));
        detail.classList.remove('hidden');
    }

    const nodes = [
        el('div', { class: 'card' }, el('h2', {}, 'Tasks'),
            el('table', {}, el('thead', {}, el('tr', {}, ['Name', 'Software', 'RAM', 'Laufend', 'Min', 'Max', 'Lobby', 'Statisch', 'Wartung'].map((t) => el('th', {}, t)))), tbody)),
        detail,
    ];
    if (isAdmin()) {
        nodes.push(el('div', { class: 'card' }, el('h2', {}, 'Task anlegen'),
            el('form', { class: 'inline', onsubmit: (event) => {
                event.preventDefault();
                act('POST', '/api/tasks', { name: name.value, software: software.value, memory: Number(memory.value) })
                    .then((result) => { if (result) name.value = ''; });
            } }, name, software, memory, el('button', { type: 'submit' }, 'Anlegen'))));
    }

    function update() {
        if (!state.overview) return;
        tbody.replaceChildren(...state.overview.tasks.map((task) => el('tr', { class: 'clickable', onclick: () => showTask(task.name) },
            el('td', {}, task.name), el('td', {}, task.software), el('td', {}, `${task.memory} MB`), el('td', {}, task.running),
            el('td', {}, task.minServices), el('td', {}, task.maxServices < 0 ? '-' : task.maxServices),
            el('td', {}, task.lobby ? 'ja' : ''), el('td', {}, task.static ? 'ja' : ''),
            el('td', {}, task.maintenance ? el('span', { class: 'badge on' }, 'an') : ''))));
    }

    return { nodes, update, shown: () => shownTask };
}

// ------------------------------------------------------------------ players

function playersView() {
    const search = el('input', { placeholder: 'Spieler suchen', size: 30 });
    const tbody = el('tbody');
    const total = el('span', { class: 'muted' });
    let players = [];

    function render() {
        const filter = search.value.trim().toLowerCase();
        const shown = players.filter((player) => !filter || player.name.toLowerCase().includes(filter) || player.server.toLowerCase().includes(filter));
        total.textContent = `${shown.length} von ${players.length}`;
        const servers = state.overview ? state.overview.servers.filter((server) => server.software !== 'velocity').map((server) => server.name) : [];
        tbody.replaceChildren(...shown.map((player) => {
            const target = el('select', {}, el('option', { value: '' }, 'Lobby'), servers.map((server) => el('option', { value: server }, server)));
            return el('tr', {},
                el('td', {}, player.name), el('td', {}, player.server || 'verbindet'), el('td', { class: 'muted' }, player.proxy),
                el('td', {}, duration(Math.floor((Date.now() - player.joinedAt) / 1000))),
                el('td', { class: 'actions' }, isAdmin() && [
                    target,
                    el('button', { class: 'small', onclick: () => act('POST', `/api/players/${player.uuid}/send`, { server: target.value }) }, 'Senden'),
                    el('button', { class: 'danger small', onclick: () => {
                        const reason = prompt(`Grund für den Kick von ${player.name} (optional)`);
                        if (reason !== null) act('POST', `/api/players/${player.uuid}/kick`, { reason });
                    } }, 'Kicken'),
                ]));
        }));
    }

    async function load() {
        try { players = await api('GET', '/api/players'); render(); } catch (error) { toast(error.message, true); }
    }

    search.addEventListener('input', render);
    load();
    const timer = setInterval(load, 3000);
    const nodes = [el('div', { class: 'card' }, el('div', { class: 'row' }, el('h2', {}, 'Spieler'), search, total),
        el('table', {}, el('thead', {}, el('tr', {}, ['Name', 'Server', 'Proxy', 'Online seit', ''].map((t) => el('th', {}, t)))), tbody))];
    return { nodes, leave: () => clearInterval(timer) };
}

// ------------------------------------------------------------------ console

// output line of a command: \u0001 highlight, \u0002 muted, \u0003 back to normal, \u0004 first = error line
function commandLine(entry) {
    const error = entry.charAt(0) === '\u0004';
    const line = el('span', { class: error ? 'out-error' : undefined });
    let style = '';
    let part = '';
    const flush = () => {
        if (part) line.append(style ? el('span', { class: style }, part) : document.createTextNode(part));
        part = '';
    };
    for (const c of (error ? entry.slice(1) : entry)) {
        if (c === '\u0001') { flush(); style = 'out-hl'; }
        else if (c === '\u0002') { flush(); style = 'out-muted'; }
        else if (c === '\u0003') { flush(); style = ''; }
        else part += c;
    }
    flush();
    line.append('\n');
    return line;
}

function consoleView() {
    const output = el('pre', { class: 'log' });
    const input = el('input', { placeholder: 'Befehl, z. B. list oder help', size: 60, maxlength: 1000 });
    const history = [];
    let position = 0;

    input.addEventListener('keydown', (event) => {
        if (event.key === 'ArrowUp' && position > 0) { position--; input.value = history[position]; event.preventDefault(); }
        if (event.key === 'ArrowDown' && position < history.length) { position++; input.value = history[position] || ''; event.preventDefault(); }
    });

    const nodes = [el('div', { class: 'card' }, el('h2', {}, 'Konsole'),
        el('p', { class: 'muted' }, 'Dieselben Befehle wie in der Konsole des Controllers (ohne screen und user)'),
        output,
        el('form', { class: 'inline', onsubmit: async (event) => {
            event.preventDefault();
            const line = input.value.trim();
            if (!line) return;
            history.push(line);
            position = history.length;
            input.value = '';
            output.append(`> ${line}\n`);
            try {
                const result = await api('POST', '/api/command', { line });
                result.output.forEach((entry) => output.append(commandLine(entry)));
            } catch (error) {
                output.append(`Fehler: ${error.message}\n`);
            }
            output.scrollTop = output.scrollHeight;
        } }, input, el('button', { type: 'submit' }, 'Ausführen')))];
    return { nodes };
}

// ------------------------------------------------------------------ accounts

function accountsView() {
    const current = el('input', { type: 'password', placeholder: 'Aktuelles Passwort', autocomplete: 'current-password' });
    const password = el('input', { type: 'password', placeholder: 'Neues Passwort (mind. 10 Zeichen)', autocomplete: 'new-password', minlength: 10 });
    const nodes = [el('div', { class: 'card' }, el('h2', {}, 'Eigenes Passwort ändern'),
        el('form', { class: 'inline', onsubmit: async (event) => {
            event.preventDefault();
            if (await act('POST', '/api/account/password', { current: current.value, password: password.value })) showLogin();
        } }, current, password, el('button', { type: 'submit' }, 'Ändern')),
        el('p', { class: 'muted' }, '2FA richtest du in der Konsole des Controllers ein: user 2fa <name>'))];

    if (isAdmin()) {
        const tbody = el('tbody');
        const name = el('input', { placeholder: 'Name', maxlength: 32 });
        const newPassword = el('input', { type: 'password', placeholder: 'Passwort', autocomplete: 'new-password', minlength: 10 });
        const role = el('select', {}, el('option', { value: 'viewer' }, 'viewer'), el('option', { value: 'admin' }, 'admin'));
        async function load() {
            try {
                const users = await api('GET', '/api/users');
                tbody.replaceChildren(...users.map((user) => el('tr', {},
                    el('td', {}, user.name), el('td', {}, user.role), el('td', {}, user.totp ? 'an' : 'aus'),
                    el('td', {}, user.name.toLowerCase() !== state.session.name.toLowerCase() && el('button', { class: 'danger small', onclick: async () => {
                        if (confirm(`Konto ${user.name} löschen?`) && await act('DELETE', `/api/users/${encodeURIComponent(user.name)}`)) load();
                    } }, 'Löschen')))));
            } catch (error) { toast(error.message, true); }
        }
        nodes.push(el('div', { class: 'card' }, el('h2', {}, 'Konten'),
            el('table', {}, el('thead', {}, el('tr', {}, ['Name', 'Rolle', '2FA', ''].map((t) => el('th', {}, t)))), tbody),
            el('h3', {}, 'Konto anlegen'),
            el('form', { class: 'inline', onsubmit: async (event) => {
                event.preventDefault();
                if (await act('POST', '/api/users', { name: name.value, password: newPassword.value, role: role.value })) {
                    name.value = '';
                    newPassword.value = '';
                    load();
                }
            } }, name, newPassword, role, el('button', { type: 'submit' }, 'Anlegen'))));
        load();
    }
    return { nodes };
}

// ------------------------------------------------------------------ start

$('login-form').addEventListener('submit', login);
$('logout').addEventListener('click', async () => {
    await act('POST', '/api/logout');
    showLogin();
});
window.addEventListener('hashchange', route);

api('GET', '/api/session').then((session) => { state.session = session; start(); }).catch(() => showLogin());
