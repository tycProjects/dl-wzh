/* REVOX STUDIOS 12.1 — Daily Pulse and retention-focused workspace upgrade. */
(() => {
  'use strict';
  const $ = (s, root = document) => root.querySelector(s);
  const $$ = (s, root = document) => [...root.querySelectorAll(s)];

  // Clearer, consistent English labels and version metadata.
  const title = $('title');
  if (title) title.textContent = 'REVOX STUDIOS 12.1 — Daily Pulse';
  const brandVersion = $('.brand sup');
  if (brandVersion) brandVersion.textContent = 'V12.1';
  const footerVersion = $('footer span:last-child');
  if (footerVersion) footerVersion.textContent = 'V12.1';
  $$('.version').forEach(el => el.textContent = 'BUILD 12.1');
  const heroDescription = $('.hero > p');
  if (heroDescription) heroDescription.textContent = 'A smarter digital workspace for productivity, creativity, gaming, and development.';
  const status = $('.stats div:first-child b');
  if (status) status.textContent = '● All local tools ready';

  // Professional Developer Workbench: practical local-only tools, no fake system access.
  if (typeof modules !== 'undefined') {
    modules.devworkbench = function () {
      const storeKey = 'nx2_devworkbench_projects';
      const readProjects = () => { try { const v = JSON.parse(localStorage.getItem(storeKey) || '[]'); return Array.isArray(v) ? v : []; } catch { return []; } };
      const saveProjects = value => localStorage.setItem(storeKey, JSON.stringify(value.slice(0, 100)));
      const copyText = async value => { try { await navigator.clipboard.writeText(value); return true; } catch { return false; } };
      modal('Developer Workbench', `
        <div class="devwb-hero"><div><span class="devwb-kicker">NEXUS ENGINEERING SUITE</span><h3>Build. Inspect. Organize.</h3><p>Practical tools for everyday development workflows. Everything in this workbench runs locally in your browser.</p></div><div class="devwb-orb">RX</div></div>
        <div class="devwb-tabs" role="tablist"><button class="selected" data-wb-tab="projects">Projects</button><button data-wb-tab="json">JSON Lab</button><button data-wb-tab="review">Code Review</button><button data-wb-tab="colors">CSS Tokens</button></div>
        <section class="devwb-pane active" data-wb-pane="projects">
          <div class="toolbox"><div class="devwb-heading"><div><h3>Project Registry</h3><p>Track project goals, versions, and current status.</p></div><span class="chip" id="wbProjectCount">0 projects</span></div><input class="field" id="wbProjectName" maxlength="70" placeholder="Project name"><div class="devwb-fields"><input class="field" id="wbProjectVersion" maxlength="20" placeholder="Version · e.g. 1.0.0"><select class="field" id="wbProjectStatus"><option>Planning</option><option>In development</option><option>Testing</option><option>Released</option><option>Paused</option></select></div><textarea class="field" id="wbProjectDesc" rows="2" maxlength="400" placeholder="Project goal or short description"></textarea><button class="primary small" id="wbProjectAdd">＋ Register Project</button><div id="wbProjectList" class="devwb-projects"></div><button class="action" id="wbExportProjects">Export Project Registry (.json)</button></div>
          <div class="toolbox"><h3>Engineering Workflow</h3><div class="devwb-checks">${['Define the project goal and scope','Keep source files organized','Validate inputs and handle errors','Test on a real target device','Review permissions and privacy','Create a versioned backup before release'].map((x,i)=>`<label><input type="checkbox" data-wb-check="${i}"><span>${x}</span></label>`).join('')}</div><p class="hint" id="wbChecklistCount">0 of 6 completed</p></div>
        </section>
        <section class="devwb-pane" data-wb-pane="json" hidden><div class="toolbox"><h3>JSON Formatter & Validator</h3><p class="hint">Format, minify, or validate JSON locally. Invalid input is reported with a readable error.</p><textarea class="field devwb-code" id="wbJsonInput" spellcheck="false" rows="9" placeholder='{"app":"REVOX STUDIOS","version":"11.3"}'></textarea><div class="devwb-actions"><button class="primary small" id="wbJsonFormat">Format JSON</button><button class="action" id="wbJsonMinify">Minify</button><button class="action" id="wbJsonValidate">Validate</button><button class="action" id="wbJsonCopy">Copy Result</button></div><pre class="devwb-output" id="wbJsonOutput" aria-live="polite">Ready. Paste JSON to begin.</pre></div></section>
        <section class="devwb-pane" data-wb-pane="review" hidden><div class="toolbox"><h3>Static Code Review</h3><p class="hint">A lightweight text scan for common maintenance issues. It does not execute code or replace a real compiler, linter, or security audit.</p><select class="field" id="wbReviewType"><option value="js">JavaScript</option><option value="html">HTML</option><option value="css">CSS</option><option value="text">General source text</option></select><textarea class="field devwb-code" id="wbReviewInput" spellcheck="false" rows="9" placeholder="Paste a source file or code snippet..."></textarea><button class="primary small" id="wbRunReview">Run Static Review</button><div class="devwb-review" id="wbReviewOutput"><p class="hint">Review results will appear here.</p></div></div></section>
        <section class="devwb-pane" data-wb-pane="colors" hidden><div class="toolbox"><h3>CSS Design Tokens</h3><p class="hint">Create a reusable color system and copy the CSS variables into your project.</p><div class="devwb-color-grid"><label>Primary <input type="color" id="wbColorA" value="#00e5ff"></label><label>Accent <input type="color" id="wbColorB" value="#9b5cff"></label><label>Surface <input type="color" id="wbColorC" value="#111827"></label><label>Text <input type="color" id="wbColorD" value="#edf4ff"></label></div><div class="devwb-swatch" id="wbSwatch"><b>NEXUS DESIGN SYSTEM</b><span>Preview your selected design tokens</span></div><pre class="devwb-output" id="wbCssOutput"></pre><div class="devwb-actions"><button class="primary small" id="wbCopyCss">Copy CSS Tokens</button><button class="action" id="wbResetColors">Reset Palette</button></div></div></section>
        <div class="devwb-footnote">LOCAL WORKSPACE · No code is uploaded · Review generated output before using it in production.</div>
      `, 'PROFESSIONAL TOOLCHAIN');

      const tabs = [...document.querySelectorAll('[data-wb-tab]')], panes = [...document.querySelectorAll('[data-wb-pane]')];
      tabs.forEach(tab => tab.onclick = () => { tabs.forEach(x => x.classList.toggle('selected', x === tab)); panes.forEach(x => { const active = x.dataset.wbPane === tab.dataset.wbTab; x.hidden = !active; x.classList.toggle('active', active); }); });
      const drawProjects = () => { const items = readProjects(); const list = $('#wbProjectList'); $('#wbProjectCount').textContent = `${items.length} project${items.length === 1 ? '' : 's'}`; list.innerHTML = items.map((x,i) => `<article class="devwb-project"><div><b>${esc(x.name)}</b><small>v${esc(x.version || '0.1.0')} · ${esc(x.status)}</small><p>${esc(x.description || 'No description added.')}</p></div><button class="action danger" data-wb-delete="${i}">Remove</button></article>`).join('') || '<p class="empty">No projects registered yet.</p>'; list.querySelectorAll('[data-wb-delete]').forEach(b => b.onclick = () => { const a=readProjects(); a.splice(Number(b.dataset.wbDelete),1); saveProjects(a); drawProjects(); if(typeof log==='function')log('Removed a Developer Workbench project'); }); };
      $('#wbProjectAdd').onclick = () => { const name=$('#wbProjectName').value.trim(); if(!name){$('#wbProjectName').focus();return;} const a=readProjects(); if(a.some(x=>x.name.toLowerCase()===name.toLowerCase())){alert('A project with this name already exists.');return;} a.unshift({name,version:$('#wbProjectVersion').value.trim()||'0.1.0',status:$('#wbProjectStatus').value,description:$('#wbProjectDesc').value.trim(),createdAt:new Date().toISOString()});saveProjects(a);$('#wbProjectName').value='';$('#wbProjectVersion').value='';$('#wbProjectDesc').value='';drawProjects();if(typeof log==='function')log('Registered project: '+name); };
      $('#wbExportProjects').onclick = () => { const blob=new Blob([JSON.stringify({format:'NEXUS-X-PROJECT-REGISTRY',version:1,projects:readProjects()},null,2)],{type:'application/json'});const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download='nexus-x-project-registry.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000); };
      document.querySelectorAll('[data-wb-check]').forEach(x=>x.onchange=()=>{$('#wbChecklistCount').textContent=`${document.querySelectorAll('[data-wb-check]:checked').length} of 6 completed`;});drawProjects();

      const jsonInput=$('#wbJsonInput'), jsonOutput=$('#wbJsonOutput');
      const parseJson=()=>{try{return {ok:true,value:JSON.parse(jsonInput.value)}}catch(e){return {ok:false,error:e.message}}};
      $('#wbJsonFormat').onclick=()=>{const r=parseJson();jsonOutput.textContent=r.ok?JSON.stringify(r.value,null,2):'Invalid JSON: '+r.error;jsonOutput.className='devwb-output '+(r.ok?'good':'warning');};
      $('#wbJsonMinify').onclick=()=>{const r=parseJson();jsonOutput.textContent=r.ok?JSON.stringify(r.value):'Invalid JSON: '+r.error;jsonOutput.className='devwb-output '+(r.ok?'good':'warning');};
      $('#wbJsonValidate').onclick=()=>{const r=parseJson();jsonOutput.textContent=r.ok?'✓ Valid JSON. Root type: '+(Array.isArray(r.value)?'array':r.value===null?'null':typeof r.value):'✕ Invalid JSON: '+r.error;jsonOutput.className='devwb-output '+(r.ok?'good':'warning');};
      $('#wbJsonCopy').onclick=async()=>{const ok=await copyText(jsonOutput.textContent);$('#wbJsonCopy').textContent=ok?'Copied':'Copy unavailable';};

      $('#wbRunReview').onclick=()=>{const code=$('#wbReviewInput').value,type=$('#wbReviewType').value,findings=[];const add=(level,title,detail)=>findings.push({level,title,detail});if(!code.trim())add('warning','No source provided','Paste source text before running the review.');else{
        if(/TODO|FIXME|XXX/.test(code))add('info','Pending markers found','Search for TODO, FIXME, or XXX comments before release.');
        if(/console\.(log|debug)\s*\(/.test(code))add('info','Debug logging detected','Review console output and remove sensitive or unnecessary logs from production builds.');
        if(/https?:\/\//i.test(code))add('info','External URL detected','Confirm that each external endpoint is expected and documented.');
        if(type==='js'){if(/\beval\s*\(/.test(code))add('warning','Dynamic evaluation detected','Avoid evaluating text as code; prefer explicit, validated data handling.');if(/document\.write\s*\(/.test(code))add('warning','document.write detected','Consider safer DOM methods for maintainability.');if(!/\b(strict|use strict)\b/.test(code))add('info','Strict mode not detected','Consider enabling strict mode in classic JavaScript files.');}
        if(type==='html'){if(!/<meta\s+name=["']viewport/i.test(code))add('warning','Viewport metadata missing','Check responsive viewport configuration.');if(/\son\w+\s*=\s*["']/i.test(code))add('info','Inline event handler found','Consider registering event listeners from a script for easier maintenance.');if(!/<title\b/i.test(code))add('warning','Page title missing','Add a descriptive title element.');}
        if(type==='css'){if(/!important/g.test(code))add('info','!important usage found','Check whether specificity or component structure can solve the same issue.');if((code.match(/\{/g)||[]).length!==(code.match(/\}/g)||[]).length)add('warning','Possible unmatched braces','Check CSS block opening and closing braces.');}
        if(!findings.length)add('good','No basic review flags','The simple text checks found no common markers. This is not proof that the code is bug-free or secure.');
      }$('#wbReviewOutput').innerHTML=findings.map(x=>`<div class="devwb-finding ${x.level}"><b>${esc(x.title)}</b><p>${esc(x.detail)}</p></div>`).join('');};

      const colorIds=['wbColorA','wbColorB','wbColorC','wbColorD'];const updatePalette=()=>{const [a,b,c,d]=colorIds.map(id=>$('#'+id).value);$('#wbSwatch').style.background=`linear-gradient(120deg,${c},${a}55,${b}55)`;$('#wbSwatch').style.color=d;$('#wbSwatch').style.borderColor=a;$('#wbCssOutput').textContent=`:root {\n  --nx-primary: ${a};\n  --nx-accent: ${b};\n  --nx-surface: ${c};\n  --nx-text: ${d};\n}`;};colorIds.forEach(id=>$('#'+id).oninput=updatePalette);updatePalette();
      $('#wbCopyCss').onclick=async()=>{const ok=await copyText($('#wbCssOutput').textContent);$('#wbCopyCss').textContent=ok?'Copied':'Copy unavailable';};$('#wbResetColors').onclick=()=>{['#00e5ff','#9b5cff','#111827','#edf4ff'].forEach((v,i)=>$('#'+colorIds[i]).value=v);updatePalette();};
    };
  }
  const devGrid = $('.modules');
  if (devGrid && !devGrid.querySelector('[data-module="devworkbench"]')) {
    const card=document.createElement('article');card.className='module';card.dataset.module='devworkbench';card.innerHTML='<div class="module-icon orange">⌘</div><div><h3>Developer Workbench</h3><p>Project registry, JSON lab, static code review, and CSS design tokens.</p><small>Engineering Suite</small></div><button class="arrow" type="button">←</button>';card.onclick=()=>modules.devworkbench();devGrid.append(card);
  }
  const searchButton=$('#quickSearch');
  if(searchButton) searchButton.onclick=()=>{modal('Search REVOX STUDIOS',`<input class="searchbox" id="wbSearch" placeholder="Search tools and modules..."><div class="toolbox" id="wbSearchResults"></div>`);const items=[['Developer Workbench','devworkbench'],['Code Lab','code'],['APK Studio','apk'],['Terminal X','terminal'],['File Intelligence','files'],['Game Center','games'],['Addon Forge','addons'],['Tasks','tasks'],['Notes','notes'],['Focus Reactor','focus'],['Habit Matrix','habits'],['Secret Room','vault'],['Core Scanner','diagnostics'],['Jailbreak & Root Lab','jailbreak'],['Privacy Center','privacy'],['Statistics','stats']];const draw=()=>{const term=$('#wbSearch').value.trim().toLowerCase();$('#wbSearchResults').innerHTML=items.filter(x=>(x[0]+' '+x[1]).toLowerCase().includes(term)).map(x=>`<button class="action" data-wb-search="${x[1]}">${x[0]}</button>`).join('')||'<p class="empty">No tools found.</p>';document.querySelectorAll('[data-wb-search]').forEach(b=>b.onclick=()=>{const id=b.dataset.wbSearch;close();modules[id]?.();});};$('#wbSearch').oninput=draw;draw();$('#wbSearch').focus();};

  // Group every module into predictable categories without changing module IDs or handlers.
  const grid = $('.modules');
  if (grid && !grid.dataset.organized) {
    const groups = [
      { title: '01 · Productivity', note: 'Plan your day and keep your progress in one place.', ids: ['tasks','habits','focus','notes','stats','missions'] },
      { title: '02 · Gaming', note: 'Keep your game library, sessions, and challenges organized.', ids: ['games','arcade'] },
      { title: '03 · Developer Studio', note: 'Build ideas, inspect app projects, and experiment with code.', ids: ['devworkbench','apk','code','terminal','addons'] },
      { title: '04 · Files & Privacy', note: 'Review local files, backups, diagnostics, and privacy information.', ids: ['files','diagnostics','jailbreak','privacy','settings'] },
      { title: '05 · Discovery', note: 'Find hidden NEXUS discoveries and collect badges.', ids: ['vault'] }
    ];
    const cards = new Map($$('.module[data-module]', grid).map(card => [card.dataset.module, card]));
    grid.replaceChildren();
    for (const group of groups) {
      const section = document.createElement('section');
      section.className = 'module-group';
      const heading = document.createElement('div');
      heading.className = 'module-group-heading';
      heading.innerHTML = `<div><h3>${group.title}</h3><p>${group.note}</p></div><span>${group.ids.filter(id => cards.has(id)).length} TOOLS</span>`;
      const list = document.createElement('div');
      list.className = 'module-group-grid';
      for (const id of group.ids) if (cards.has(id)) list.append(cards.get(id));
      section.append(heading, list);
      grid.append(section);
    }
    // Keep any future module visible rather than silently dropping it.
    const known = new Set(groups.flatMap(g => g.ids));
    const extras = [...cards.entries()].filter(([id]) => !known.has(id)).map(([, card]) => card);
    if (extras.length) {
      const section = document.createElement('section');
      section.className = 'module-group';
      section.innerHTML = '<div class="module-group-heading"><div><h3>06 · More Tools</h3><p>Additional workspace modules.</p></div></div>';
      const list = document.createElement('div'); list.className = 'module-group-grid'; extras.forEach(card => list.append(card)); section.append(list); grid.append(section);
    }
    grid.dataset.organized = 'true';
  }

  // Replace the old single-button easter egg with a persistent, validated discovery collection.
  if (typeof modules !== 'undefined') {
    modules.vault = function () {
      const discoveries = [
        { code: 'NX-ORIGIN-02', name: 'Core Explorer', clue: 'The first identity of NEXUS: NX + ORIGIN + 02.' },
        { code: 'NX-ARCHIVE-07', name: 'Archive Keeper', clue: 'A good workspace keeps a record. Think of the place where old files are stored.' },
        { code: 'NX-PULSE-11', name: 'Pulse Finder', clue: 'Look for the heartbeat of the interface: the living system pulse.' }
      ];
      const read = () => { try { const value = JSON.parse(localStorage.getItem('nx2_secrets') || '[]'); return Array.isArray(value) ? value : []; } catch { return []; } };
      const save = values => localStorage.setItem('nx2_secrets', JSON.stringify([...new Set(values)]));
      const draw = () => {
        const found = read();
        const list = $('#secretCollection');
        const count = $('#secretCount');
        const progress = $('#secretProgress');
        if (count) count.textContent = `${found.length} / ${discoveries.length} discovered`;
        if (progress) progress.style.width = `${Math.min(100, found.length / discoveries.length * 100)}%`;
        if (list) list.innerHTML = discoveries.map(item => {
          const unlocked = found.includes(item.code);
          return `<div class="secret-discovery ${unlocked ? 'unlocked' : ''}"><span class="secret-mark">${unlocked ? '✦' : '◇'}</span><div><b>${item.name}</b><small>${unlocked ? item.code : 'Not discovered yet'}</small></div><strong>${unlocked ? 'UNLOCKED' : 'LOCKED'}</strong></div>`;
        }).join('');
      };
      modal('Secret Room · Discovery Archive', `
        <div class="secret secret-intro"><div class="secret-emblem">✦</div><h3>Welcome to the hidden archive</h3><p>Three discoveries are waiting inside NEXUS. Read each clue, enter a discovery code, and collect its badge.</p><p class="hint">These are in-app achievements, not password protection or a secure password vault. Your collection is stored locally on this device.</p></div>
        <div class="toolbox"><div class="section-head"><h3>Discovery Progress</h3><span class="chip" id="secretCount">0 / 3 discovered</span></div><div class="v8-progress"><span id="secretProgress"></span></div><div id="secretCollection"></div></div>
        <div class="toolbox"><h3>Enter a Discovery Code</h3><input class="field" id="secretCodeInput" maxlength="24" autocomplete="off" autocapitalize="characters" placeholder="NX-XXXXXX-00"><button class="primary" id="secretUnlock">Unlock Discovery</button><p class="hint" id="secretFeedback" aria-live="polite">Codes are case-insensitive. Spaces are ignored.</p></div>
        <div class="toolbox"><h3>Clue Board</h3>${discoveries.map((item,i)=>`<div class="secret-clue"><b>Clue ${i+1}</b><p>${item.clue}</p></div>`).join('')}</div>
      `, 'NEXUS DISCOVERY SYSTEM');
      draw();
      $('#secretUnlock').onclick = () => {
        const entered = $('#secretCodeInput').value.toUpperCase().replace(/\s+/g, '');
        const match = discoveries.find(item => item.code === entered);
        const feedback = $('#secretFeedback');
        if (!match) { feedback.textContent = 'Code not recognized. Check the clues and try again.'; feedback.className = 'hint warning'; return; }
        const found = read();
        if (found.includes(match.code)) { feedback.textContent = `Already unlocked: ${match.name}.`; feedback.className = 'hint good'; return; }
        found.push(match.code); save(found); draw();
        feedback.textContent = `Discovery unlocked: ${match.name}. Badge added to your collection!`;
        feedback.className = 'hint good';
        if (typeof log === 'function') log(`Secret discovered: ${match.name}`);
      };
      $('#secretCodeInput').addEventListener('keydown', event => { if (event.key === 'Enter') $('#secretUnlock').click(); });
    };
  }

  // Make modal interactions and small screens more predictable.
  const modalClose = $('#closeModal');
  if (modalClose) modalClose.setAttribute('aria-label', 'Close dialog');
  $$('.module').forEach(card => { card.setAttribute('tabindex', '0'); card.setAttribute('role', 'button'); card.addEventListener('keydown', event => { if ((event.key === 'Enter' || event.key === ' ') && event.target === card) { event.preventDefault(); card.click(); } }); });


  // V11.3: file inspection with bounded reads and safe DOM text rendering.
  modules.files = function(){
    modal('File Intelligence · Local Inspector', `
      <div class="toolbox"><h3>Select files</h3><p class="hint">Metadata is read locally. Text previews are limited to 1 MB and SHA-256 hashing to 25 MB to avoid excessive memory use on phones.</p>
      <input class="field" id="nxFilePick112" type="file" multiple>
      <div id="nxFileSummary112" class="hint" aria-live="polite">No files selected.</div><div id="nxFileList112"></div></div>
      <div class="toolbox"><div class="section-head"><h3>Preview / Hash</h3><span class="chip" id="nxFileActionLabel112">Local only</span></div><pre id="nxFileOutput112" class="reportbox">Choose a file and select Preview or SHA-256.</pre></div>
      <p class="hint">A hash only helps compare file identity; it does not certify that a file is safe. Archives and APKs are not extracted or installed.</p>
    `);
    const pick=document.getElementById('nxFilePick112'),list=document.getElementById('nxFileList112'),summary=document.getElementById('nxFileSummary112'),output=document.getElementById('nxFileOutput112'),label=document.getElementById('nxFileActionLabel112');
    const maxPreview=1024*1024,maxHash=25*1024*1024;
    const sizeText=n=>n<1024?`${n} B`:n<1048576?`${(n/1024).toFixed(1)} KB`:`${(n/1048576).toFixed(2)} MB`;
    const extension=name=>{const i=name.lastIndexOf('.');return i>0?name.slice(i+1).toUpperCase():'NO EXTENSION';};
    pick.onchange=()=>{
      const files=[...(pick.files||[])];list.replaceChildren();summary.textContent=`${files.length} file${files.length===1?'':'s'} selected · ${sizeText(files.reduce((n,f)=>n+f.size,0))} total`;
      for(const file of files){
        const row=document.createElement('article');row.className='logitem';
        const info=document.createElement('span');info.textContent=`${file.name} · ${file.type||'Unknown MIME'} · ${extension(file.name)}`;
        const meta=document.createElement('small');meta.textContent=`${sizeText(file.size)} · Modified ${file.lastModified?new Date(file.lastModified).toLocaleString():'unknown'}`;info.append(document.createElement('br'),meta);
        const actions=document.createElement('div');
        const canText=file.size<=maxPreview&&/\.(txt|json|html|css|js|md|xml|csv|log|kt|java|py)$/i.test(file.name);
        const preview=document.createElement('button');preview.type='button';preview.className='action';preview.textContent='Preview';preview.disabled=!canText;
        preview.title=canText?'Read a small text file locally':'Preview supports text files up to 1 MB';
        preview.onclick=async()=>{try{output.textContent=await file.text();label.textContent='Text preview';}catch{output.textContent='Could not read this file.';}};
        const hash=document.createElement('button');hash.type='button';hash.className='action';hash.textContent='SHA-256';hash.disabled=file.size>maxHash||!(window.crypto&&window.crypto.subtle);
        hash.title=hash.disabled?(file.size>maxHash?'Hash limit is 25 MB':'Secure hashing is unavailable in this browser context'):'Calculate SHA-256';
        hash.onclick=async()=>{try{label.textContent='Calculating…';const digest=await window.crypto.subtle.digest('SHA-256',await file.arrayBuffer());output.textContent=[...new Uint8Array(digest)].map(x=>x.toString(16).padStart(2,'0')).join('');label.textContent='SHA-256';}catch{output.textContent='Hash calculation failed in this browser context.';label.textContent='Unavailable';}};
        actions.append(preview,hash);row.append(info,actions);list.append(row);
      }
      if(files.length)log(`Inspected ${files.length} local file(s)`);else output.textContent='No files selected.';
    };
  };

  // V12.1: Daily Pulse — user-owned goals, lightweight streaks, favorites and portable backup.
  if (typeof modules !== 'undefined') {
    const pulseKey = 'nx2_daily_pulse_v12';
    const localDay = (date = new Date()) => `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`;
    const readPulse = () => {
      try {
        const value = JSON.parse(localStorage.getItem(pulseKey) || '{}');
        if (!value || typeof value !== 'object' || Array.isArray(value)) return { days: {}, favorites: ['tasks','notes','focus'] };
        if (!value.days || typeof value.days !== 'object' || Array.isArray(value.days)) value.days = {};
        if (!Array.isArray(value.favorites)) value.favorites = ['tasks','notes','focus'];
        return value;
      } catch { return { days: {}, favorites: ['tasks','notes','focus'] }; }
    };
    const savePulse = data => { try { localStorage.setItem(pulseKey, JSON.stringify(data)); return true; } catch { return false; } };
    const persistPulse = data => {
      if (savePulse(data)) return true;
      const status = document.getElementById('nxPulseBackupStatus');
      if (status) status.textContent = 'Could not save changes. Storage may be full; export a backup and free some space.';
      return false;
    };
    const validDayKey = key => {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(key)) return false;
      const [year, month, day] = key.split('-').map(Number);
      const date = new Date(Date.UTC(year, month - 1, day));
      return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
    };
    const normalizePulseBackup = source => {
      if (!source || typeof source !== 'object' || Array.isArray(source) || !source.days || typeof source.days !== 'object' || Array.isArray(source.days)) throw new Error('Invalid backup data');
      const entries = Object.entries(source.days);
      if (entries.length > 3660) throw new Error('Backup contains too many daily records');
      const clean = { days: {}, favorites: [] };
      for (const [key, items] of entries) {
        if (!validDayKey(key) || !Array.isArray(items) || items.length > 20) throw new Error('Backup contains an invalid date or goal list');
        const seen = new Set();
        clean.days[key] = items.map((item, index) => {
          if (!item || typeof item.text !== 'string' || typeof item.done !== 'boolean') throw new Error('Backup contains an invalid goal');
          const text = item.text.trim().slice(0, 90);
          if (!text) throw new Error('Backup contains an empty goal');
          let id = String(item.id || `import-${key}-${index}`).slice(0, 64);
          if (seen.has(id)) id = `${id}-${index}`;
          seen.add(id);
          return { id, text, done: item.done, createdAt: typeof item.createdAt === 'string' ? item.createdAt.slice(0, 40) : '' };
        });
      }
      const allowed = ['tasks','notes','focus','games','code','files','habits','stats','devworkbench','missions','apk','addons'];
      clean.favorites = Array.isArray(source.favorites) ? [...new Set(source.favorites.filter(id => allowed.includes(id)))].slice(0, 4) : [];
      return clean;
    };
    const todayGoals = data => Array.isArray(data.days[localDay()]) ? data.days[localDay()] : [];
    const safeText = value => String(value).replace(/[&<>"']/g, ch => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
    // A streak remains active during the current day if yesterday was completed.
    // This avoids resetting a user's streak at midnight before they have had a chance to act.
    const streakCount = data => {
      let streak = 0, cursor = new Date();
      const today = data.days[localDay(cursor)] || [];
      if (!Array.isArray(today) || !today.some(goal => goal && goal.done)) cursor.setDate(cursor.getDate()-1);
      while (streak < 366) {
        const goals = data.days[localDay(cursor)] || [];
        if (!Array.isArray(goals) || !goals.some(goal => goal && goal.done)) break;
        streak++; cursor.setDate(cursor.getDate()-1);
      }
      return streak;
    };
    const weekCount = data => {
      let total = 0;
      for (let i=0;i<7;i++) { const d=new Date(); d.setDate(d.getDate()-i); const goals=data.days[localDay(d)]; if(Array.isArray(goals)) total += goals.filter(x=>x&&x.done).length; }
      return total;
    };
    const suggestions = [
      'Choose one important task and give it your attention.',
      'Save a useful idea before you forget it.',
      'Take a short break, then return with a clear next step.',
      'Make a small improvement to a project you care about.',
      'Organize one file, note, or workspace item.'
    ];
    const dailySuggestion = suggestions[Math.floor(new Date().getDate() % suggestions.length)];

    const drawHomePulse = () => {
      const host = document.getElementById('nxDailyPulseHome'); if (!host) return;
      const data=readPulse(), goals=todayGoals(data), done=goals.filter(x=>x&&x.done).length;
      host.innerHTML = `<div class="nxpulse-home-head"><div><small class="eyebrow">زخمك اليومي</small><h2>نبض اليوم</h2><p>${safeText(dailySuggestion)}</p></div><div class="nxpulse-streak">✦ <b>${streakCount(data)}</b><small>day streak</small></div></div><div class="nxpulse-progress"><span style="width:${goals.length?Math.round(done/goals.length*100):0}%"></span></div><div class="nxpulse-home-foot"><span>${done} of ${goals.length} goals complete · ${weekCount(data)} this week</span><button class="primary small" id="nxPulseOpen">Open Daily Pulse →</button></div><div class="nxpulse-favs">${data.favorites.filter(id=>typeof modules[id]==='function').slice(0,4).map(id=>`<button class="action" data-nxpulse-fav="${safeText(id)}">${safeText(({tasks:'☑ Tasks',notes:'✎ Notes',focus:'◷ Focus',games:'◈ Games',code:'{ } Code',files:'▤ Files',habits:'✧ Habits',stats:'▥ Stats',devworkbench:'⌘ Dev Workbench'})[id]||id)}</button>`).join('')}</div>`;
      document.getElementById('nxPulseOpen').onclick=()=>modules.dailypulse();
      host.querySelectorAll('[data-nxpulse-fav]').forEach(btn=>btn.onclick=()=>modules[btn.dataset.nxpulseFav]?.());
    };

    modules.dailypulse = function () {
      const data=readPulse();
      modal('Daily Pulse · Your Momentum', `
        <div class="nxpulse-hero"><div><small>ONE DAY AT A TIME</small><h3>Make today count.</h3><p>${safeText(dailySuggestion)}</p></div><div class="nxpulse-streak">✦ <b id="nxPulseStreak">${streakCount(data)}</b><small>day streak</small></div></div>
        <div class="nxpulse-stats"><div><small>Today</small><b id="nxPulseToday">0 / 0</b></div><div><small>Last 7 days</small><b id="nxPulseWeek">${weekCount(data)}</b></div><div><small>All-time goals</small><b id="nxPulseAll">0</b></div></div>
        <div class="toolbox"><div class="section-head"><h3>Today's goals</h3><span class="chip" id="nxPulsePercent">0%</span></div><div class="nxpulse-progress"><span id="nxPulseBar"></span></div><div class="nxpulse-add"><input class="field" id="nxPulseInput" maxlength="90" placeholder="Add a small goal for today…"><button class="primary small" id="nxPulseAdd">＋ Add</button></div><div id="nxPulseGoals"></div></div>
        <div class="toolbox"><div class="section-head"><h3>Quick launch favorites</h3><span class="chip">Your tools</span></div><p class="hint">Pick up to four tools you use most. Your choices stay on this device.</p><div class="nxpulse-fav-picker" id="nxPulseFavPicker"></div></div>
        <div class="toolbox"><h3>Your weekly rhythm</h3><p class="hint" id="nxPulseWeekText">Completed goals over the last seven days.</p><div class="nxpulse-week" id="nxPulseWeekBars"></div></div>
        <div class="toolbox"><h3>Keep your data</h3><p class="hint">Export a copy of your Daily Pulse goals and favorites, or restore a previously exported Pulse backup.</p><div class="nxpulse-actions"><button class="action" id="nxPulseExport">Export backup</button><label class="action nxpulse-import">Import backup<input type="file" id="nxPulseImport" accept="application/json,.json" hidden></label></div><p class="hint" id="nxPulseBackupStatus" aria-live="polite">Your data is stored locally in this browser.</p></div>
      `, 'PERSONAL PRODUCTIVITY');

      const render=()=>{
        const current=readPulse(), goals=todayGoals(current), done=goals.filter(x=>x&&x.done).length, pct=goals.length?Math.round(done/goals.length*100):0;
        $('#nxPulseStreak').textContent=streakCount(current); $('#nxPulseToday').textContent=`${done} / ${goals.length}`; $('#nxPulseWeek').textContent=weekCount(current);
        $('#nxPulseAll').textContent=Object.values(current.days).reduce((n,a)=>n+(Array.isArray(a)?a.filter(x=>x&&x.done).length:0),0);
        $('#nxPulsePercent').textContent=pct+'%'; $('#nxPulseBar').style.width=pct+'%';
        const list=$('#nxPulseGoals');
        list.innerHTML=goals.length?goals.map(goal=>`<div class="nxpulse-goal ${goal.done?'is-done':''}"><label><input type="checkbox" data-pulse-toggle="${safeText(goal.id)}" ${goal.done?'checked':''}><span>${safeText(goal.text)}</span></label><button class="nxpulse-remove" type="button" data-pulse-remove="${safeText(goal.id)}" aria-label="Remove goal">×</button></div>`).join(''):'<p class="empty">No goals yet. Add one small thing you would like to finish today.</p>';
        list.querySelectorAll('[data-pulse-toggle]').forEach(input=>input.onchange=()=>{const d=readPulse(),a=todayGoals(d),item=a.find(x=>x.id===input.dataset.pulseToggle);if(item){item.done=input.checked;d.days[localDay()]=a;if(!persistPulse(d)){render();return;}render();drawHomePulse();if(typeof log==='function')log(input.checked?'Completed a Daily Pulse goal':'Reopened a Daily Pulse goal');}});
        list.querySelectorAll('[data-pulse-remove]').forEach(button=>button.onclick=()=>{const d=readPulse();d.days[localDay()]=todayGoals(d).filter(x=>x.id!==button.dataset.pulseRemove);if(!persistPulse(d)){render();return;}render();drawHomePulse();});
        const favLabels={tasks:'Tasks',notes:'Notes',focus:'Focus Reactor',games:'Game Center',code:'Code Lab',files:'File Intelligence',habits:'Habit Matrix',stats:'Statistics',devworkbench:'Developer Workbench',missions:'Mission Control',apk:'APK Studio',addons:'Addon Forge'};
        const available=Object.keys(favLabels).filter(id=>typeof modules[id]==='function');
        $('#nxPulseFavPicker').innerHTML=available.map(id=>`<label><input type="checkbox" data-pulse-favorite="${id}" ${current.favorites.includes(id)?'checked':''}><span>${favLabels[id]}</span></label>`).join('');
        $('#nxPulseFavPicker').querySelectorAll('[data-pulse-favorite]').forEach(input=>input.onchange=()=>{const d=readPulse();let next=d.favorites.filter(id=>available.includes(id));if(input.checked&&!next.includes(input.dataset.pulseFavorite)){if(next.length>=4){input.checked=false;$('#nxPulseBackupStatus').textContent='You can select up to four favorites.';return;}next.push(input.dataset.pulseFavorite);}else if(!input.checked)next=next.filter(id=>id!==input.dataset.pulseFavorite);d.favorites=next;if(!persistPulse(d)){render();return;}drawHomePulse();});
        const bars=[];for(let i=6;i>=0;i--){const day=new Date();day.setDate(day.getDate()-i);const key=localDay(day),items=current.days[key]||[],count=Array.isArray(items)?items.filter(x=>x&&x.done).length:0;bars.push({label:day.toLocaleDateString(undefined,{weekday:'short'}),count});}
        const max=Math.max(1,...bars.map(x=>x.count));$('#nxPulseWeekBars').innerHTML=bars.map(x=>`<div class="nxpulse-day"><div class="nxpulse-bar"><span style="height:${Math.max(x.count?8:3,Math.round(x.count/max*100))}%"></span></div><b>${x.count}</b><small>${x.label}</small></div>`).join('');
      };
      $('#nxPulseAdd').onclick=()=>{const input=$('#nxPulseInput'),text=input.value.trim();if(!text){input.focus();return;}const d=readPulse(),a=todayGoals(d);if(a.length>=20){$('#nxPulseBackupStatus').textContent='Daily limit reached (20 goals).';return;}a.push({id:`g${Date.now()}${Math.random().toString(36).slice(2,6)}`,text,done:false,createdAt:new Date().toISOString()});d.days[localDay()]=a;if(!persistPulse(d))return;input.value='';render();drawHomePulse();};
      $('#nxPulseInput').onkeydown=e=>{if(e.key==='Enter')$('#nxPulseAdd').click();};
      $('#nxPulseExport').onclick=()=>{const payload={format:'NEXUS-X-DAILY-PULSE',version:1,exportedAt:new Date().toISOString(),data:readPulse()};const blob=new Blob([JSON.stringify(payload,null,2)],{type:'application/json'}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='nexus-x-daily-pulse-backup.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);$('#nxPulseBackupStatus').textContent='Backup exported. Keep it somewhere safe.';};
      $('#nxPulseImport').onchange=async e=>{
        const file=e.target.files?.[0]; if(!file)return;
        let previous;
        try {
          if(file.size>2*1024*1024) throw new Error('Backup is too large (maximum 2 MB)');
          const parsed=JSON.parse(await file.text());
          if(parsed.format!=='NEXUS-X-DAILY-PULSE'||parsed.version!==1) throw new Error('Unsupported backup format');
          const clean=normalizePulseBackup(parsed.data);
          previous=localStorage.getItem(pulseKey);
          if(!savePulse(clean)) throw new Error('Storage unavailable');
          // Verify the saved payload before reporting success; restore the old value on failure.
          const stored=JSON.parse(localStorage.getItem(pulseKey)||'null');
          if(!stored||JSON.stringify(stored)!==JSON.stringify(clean)) throw new Error('Backup verification failed');
          $('#nxPulseBackupStatus').textContent='Backup restored successfully.'; render(); drawHomePulse();
        } catch(err) {
          try { if(typeof previous!=='undefined') { if(previous===null)localStorage.removeItem(pulseKey); else localStorage.setItem(pulseKey,previous); } } catch {}
          $('#nxPulseBackupStatus').textContent='Could not import this backup: '+err.message;
        } finally { e.target.value=''; }
      };
      render();
    };

    // Add the new module card and a useful home dashboard panel without replacing existing sections.
    const moduleGrid=$('.modules');
    if(moduleGrid&&!moduleGrid.querySelector('[data-module="dailypulse"]')){
      const card=document.createElement('article');card.className='module';card.dataset.module='dailypulse';
      card.innerHTML='<div class="module-icon cyan">✦</div><div><h3>Daily Pulse</h3><p>Daily goals, momentum streak, weekly progress, favorites, and backup.</p><small>Personal Productivity</small></div><button class="arrow" type="button" aria-label="Open Daily Pulse">←</button>';
      card.onclick=()=>modules.dailypulse();moduleGrid.append(card);
    }
    const workspace=document.getElementById('workspace');
    if(workspace&&!document.getElementById('nxDailyPulseHome')){
      const section=document.createElement('section');section.className='nxpulse-home panel';section.id='nxDailyPulseHome';
      workspace.insertAdjacentElement('afterend',section);
    }
    drawHomePulse();
  }
})();
