/* REVOX STUDIOS V18.4 — Terminal X functional expansion.
 * Local educational commands only. This module never invokes a system shell,
 * executes user-provided code, or sends network requests.
 */
(() => {
  'use strict';
  const registry = window.modules || (window.modules = {});
  const MAX_INPUT = 200;
  const MAX_OUTPUT = 7000;
  const read = (key, fallback = []) => {
    try {
      const value = JSON.parse(localStorage.getItem(`nx2_${key}`));
      return value == null ? fallback : value;
    } catch {
      return fallback;
    }
  };
  const count = key => {
    const value = read(key, []);
    return Array.isArray(value) ? value.length : 0;
  };
  const safeName = item => String(item?.n || item?.name || item?.title || item?.t || 'Untitled').slice(0, 90);
  const commands = ['help','date','about','version','status','device','network','storage','modules','data','projects','tasks','notes','sessions','history','tips','echo','clear'];

  async function execute(raw, history = []) {
    const line = String(raw ?? '').trim();
    if (!line) return { output: '', clear: false };
    if (line.length > MAX_INPUT) return { output: `Input is limited to ${MAX_INPUT} characters.`, clear: false };
    const firstSpace = line.search(/\s/);
    const command = (firstSpace < 0 ? line : line.slice(0, firstSpace)).toLowerCase();
    const argument = firstSpace < 0 ? '' : line.slice(firstSpace).trim();
    const taskRows = read('tasks', []).filter(x => x && typeof x === 'object');
    const openTasks = taskRows.filter(x => !x.done);
    const doneTasks = taskRows.length - openTasks.length;
    const sessionRows = read('sessions', []).filter(x => x && typeof x === 'object');
    const moduleNames = Object.keys(registry).filter(name => typeof registry[name] === 'function').sort();
    let output = '';
    switch (command) {
      case 'help':
        output = 'AVAILABLE LOCAL COMMANDS\n' + commands.join('  ·  ') + '\n\nExamples: projects | tasks | notes | storage | echo hello\nSafety: no Android shell, root commands, code execution, or external requests.';
        break;
      case 'date':
        output = new Date().toString();
        break;
      case 'about':
        output = 'REVOX STUDIOS Terminal X — local learning console. Commands read only the data stored by this app.';
        break;
      case 'version':
        output = 'REVOX STUDIOS V18.4 · Terminal X functional patch';
        break;
      case 'status':
        output = `CORE: READY\nNETWORK: ${navigator.onLine ? 'ONLINE (no request made)' : 'OFFLINE'}\nSTORAGE: ${count('projects') + count('notes') + count('tasks') + count('sessions')} local records across core collections\nMODULE HANDLERS: ${moduleNames.length}`;
        break;
      case 'device': {
        const memory = navigator.deviceMemory ? `${navigator.deviceMemory} GB browser estimate` : 'not exposed';
        const cores = navigator.hardwareConcurrency ? String(navigator.hardwareConcurrency) : 'not exposed';
        output = `PLATFORM: ${navigator.platform || 'not exposed'}\nLANGUAGE: ${navigator.language || 'unknown'}\nMEMORY HINT: ${memory}\nLOGICAL CORES: ${cores}\nThese are browser hints, not a full device diagnostic.`;
        break;
      }
      case 'network': {
        const connection = navigator.connection || navigator.mozConnection || navigator.webkitConnection;
        output = `STATUS: ${navigator.onLine ? 'Online' : 'Offline'}\nTYPE: ${connection?.effectiveType || 'not exposed'}\nDOWNLINK: ${connection?.downlink ? `${connection.downlink} Mbps (estimate)` : 'not exposed'}\nNo speed test or network request was performed.`;
        break;
      }
      case 'storage':
        if (!navigator.storage?.estimate) output = 'Storage estimates are not supported in this runtime.';
        else {
          try {
            const estimate = await navigator.storage.estimate();
            const mb = value => `${(Number(value || 0) / 1048576).toFixed(2)} MB`;
            output = `USED BY THIS WEB APP: ${mb(estimate.usage)}\nESTIMATED QUOTA: ${mb(estimate.quota)}\nThis is a browser estimate, not total phone storage.`;
          } catch {
            output = 'The browser could not provide a storage estimate.';
          }
        }
        break;
      case 'modules':
        output = `REGISTERED MODULES (${moduleNames.length})\n${moduleNames.join('  · ') || 'No module handlers registered.'}`;
        break;
      case 'data':
        output = `LOCAL DATA SUMMARY\nProjects: ${count('projects')}\nGames: ${count('games')}\nSessions: ${sessionRows.length}\nNotes: ${count('notes')}\nTasks: ${taskRows.length} (${doneTasks} complete, ${openTasks.length} open)\nAdd-ons: ${count('addons')}\nSnippets: ${count('snippets')}`;
        break;
      case 'projects': {
        const rows = read('projects', []);
        output = rows.length ? `PROJECTS (${rows.length})\n${rows.slice(0, 10).map((item, i) => `${i + 1}. ${safeName(item)}${item.status ? ` — ${String(item.status).slice(0, 40)}` : ''}`).join('\n')}` : 'No local projects have been saved yet.';
        break;
      }
      case 'tasks':
        output = taskRows.length ? `TASKS: ${doneTasks} complete · ${openTasks.length} open\n${openTasks.slice(0, 8).map((item, i) => `${i + 1}. ${String(item.t || item.title || 'Untitled task').slice(0, 100)}`).join('\n') || 'All saved tasks are complete.'}` : 'No local tasks have been saved yet.';
        break;
      case 'notes': {
        const rows = read('notes', []);
        output = rows.length ? `NOTES (${rows.length})\n${rows.slice(0, 8).map((item, i) => `${i + 1}. ${safeName(item)}`).join('\n')}` : 'No local notes have been saved yet.';
        break;
      }
      case 'sessions': {
        const minutes = sessionRows.reduce((sum, item) => sum + Math.max(0, Number(item.minutes || item.duration) || 0), 0);
        output = `GAMING / FOCUS SESSIONS: ${sessionRows.length}\nRecorded duration total: ${minutes} minutes\nSession notes remain on this device.`;
        break;
      }
      case 'history':
        output = history.length ? `RECENT COMMANDS\n${history.slice(-10).map((item, i) => `${i + 1}. ${String(item).slice(0, MAX_INPUT)}`).join('\n')}` : 'No commands have been entered in this session.';
        break;
      case 'tips':
        output = 'TIP 01: Use data to review your local workspace summary.\nTIP 02: Export a backup before clearing browser data.\nTIP 03: Use help to see every supported command.';
        break;
      case 'echo':
        output = argument || 'Usage: echo your message';
        break;
      case 'clear':
        return { output: '', clear: true };
      default:
        output = `Unknown local command: ${command}\nType help to see the supported commands. No system command was executed.`;
    }
    return { output: String(output).slice(0, MAX_OUTPUT), clear: false };
  }

  window.NexusTerminal = Object.freeze({ execute, commands: [...commands] });
  registry.terminal = function () {
    if (typeof window.modal !== 'function') return;
    window.modal('TERMINAL X — LOCAL CONSOLE', `
      <div class="toolbox nx-terminal-panel">
        <div class="nx-terminal-top"><span><i></i> NEXUS LOCAL CORE</span><small>SAFE MODE · NO SYSTEM EXECUTION</small></div>
        <pre class="terminal" id="nxTerminalOutput" aria-live="polite">REVOX STUDIOS TERMINAL · V3.0\nType help to list supported commands.\n$ _</pre>
        <form class="terminal-input" id="nxTerminalForm" autocomplete="off">
          <label for="nxTerminalInput">$</label>
          <input id="nxTerminalInput" maxlength="${MAX_INPUT}" spellcheck="false" autocapitalize="off" autocomplete="off" placeholder="Type help…">
          <button class="primary small" type="submit">Run</button>
        </form>
        <div class="nx-terminal-shortcuts">
          <button class="action" type="button" data-nx-terminal="help">Help</button>
          <button class="action" type="button" data-nx-terminal="status">Status</button>
          <button class="action" type="button" data-nx-terminal="modules">Modules</button>
          <button class="action" type="button" data-nx-terminal="data">Data</button>
          <button class="action" type="button" data-nx-terminal="clear">Clear</button>
        </div>
        <p class="hint">This console only reads REVOX STUDIOS local data and browser-provided information. It cannot run Termux, Android shell, root, ADB, or arbitrary scripts.</p>
      </div>
    `, 'REVOX STUDIOS · EDUCATIONAL TOOL');

    const form = document.getElementById('nxTerminalForm');
    const input = document.getElementById('nxTerminalInput');
    const output = document.getElementById('nxTerminalOutput');
    if (!form || !input || !output) return;
    const history = [];
    let historyIndex = 0;
    const append = text => {
      const current = output.textContent || '';
      output.textContent = `${current.replace(/\n\$ _$/, '')}\n${text}\n$ _`.slice(-MAX_OUTPUT);
      output.scrollTop = output.scrollHeight;
    };
    const run = async raw => {
      const line = String(raw ?? '').trim();
      if (!line) return;
      if (line.length > MAX_INPUT) { append(`Input is limited to ${MAX_INPUT} characters.`); return; }
      history.push(line);
      if (history.length > 30) history.shift();
      historyIndex = history.length;
      const result = await execute(line, history);
      if (result.clear) {
        output.textContent = 'REVOX STUDIOS TERMINAL · SCREEN CLEARED\n$ _';
        return;
      }
      append(`> ${line}\n${result.output}`);
    };
    form.addEventListener('submit', event => {
      event.preventDefault();
      const line = input.value;
      input.value = '';
      void run(line);
    });
    input.addEventListener('keydown', event => {
      if (event.key === 'ArrowUp') {
        event.preventDefault();
        historyIndex = Math.max(0, historyIndex - 1);
        input.value = history[historyIndex] || '';
      } else if (event.key === 'ArrowDown') {
        event.preventDefault();
        historyIndex = Math.min(history.length, historyIndex + 1);
        input.value = history[historyIndex] || '';
      }
    });
    document.querySelectorAll('[data-nx-terminal]').forEach(button => {
      button.addEventListener('click', () => { void run(button.dataset.nxTerminal); });
    });
    input.focus();
  };
})();
