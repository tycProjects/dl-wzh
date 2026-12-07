/* REVOX STUDIOS V12.1 — local runtime diagnostics and recoverable error log. */
(() => {
  'use strict';
  const LIMIT = 30;
  const events = [];
  const esc = value => String(value ?? '').replace(/[&<>"']/g, ch => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
  const add = (kind, message, source = '') => {
    events.unshift({ kind, message: String(message || 'Unknown runtime issue').slice(0, 500), source: String(source || '').slice(0, 240), at: new Date().toISOString() });
    if (events.length > LIMIT) events.length = LIMIT;
  };
  window.addEventListener('error', event => {
    add('JavaScript error', event.message, event.filename ? `${event.filename}:${event.lineno || 0}:${event.colno || 0}` : '');
  });
  window.addEventListener('unhandledrejection', event => {
    const reason = event.reason;
    add('Unhandled promise', reason && reason.message ? reason.message : String(reason));
  });

  const report = () => {
    let storage = 'Unavailable';
    try {
      const key = '__nexus_runtime_probe__';
      localStorage.setItem(key, '1');
      storage = localStorage.getItem(key) === '1' ? 'Available' : 'Read/write issue';
      localStorage.removeItem(key);
    } catch (error) { storage = `Unavailable (${error.name || 'Error'})`; }
    let storageUsage = 'Not supported';
    try {
      const estimate = navigator.storage && navigator.storage.estimate;
      if (typeof estimate === 'function') storageUsage = 'Available';
    } catch (_) {}
    let memory = 'Not exposed by this browser';
    if (performance && performance.memory && Number.isFinite(performance.memory.usedJSHeapSize)) {
      memory = `${(performance.memory.usedJSHeapSize / 1048576).toFixed(1)} MB JS heap`;
    }
    return {
      app: 'REVOX STUDIOS', version: '12.1', generatedAt: new Date().toISOString(),
      runtime: { userAgent: navigator.userAgent, language: navigator.language, platform: navigator.platform || 'Unknown', onlineFlag: navigator.onLine, visibility: document.visibilityState },
      capabilities: { localStorage: storage, storageEstimateAPI: storageUsage, fileAPI: !!window.File && !!window.Blob, indexedDB: !!window.indexedDB, cryptoSubtle: !!(window.crypto && crypto.subtle), serviceWorker: 'serviceWorker' in navigator, memory },
      recentErrors: events.slice()
    };
  };
  const render = () => {
    const rows = events.map(item => `<article class="logitem"><span><b>${esc(item.kind)}</b><br>${esc(item.message)}${item.source ? `<br><small>${esc(item.source)}</small>` : ''}</span><small>${esc(new Date(item.at).toLocaleString())}</small></article>`).join('');
    const data = report();
    const checks = Object.entries(data.capabilities).map(([name, value]) => `<div class="logitem"><span>${esc(name)}</span><b>${esc(value)}</b></div>`).join('');
    modal('Runtime Monitor — V12.1', `<div class="toolbox"><h3>Device & Browser Capabilities</h3>${checks}<p class="hint">These are browser capability checks, not a hardware benchmark or antivirus scan.</p></div><div class="toolbox"><div class="section-head"><h3>Recent Runtime Errors (${events.length}/${LIMIT})</h3><button class="textbtn" id="nxRuntimeClear">Clear</button></div><div id="nxRuntimeErrors">${rows || '<p class="empty">No runtime errors have been captured in this session.</p>'}</div></div><div class="toolbox"><button class="primary small" id="nxRuntimeExport">Export Diagnostic Report</button><button class="action" id="nxRuntimeRefresh">Refresh</button><p class="hint">The report stays on your device unless you choose to export or share it. Review it before sending because it includes browser and device details.</p></div>`);
    document.getElementById('nxRuntimeClear').onclick = () => { events.length = 0; render(); };
    document.getElementById('nxRuntimeRefresh').onclick = render;
    document.getElementById('nxRuntimeExport').onclick = () => {
      const blob = new Blob([JSON.stringify(report(), null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url; anchor.download = 'nexus-x-runtime-report.json';
      document.body.appendChild(anchor); anchor.click(); anchor.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1500);
    };
  };

  if (typeof modules === 'object' && modules && typeof modal === 'function') {
    modules.runtime = render;
    const grid = document.querySelector('.modules');
    if (grid && !grid.querySelector('[data-module="runtime"]')) {
      const card = document.createElement('article');
      card.className = 'module'; card.dataset.module = 'runtime';
      card.innerHTML = '<div class="module-icon cyan">⌁</div><div><h3>Runtime Monitor</h3><p>Inspect browser capabilities and export a local diagnostic report.</p><small>System Diagnostics</small></div><button class="arrow" type="button" aria-label="Open Runtime Monitor">←</button>';
      card.addEventListener('click', render);
      grid.appendChild(card);
      const count = grid.querySelectorAll('[data-module]').length;
      const stat = document.querySelector('.stats div:nth-child(2) b');
      const chip = document.querySelector('#modules .chip');
      if (stat) stat.textContent = `${count} modules`;
      if (chip) chip.textContent = `${count} modules`;
    }
    if (typeof log === 'function') log('Runtime Monitor initialized');
  }
  window.NexusRuntime = Object.freeze({ getReport: report, getRecentErrors: () => events.slice() });
})();
