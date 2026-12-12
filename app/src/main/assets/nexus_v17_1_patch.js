/* REVOX STUDIOS V17.1 — interaction repairs, command palette, activity feed and local achievements. */
(() => {
  'use strict';
  const $ = (s, r=document) => r.querySelector(s);
  const safeRead = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback; } catch { return fallback; } };
  const safeWrite = (key, value) => { try { localStorage.setItem(key, JSON.stringify(value)); return true; } catch { return false; } };
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const shell = $('#nx17Shell');
  if (!shell || shell.dataset.v171Ready === '1') return;
  shell.dataset.v171Ready = '1';

  // Make every advertised shortcut resolve to a real action or a clear explanation.
  const openModule = id => {
    if (window.modules && typeof window.modules[id] === 'function') { window.modules[id](); return true; }
    if (typeof window.modal === 'function') {
      window.modal('FEATURE INFORMATION', `<p class="hint">${esc(id)} is not included as an executable feature in this build. No fake action was performed.</p>`, 'REVOX STUDIOS');
    }
    return false;
  };
  const showSettings = () => {
    if (typeof window.modal !== 'function') return;
    window.modal('NEXUS SETTINGS', `
      <section class="toolbox"><h3>Workspace preferences</h3>
      <p class="hint">Choose how the local workspace looks and behaves.</p>
      <label class="nx16-label">Visual intensity</label><select class="field" id="nx171Intensity"><option value="balanced">Balanced (recommended)</option><option value="vivid">Vivid neon</option><option value="calm">Calm / low motion</option></select>
      <div class="nx16-actions"><button class="primary" id="nx171SaveSettings">Save preferences</button><button class="action" id="nx171PaletteOpen">Open command palette</button></div><p class="hint" id="nx171SettingsStatus" aria-live="polite">Preferences stay on this device.</p></section>
      <section class="toolbox"><h3>About this workspace</h3><p class="hint">REVOX STUDIOS V19.0 · Digital Twin and network intelligence workspace. Cloud AI, online analytics and APK/AAB builds require separately configured services or Android build tools.</p></section>`, 'PERSONALIZATION');
    const saved = safeRead('nx171_preferences', {intensity:'balanced'});
    const select = $('#nx171Intensity'); if (select) select.value = saved.intensity || 'balanced';
    $('#nx171SaveSettings')?.addEventListener('click', () => {
      const intensity = $('#nx171Intensity')?.value || 'balanced';
      if(!safeWrite('nx171_preferences', {intensity})){
        $('#nx171SettingsStatus').textContent = 'Could not save. Check available device storage.';
        return;
      }
      document.body.dataset.nx171Intensity = intensity;
      document.body.classList.toggle('nx171-calm', intensity === 'calm');
      document.body.classList.toggle('nx17-alt-glow', intensity === 'vivid');
      const themeButton=$('#nx17Theme');
      if(themeButton) themeButton.setAttribute('aria-pressed', String(intensity === 'vivid'));
      $('#nx171SettingsStatus').textContent = 'Saved on this device.';
    });
    $('#nx171PaletteOpen')?.addEventListener('click', () => { $('#closeModal')?.click(); openPalette(); });
  };
  const runAction = action => {
    const map = {
      editor: 'codeWorkbench', 'new-project': 'projectManager', terminal: 'terminal', cyber: 'cyber',
      scanner: 'projectScanner', build: 'releaseCenter', fixer: 'autoFixer', extensions: 'pluginStore'
    };
    if (action === 'build') { document.querySelector('[data-page="build"]')?.click(); openModule('releaseCenter'); return; }
    if (action === 'settings') { showSettings(); return; }
    if (map[action]) { openModule(map[action]); return; }
    if (action === 'palette') { openPalette(); return; }
    if (action === 'surprise') { claimDailyReward(); return; }
  };
  // Single owner for theme changes; also wire the previously inert settings shortcut.
  $('#nx17Theme')?.addEventListener('click', () => {
    const on = document.body.classList.toggle('nx17-alt-glow');
    $('#nx17Theme').setAttribute('aria-pressed', String(on));
    $('#nx17Theme').title = on ? 'Switch to standard glow' : 'Switch to vivid glow';
  });
  $('#nx17Settings')?.addEventListener('click', showSettings);

  // Command palette: Ctrl/Cmd+K, searchable actions, Escape to close.
  const palette = document.createElement('div');
  palette.className = 'nx171-palette-backdrop'; palette.id = 'nx171Palette'; palette.hidden = true;
  palette.innerHTML = `<div class="nx171-palette" role="dialog" aria-modal="true" aria-label="Command palette"><div class="nx171-palette-head"><span>⌘</span><input id="nx171CommandSearch" type="search" placeholder="Type a command…" autocomplete="off"><kbd>ESC</kbd></div><div id="nx171CommandList" class="nx171-command-list"></div><small class="nx171-palette-foot">NEXUS COMMAND SYSTEM · LOCAL ACTIONS</small></div>`;
  document.body.append(palette);
  const commands = [
    ['Open Code Editor','editor','⌘'],['Create / manage project','new-project','▤'],['Open Terminal X','terminal','›_'],
    ['Open Cyber Lab','cyber','⬡'],['Scan project source','scanner','⌕'],['Release checklist','build','⇧'],
    ['All modules','page:modules','▦'],['Projects','page:projects','▤'],['Workspace','page:workspace','◈'],
    ['Activity history','page:activity','◷'],['Personal settings','settings','⚙'],['Daily surprise','surprise','✦']
  ];
  const commandList = $('#nx171CommandList', palette), commandSearch = $('#nx171CommandSearch', palette);
  function drawCommands(query='') {
    const q=query.trim().toLowerCase();
    const rows=commands.filter(row=>row[0].toLowerCase().includes(q));
    commandList.innerHTML=rows.length ? rows.map(([label,action,icon])=>`<button type="button" class="nx171-command" data-command="${esc(action)}"><span>${esc(icon)}</span><b>${esc(label)}</b><kbd>↵</kbd></button>`).join('') : '<p class="nx171-no-results">No matching commands.</p>';
  }
  function openPalette() { palette.hidden=false; drawCommands(commandSearch.value); setTimeout(()=>commandSearch.focus(),20); }
  function closePalette() { palette.hidden=true; }
  function executeCommand(action) { closePalette(); if(action.startsWith('page:')) { shell.querySelector(`[data-page="${action.slice(5)}"]`)?.click(); return; } runAction(action); }
  commandSearch.addEventListener('input',()=>drawCommands(commandSearch.value));
  commandList.addEventListener('click',e=>{const b=e.target.closest('[data-command]');if(b)executeCommand(b.dataset.command);});
  palette.addEventListener('click',e=>{if(e.target===palette)closePalette();});
  document.addEventListener('keydown',e=>{
    if ((e.ctrlKey||e.metaKey) && e.key.toLowerCase()==='k') { e.preventDefault(); openPalette(); }
    if (e.key==='Escape' && !palette.hidden) closePalette();
  });
  const search = $('#nx17GlobalSearch');
  if (search) {
    search.placeholder = 'ابحث في الأدوات · Ctrl K';
    search.addEventListener('input',()=>{
      const q=search.value.trim().toLowerCase();
      if(q.length>0) { shell.querySelector('[data-page="modules"]')?.click(); const filter=$('#nx17ModuleFilter'); if(filter){filter.value=q;filter.dispatchEvent(new Event('input'));} }
    });
    search.addEventListener('keydown',e=>{if(e.key==='Enter'){shell.querySelector('[data-page="modules"]')?.click();const filter=$('#nx17ModuleFilter');if(filter){filter.value=search.value;filter.dispatchEvent(new Event('input'));}}});
  }

  // Functional local daily challenge and achievement points. No account or cloud tracking.
  const overview = $('[data-view="overview"]', shell);
  if (overview && !$('#nx171Daily', overview)) {
    const card=document.createElement('section'); card.className='nx171-daily'; card.id='nx171Daily';
    card.innerHTML=`<div><small>مكافأة اليوم</small><h2>تحدّي المطوّر</h2><p id="nx171MissionText">أنجز إجراءً واحداً في مساحة العمل اليوم لتكسب نقاط خبرة محلية.</p><span id="nx171RewardStatus">المكافأة · +25 نقطة</span></div><div class="nx171-reward"><b id="nx171Xp">0</b><small>نقاط الخبرة</small><button type="button" id="nx171Claim">استلم مكافأة اليوم ✦</button></div>`;
    const launchGrid=$('.nx17-launch-grid',overview); if(launchGrid) launchGrid.insertAdjacentElement('afterend',card); else overview.append(card);
  }
  const now = new Date();
  const today = [now.getFullYear(), String(now.getMonth()+1).padStart(2,'0'), String(now.getDate()).padStart(2,'0')].join('-');
  let reward = safeRead('nx171_reward', {day:'',xp:0});
  if (!reward || typeof reward !== 'object') reward={day:'',xp:0};
  if($('#nx171Xp')) $('#nx171Xp').textContent=String(Math.max(0,Number(reward.xp)||0));
  const claimButton=$('#nx171Claim');
  if (reward.day===today && claimButton) { claimButton.disabled=true; claimButton.textContent='تم الاستلام ✓'; $('#nx171RewardStatus').textContent='تم استلام مكافأة اليوم'; }
  function claimDailyReward() {
    reward=safeRead('nx171_reward',{day:'',xp:0});
    if(reward.day===today){ if(typeof window.modal==='function')window.modal('مكافأة اليوم','<p class="hint">استلمت مكافأة اليوم بالفعل. عد غداً لتحدٍّ جديد.</p>','مكافآت ريفوكس');return; }
    reward={day:today,xp:(Math.max(0,Number(reward.xp)||0)+25)};
    if(!safeWrite('nx171_reward',reward)){if(typeof window.modal==='function')window.modal('STORAGE FULL','<p class="hint">Could not save the reward. Free some local storage and try again.</p>','REVOX CORE');return;}
    $('#nx171Xp').textContent=String(reward.xp); if(claimButton){claimButton.disabled=true;claimButton.textContent='تم الاستلام ✓';}
    $('#nx171RewardStatus').textContent='تم استلام مكافأة اليوم';
    if(typeof window.modal==='function')window.modal('NEXUS DAILY DROP','<p class="good">+25 XP added to your local developer profile.</p><p class="hint">Your progress stays on this device.</p>','ACHIEVEMENT UNLOCKED');
  }
  claimButton?.addEventListener('click',claimDailyReward);

  // Add the V17.1 feed beside (never instead of) the original V16 activity section.
  const activityMount=$('#nx17ActivityMount');
  let activityFeed=$('#nx171ActivityFeed', activityMount || document);
  if(activityMount && !activityFeed){
    activityFeed=document.createElement('div');
    activityFeed.id='nx171ActivityFeed';
    activityFeed.className='nx171-activity-feed';
    const originalActivity=$('#activity',activityMount);
    if(originalActivity) originalActivity.insertAdjacentElement('afterend',activityFeed);
    else activityMount.append(activityFeed);
  }
  function renderActivity(){
    if(!activityFeed)return;
    const rows=safeRead('nx15_usage',[]);
    const valid=Array.isArray(rows)?rows.slice(0,40):[];
    activityFeed.innerHTML=valid.length?`<h3>Recent local module activity</h3><div class="nx171-activity-list">${valid.map(row=>`<article><span>◷</span><div><b>${esc(row.name||row.type||'Workspace activity')}</b><small>${esc(row.type||'event')} · ${row.at?new Date(row.at).toLocaleString():'Time unavailable'}</small></div></article>`).join('')}</div>`:'<div class="nx171-empty"><b>لا يوجد نشاط مسجّل بعد</b><p>افتح أي أداة ليظهر نشاطها المحلي هنا.</p></div>';
  }
  const activityNav=shell.querySelector('[data-page="activity"]');
  activityNav?.addEventListener('click',()=>setTimeout(renderActivity,0));
  renderActivity();

  // Restore selected visual preference and provide a low-motion mode for modest devices.
  const prefs=safeRead('nx171_preferences',{intensity:'balanced'});
  const initialIntensity=['balanced','vivid','calm'].includes(prefs.intensity)?prefs.intensity:'balanced';
  document.body.dataset.nx171Intensity=initialIntensity;
  document.body.classList.toggle('nx171-calm', initialIntensity==='calm');
  document.body.classList.toggle('nx17-alt-glow', initialIntensity==='vivid');
  $('#nx17Theme')?.setAttribute('aria-pressed', String(initialIntensity==='vivid'));
  document.addEventListener('click',e=>{
    const btn=e.target.closest('[data-action]');
    if(!btn || !shell.contains(btn))return;
    const action=btn.dataset.action;
    if(['editor','new-project','terminal','cyber','scanner','build','fixer','extensions','settings','palette','surprise'].includes(action)){
      e.preventDefault(); e.stopImmediatePropagation();
      runAction(action);
    }
  }, true);
})();
