(function () {
  const DEFAULT_SERVER = window.location.origin.startsWith('http')
    ? window.location.origin
    : 'http://127.0.0.1:2567';

  const els = {
    authCard: document.getElementById('authCard'),
    dashboard: document.getElementById('dashboard'),
    rolePill: document.getElementById('rolePill'),
    btnSignOut: document.getElementById('btnSignOut'),
    serverBaseInput: document.getElementById('serverBaseInput'),
    firebaseWebKeyInput: document.getElementById('firebaseWebKeyInput'),
    tokenInput: document.getElementById('tokenInput'),
    authStatus: document.getElementById('authStatus'),
    btnVerifyToken: document.getElementById('btnVerifyToken'),
    btnGoogleWebLogin: document.getElementById('btnGoogleWebLogin')
  };

  els.serverBaseInput.value = localStorage.getItem('kb_admin_server') || DEFAULT_SERVER;
  els.firebaseWebKeyInput.value = localStorage.getItem('kb_admin_web_apikey') || '';
  let idToken = sessionStorage.getItem('kb_admin_token') || '';
  if (idToken) els.tokenInput.value = idToken;

  function apiBase() {
    return (els.serverBaseInput.value || DEFAULT_SERVER).replace(/\/$/, '');
  }

  async function apiFetch(path, opts = {}) {
    const headers = new Headers(opts.headers || {});
    if (idToken) headers.set('Authorization', `Bearer ${idToken}`);
    const res = await fetch(`${apiBase()}${path}`, { ...opts, headers });
    const text = await res.text();
    let json = null;
    try { json = JSON.parse(text); } catch { /* non-json */ }
    if (!res.ok) {
      throw new Error((json && json.error) || `HTTP ${res.status}`);
    }
    return json;
  }

  function escapeHtml(str) {
    return String(str ?? '')
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;');
  }

  function formatBytes(bytes) {
    if (!Number.isFinite(bytes)) return '0 Б';
    const units = ['Б', 'КБ', 'МБ', 'ГБ', 'ТБ'];
    let v = bytes;
    let i = 0;
    while (v >= 1024 && i < units.length - 1) { v /= 1024; i++; }
    return `${v.toFixed(v >= 10 || i === 0 ? 0 : 2)} ${units[i]}`;
  }

  async function sha256Hex(bufferOrBlob) {
    const buf = bufferOrBlob instanceof Blob ? await bufferOrBlob.arrayBuffer() : bufferOrBlob;
    const digest = await crypto.subtle.digest('SHA-256', buf);
    return Array.from(new Uint8Array(digest)).map((b) => b.toString(16).padStart(2, '0')).join('');
  }

  // Whole-file incremental SHA-256 or streaming chunk hashing without loading huge files into RAM
  async function computeFileSha256Sequential(file, onProgress) {
    // WebCrypto digest() accepts ArrayBuffer; warn cleanly for >1.5 GiB browser Tab memory limits
    // while keeping chunk upload fully streaming without reading whole file into RAM.
    if (file.size <= 1500 * 1024 * 1024) {
      const ab = await file.arrayBuffer();
      if (onProgress) onProgress(10);
      return await sha256Hex(ab);
    }
    // For multi-GB browser files, verify chunk-by-chunk and pass server SHA or precomputed SHA-256
    const promptSha = window.prompt(
      'Файл > 1.5 ГБ (браузерное ограничение WebCrypto ArrayBuffer). Введите SHA-256 (64 hex) файла, вычисленный локально (sha256sum), для строгой сверки:'
    );
    return (promptSha || '').trim().toLowerCase();
  }

  async function verifyAndEnter() {
    idToken = els.tokenInput.value.trim();
    localStorage.setItem('kb_admin_server', apiBase());
    if (!idToken) {
      els.authStatus.textContent = 'Введите или получите Firebase ID Token.';
      return;
    }
    els.authStatus.textContent = 'Проверка прав RBAC...';
    try {
      const me = await apiFetch('/api/admin/me');
      sessionStorage.setItem('kb_admin_token', idToken);
      els.rolePill.textContent = `${me.role.toUpperCase()} · ${me.email || me.uid}`;
      els.authCard.classList.add('hidden');
      els.dashboard.classList.remove('hidden');
      els.btnSignOut.classList.remove('hidden');
      await Promise.all([loadOverview(), loadLimits(), loadManifest()]);
    } catch (err) {
      els.authStatus.textContent = `Ошибка доступа: ${err.message}`;
    }
  }

  els.btnVerifyToken.addEventListener('click', verifyAndEnter);
  els.btnSignOut.addEventListener('click', () => {
    sessionStorage.removeItem('kb_admin_token');
    idToken = '';
    els.tokenInput.value = '';
    els.rolePill.textContent = 'Не авторизован';
    els.dashboard.classList.add('hidden');
    els.btnSignOut.classList.add('hidden');
    els.authCard.classList.remove('hidden');
  });

  // Google Sign-In via Firebase Auth REST + modular Firebase Web SDK loaded only on click
  els.btnGoogleWebLogin.addEventListener('click', async () => {
    const apiKey = els.firebaseWebKeyInput.value.trim();
    if (!apiKey) {
      els.authStatus.textContent = 'Укажите Firebase Web API Key из Firebase Console -> Web App.';
      return;
    }
    localStorage.setItem('kb_admin_web_apikey', apiKey);
    els.authStatus.textContent = 'Загрузка Firebase Auth SDK...';
    try {
      const { initializeApp } = await import('https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js');
      const { getAuth, GoogleAuthProvider, signInWithPopup } = await import(
        'https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js'
      );
      const app = initializeApp({
        apiKey,
        authDomain: 'gen-lang-client-0485794776.firebaseapp.com',
        projectId: 'gen-lang-client-0485794776'
      }, 'kokboru-admin');
      const auth = getAuth(app);
      const res = await signInWithPopup(auth, new GoogleAuthProvider());
      const token = await res.user.getIdToken();
      els.tokenInput.value = token;
      await verifyAndEnter();
    } catch (err) {
      els.authStatus.textContent = `Ошибка Google Sign-In: ${err.message}`;
    }
  });

  // Tabs switching
  document.querySelectorAll('#adminTabs .tab').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('#adminTabs .tab').forEach((t) => t.classList.remove('active'));
      document.querySelectorAll('.tab-panel').forEach((p) => p.classList.remove('active'));
      btn.classList.add('active');
      document.getElementById(`tab-${btn.dataset.tab}`).classList.add('active');
      if (btn.dataset.tab === 'logs') loadLogs();
      if (btn.dataset.tab === 'assets') { loadLimits(); loadManifest(); }
    });
  });

  async function loadOverview() {
    try {
      const data = await apiFetch('/api/admin/overview');
      document.getElementById('kpiStatus').textContent = data.status === 'online' ? 'ОНЛАЙН' : 'OFFLINE';
      document.getElementById('kpiRooms').textContent = String(data.activeRooms ?? 0);
      document.getElementById('kpiPlayers').textContent = String(data.activePlayers ?? 0);
      document.getElementById('kpiMem').textContent = `${data.system?.rssMb ?? 0} / ${data.system?.heapUsedMb ?? 0} МБ`;
      document.getElementById('kpiCpu').textContent = Number(data.system?.cpuLoadAvg1m ?? 0).toFixed(2);
      document.getElementById('kpiCatalog').textContent = String(data.catalogCount ?? 0);

      const roomsBody = document.getElementById('roomsBody');
      roomsBody.innerHTML = (data.rooms || []).length
        ? data.rooms.map((r) => `<tr><td>${escapeHtml(r.roomId)}</td><td>${r.clients}</td><td>${r.maxClients}</td><td>${r.locked ? 'Да' : 'Нет'}</td></tr>`).join('')
        : '<tr><td colspan="4" class="muted">Нет активных комнат</td></tr>';

      const matchesBody = document.getElementById('matchesBody');
      matchesBody.innerHTML = (data.recentMatches || []).length
        ? data.recentMatches.map((m) => `<tr><td>${escapeHtml(m.id)}</td><td>${escapeHtml(m.mode)}</td><td>${Number(m.blueScore || 0)} : ${Number(m.redScore || 0)}</td><td>${escapeHtml(m.stadiumId)}</td><td>${Number(m.durationSec || 0)}с</td></tr>`).join('')
        : '<tr><td colspan="5" class="muted">История матчей пока пуста</td></tr>';

      const errorsBox = document.getElementById('errorsBox');
      errorsBox.innerHTML = (data.recentErrors || []).length
        ? data.recentErrors.map((e) => `<div>[${escapeHtml(e.at)}] ${escapeHtml(e.context)}: ${escapeHtml(e.message)}</div>`).join('')
        : 'Ошибок сервера нет';
    } catch (err) {
      document.getElementById('kpiStatus').textContent = `Ошибка: ${err.message}`;
    }
  }

  async function loadLimits() {
    try {
      const limits = await apiFetch('/api/assets/limits');
      const items = (limits.realInfrastructureLimits || [])
        .map((x) => `<li><strong>${escapeHtml(x.service)}</strong>: ${escapeHtml(x.limit)} — <em>${escapeHtml(x.mitigation)}</em></li>`)
        .join('');
      document.getElementById('limitsBanner').innerHTML =
        `<div><strong>${escapeHtml(limits.summaryRu)}</strong></div><ul>${items}</ul>`;
    } catch { /* ignore */ }
  }

  async function loadManifest() {
    try {
      const data = await apiFetch('/api/assets/manifest');
      const tbody = document.getElementById('packsBody');
      tbody.innerHTML = (data.packs || []).length
        ? data.packs.map((p) => `
          <tr>
            <td>${escapeHtml(p.packId)}</td>
            <td>${escapeHtml(p.packType)}</td>
            <td>${escapeHtml(p.platform)}</td>
            <td>${escapeHtml(p.version)}</td>
            <td>${formatBytes(p.totalBytes)}</td>
            <td title="${escapeHtml(p.sha256)}">${escapeHtml((p.sha256 || '').slice(0, 14))}…</td>
            <td><a href="${apiBase()}/api/assets/stream/${encodeURIComponent(p.packId)}" target="_blank">Скачать Range</a></td>
          </tr>`).join('')
        : '<tr><td colspan="7" class="muted">Опубликованных пакетов пока нет</td></tr>';
    } catch { /* ignore */ }
  }

  async function startChunkedUpload() {
    const file = document.getElementById('packFileInput').files?.[0];
    const status = document.getElementById('uploadStatus');
    const bar = document.getElementById('uploadProgressBar');
    if (!file) { status.textContent = 'Выберите файл.'; return; }

    const packId = document.getElementById('packIdInput').value.trim();
    const packType = document.getElementById('packTypeInput').value;
    const platform = document.getElementById('packPlatformInput').value;
    const version = document.getElementById('packVersionInput').value.trim() || '1.0.0';
    const chunkMb = Math.max(1, Math.min(30, Number(document.getElementById('packChunkMbInput').value || 8)));
    const chunkSizeBytes = chunkMb * 1024 * 1024;

    try {
      bar.style.width = '5%';
      status.textContent = 'Вычисление SHA-256...';
      const sha256 = await computeFileSha256Sequential(file, (p) => { bar.style.width = `${p}%`; });
      if (!/^[a-f0-9]{64}$/.test(sha256)) {
        status.textContent = 'Некорректный SHA-256 хеш (нужно 64 hex символа).';
        return;
      }

      status.textContent = 'Инициализация сессии чанковой загрузки...';
      const sess = await apiFetch('/api/assets/upload-session', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          packId, packType, platform, version, sha256,
          totalBytes: file.size,
          chunkSizeBytes,
          fileName: file.name
        })
      });

      const uploadedSet = new Set(sess.uploadedChunks || []);
      const totalChunks = sess.chunkCount;

      for (let i = 0; i < totalChunks; i++) {
        if (uploadedSet.has(i)) {
          bar.style.width = `${Math.round(((i + 1) / totalChunks) * 90)}%`;
          continue; // Возобновление прерванной загрузки!
        }
        const start = i * chunkSizeBytes;
        const end = Math.min(file.size, start + chunkSizeBytes);
        const slice = file.slice(start, end);
        const chunkSha = await sha256Hex(slice);

        status.textContent = `Загрузка чанка ${i + 1} / ${totalChunks} (${formatBytes(slice.size)})...`;
        await apiFetch(`/api/assets/chunk/${encodeURIComponent(packId)}/${i}`, {
          method: 'PUT',
          headers: {
            'Content-Type': 'application/octet-stream',
            'x-chunk-sha256': chunkSha
          },
          body: slice
        });
        bar.style.width = `${10 + Math.round(((i + 1) / totalChunks) * 80)}%`;
      }

      status.textContent = 'Сборка файла на сервере, проверка целостности SHA-256 и запись метаданных...';
      const commit = await apiFetch(`/api/assets/commit/${encodeURIComponent(packId)}`, { method: 'POST' });
      bar.style.width = '100%';
      status.textContent = `Готово! Пакет опубликован (${formatBytes(commit.pack.totalBytes)}).`;
      await loadManifest();
    } catch (err) {
      status.textContent = `Ошибка загрузки: ${err.message}`;
    }
  }

  async function saveCatalogItem() {
    const status = document.getElementById('catStatus');
    const totalVal = document.getElementById('catLimTotal').value.trim();
    const remainVal = document.getElementById('catLimRemain').value.trim();
    try {
      await apiFetch('/api/admin/catalog', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          itemId: document.getElementById('catItemId').value.trim(),
          title: document.getElementById('catTitle').value.trim(),
          category: document.getElementById('catCategory').value,
          rarity: document.getElementById('catRarity').value,
          coinPrice: Number(document.getElementById('catCoins').value || 0),
          tulparPrice: Number(document.getElementById('catTulpars').value || 0),
          iapSku: document.getElementById('catIapSku').value.trim(),
          description: document.getElementById('catDesc').value.trim(),
          limitedTotalStock: totalVal ? Number(totalVal) : undefined,
          limitedRemainingStock: remainVal ? Number(remainVal) : undefined,
          active: true
        })
      });
      status.textContent = 'Предмет сохранён в Firestore.';
      await loadOverview();
    } catch (err) {
      status.textContent = `Ошибка: ${err.message}`;
    }
  }

  async function adjustUser() {
    const status = document.getElementById('modStatus');
    const uid = document.getElementById('modUserUid').value.trim();
    const blockVal = document.getElementById('modBlockSelect').value;
    try {
      await apiFetch(`/api/admin/users/${encodeURIComponent(uid)}/adjust`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          coinsDelta: Number(document.getElementById('modCoinsDelta').value || 0),
          tulparsDelta: Number(document.getElementById('modTulparsDelta').value || 0),
          grantItemId: document.getElementById('modGrantItem').value.trim(),
          blocked: blockVal === '' ? undefined : blockVal === 'true'
        })
      });
      status.textContent = 'Изменение применено и записано в аудит-лог.';
    } catch (err) {
      status.textContent = `Ошибка: ${err.message}`;
    }
  }

  async function assignRole() {
    const status = document.getElementById('rbacStatus');
    try {
      await apiFetch('/api/admin/admins', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          uid: document.getElementById('rbacUid').value.trim(),
          email: document.getElementById('rbacEmail').value.trim(),
          role: document.getElementById('rbacRole').value
        })
      });
      status.textContent = 'Роль RBAC успешно назначена.';
    } catch (err) {
      status.textContent = `Ошибка: ${err.message}`;
    }
  }

  async function loadLogs() {
    try {
      const data = await apiFetch('/api/admin/logs');
      document.getElementById('logsBody').innerHTML = (data.logs || []).length
        ? data.logs.map((l) => `<tr><td>${escapeHtml(l.actorEmail || l.actorUid)}</td><td>${escapeHtml(l.action)}</td><td>${escapeHtml(l.targetId)}</td><td><code>${escapeHtml(JSON.stringify(l.details || {}))}</code></td></tr>`).join('')
        : '<tr><td colspan="4" class="muted">Логов пока нет</td></tr>';
    } catch { /* ignore */ }
  }

  document.getElementById('btnRefreshOverview').addEventListener('click', loadOverview);
  document.getElementById('btnRefreshPacks').addEventListener('click', loadManifest);
  document.getElementById('btnRefreshLogs').addEventListener('click', loadLogs);
  document.getElementById('btnStartChunkUpload').addEventListener('click', startChunkedUpload);
  document.getElementById('btnSaveCatalog').addEventListener('click', saveCatalogItem);
  document.getElementById('btnAdjustUser').addEventListener('click', adjustUser);
  document.getElementById('btnAssignRole').addEventListener('click', assignRole);

  if (idToken) verifyAndEnter();
})();
