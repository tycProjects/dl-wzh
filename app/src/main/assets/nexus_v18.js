/* REVOX STUDIOS V18.2 — functional guards and interaction repairs. */
(() => {
  'use strict';
  const modules = window.modules || (window.modules = {});
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const read = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback; } catch { return fallback; } };
  const write = (key, value) => { try { localStorage.setItem(key, JSON.stringify(value)); return true; } catch { return false; } };
  const modal = (title, body, eyebrow='REVOX STUDIOS · V18.0') => window.modal?.(title, body, eyebrow);
  const box = (title, body) => `<section class="toolbox nx18-toolbox"><h3>${title}</h3>${body}</section>`;
  const row = (label, value) => `<div class="nx18-info"><span>${label}</span><b>${value}</b></div>`;

  modules.deviceToolkit = () => {
    const online = navigator.onLine;
    const conn = navigator.connection || navigator.mozConnection || navigator.webkitConnection;
    const memory = navigator.deviceMemory ? `${navigator.deviceMemory} GB (browser estimate)` : 'Not exposed by this browser';
    const cores = navigator.hardwareConcurrency ? `${navigator.hardwareConcurrency} logical cores` : 'Not exposed';
    modal('DEVICE TOOLKIT', `
      ${box('Device overview', `<div class="nx18-info-list">${row('Connection', online ? '<i class="nx18-good">Online</i>' : '<i class="nx18-warn">Offline</i>')}${row('Browser memory hint', esc(memory))}${row('CPU concurrency hint', esc(cores))}${row('Platform', esc(navigator.platform || 'Not exposed'))}${row('Language', esc(navigator.language || 'Unknown'))}</div><p class="hint">These are browser-provided estimates, not a full hardware diagnostic.</p>`)}
      ${box('Storage estimate', `<div id="nx18Storage">Checking browser storage…</div><button class="action" id="nx18RefreshStorage">Refresh estimate</button>`)}
      ${box('Network diagnostics', `<div id="nx18Network">${row('Status', online ? 'Connected' : 'No connection detected')}${row('Connection type', esc(conn?.effectiveType || 'Not exposed'))}${row('Downlink estimate', conn?.downlink ? esc(conn.downlink+' Mbps') : 'Not exposed')}</div><p class="hint">No speed test or external data transfer is performed.</p>`)}
      ${box('Local file inspector', `<p class="hint">Select files to inspect their names, types and sizes. Files are not uploaded.</p><input class="field" id="nx18Files" type="file" multiple><div id="nx18FileResults" class="nx18-file-results"></div>`)}
    `, 'LOCAL DEVICE UTILITIES');
    const refresh = async () => {
      const host=document.getElementById('nx18Storage'); if(!host)return;
      if(!navigator.storage?.estimate){host.textContent='Storage estimate is not supported in this browser.';return;}
      try { const v=await navigator.storage.estimate(); const mb=n=>`${(n/1048576).toFixed(1)} MB`; host.innerHTML=`<div class="nx18-info-list">${row('Used by this web app',mb(v.usage||0))}${row('Available quota estimate',mb(v.quota||0))}</div>`; }
      catch { host.textContent='Could not read the browser storage estimate.'; }
    };
    document.getElementById('nx18RefreshStorage')?.addEventListener('click',refresh); refresh();
    document.getElementById('nx18Files')?.addEventListener('change',e=>{
      const files=[...e.target.files||[]]; const host=document.getElementById('nx18FileResults');
      host.innerHTML=files.length?files.map(f=>`<div class="nx18-file">${esc(f.name)}<small>${esc(f.type||'Unknown type')} · ${(f.size/1048576).toFixed(2)} MB</small></div>`).join(''):'';
    });
  };

  modules.developerLab = () => {
    modal('DEVELOPER LAB', `
      ${box('JSON Studio', `<textarea class="field nx18-code" id="nx18JsonInput" spellcheck="false" placeholder='{"name":"NEXUS","version":18}'></textarea><div class="nx16-actions"><button class="action" id="nx18JsonFormat">Format JSON</button><button class="action" id="nx18JsonMinify">Minify</button><button class="action" id="nx18JsonValidate">Validate</button></div><pre class="nx18-output" id="nx18JsonOutput" aria-live="polite">Paste JSON to begin.</pre>`)}
      ${box('Regex Tester', `<input class="field" id="nx18Regex" placeholder="Pattern, e.g. ^[A-Z]+$"><input class="field" id="nx18RegexText" placeholder="Text to test"><button class="action" id="nx18RegexRun">Test pattern</button><pre class="nx18-output" id="nx18RegexOutput">Results appear here.</pre><p class="hint">For safety, input length is limited and patterns run locally.</p>`)}
      ${box('Color Lab', `<div class="nx18-color-row"><input id="nx18Color" type="color" value="#62e6ee"><input class="field" id="nx18Hex" value="#62e6ee" maxlength="7"></div><div class="nx18-color-preview" id="nx18ColorPreview">NEXUS COLOR PREVIEW</div><button class="action" id="nx18CopyColor">Copy HEX</button><p class="hint" id="nx18CopyStatus" aria-live="polite">Choose a color to preview it.</p>`)}
      ${box('HTML Preview Sandbox', `<textarea class="field nx18-code" id="nx18Html" spellcheck="false"><h1>Hello NEXUS</h1><p>Your HTML preview appears here.</p></textarea><button class="action" id="nx18RunHtml">Run preview</button><iframe class="nx18-preview" id="nx18Preview" sandbox="" title="Isolated HTML preview"></iframe><p class="hint">Scripts are disabled in this preview sandbox.</p>`)}
    `, 'LOCAL CODING WORKBENCH');
    const input=document.getElementById('nx18JsonInput'), output=document.getElementById('nx18JsonOutput');
    const parse=()=>{try{return {value:JSON.parse(input.value),error:null}}catch(e){return {error:e.message}}};
    document.getElementById('nx18JsonFormat').onclick=()=>{const p=parse();output.textContent=p.error?'Invalid JSON: '+p.error:JSON.stringify(p.value,null,2)};
    document.getElementById('nx18JsonMinify').onclick=()=>{const p=parse();output.textContent=p.error?'Invalid JSON: '+p.error:JSON.stringify(p.value)};
    document.getElementById('nx18JsonValidate').onclick=()=>{const p=parse();output.textContent=p.error?'Invalid JSON: '+p.error:'Valid JSON ✓'};
    document.getElementById('nx18RegexRun').onclick=()=>{
      const pattern=document.getElementById('nx18Regex').value, value=document.getElementById('nx18RegexText').value, host=document.getElementById('nx18RegexOutput');
      if(pattern.length>160||value.length>4000){host.textContent='Please keep the pattern under 160 characters and test text under 4,000 characters.';return;}
      try {
        const risky = /\([^)]*(?:[+*]|\{\d+,?\d*\})[^)]*\)(?:[+*]|\{\d+,?\d*\})|\([^)]*\|[^)]*\)(?:[+*]|\{\d+,?\d*\})|(?:\.\*){2,}|\\[1-9]/;
        if(risky.test(pattern)){host.textContent='This potentially expensive or backtracking-prone pattern is blocked. Try a simpler expression.';return;}
        const re=new RegExp(pattern);const match=re.exec(value);host.textContent=match?`Match found: "${match[0]}" at index ${match.index}`:'No match found.';
      }
      catch(e){host.textContent='Regex error: '+e.message;}
    };
    const color=document.getElementById('nx18Color'), hex=document.getElementById('nx18Hex'), preview=document.getElementById('nx18ColorPreview');
    const setColor=v=>{if(/^#[0-9a-fA-F]{6}$/.test(v)){color.value=v;hex.value=v;preview.style.background=v;preview.style.color=(parseInt(v.slice(1),16)>0xffffff/2)?'#111':'#fff';}};
    color.oninput=()=>setColor(color.value); hex.oninput=()=>setColor(hex.value);
    document.getElementById('nx18CopyColor').onclick=async()=>{
      const status=document.getElementById('nx18CopyStatus');
      if(!/^#[0-9a-fA-F]{6}$/.test(hex.value)){status.textContent='Enter a valid six-digit HEX color first.';return;}
      try {
        if(navigator.clipboard?.writeText && window.isSecureContext){await navigator.clipboard.writeText(hex.value);}
        else {const temp=document.createElement('textarea');temp.value=hex.value;temp.setAttribute('readonly','');temp.style.position='fixed';temp.style.opacity='0';document.body.append(temp);temp.select();const ok=document.execCommand('copy');temp.remove();if(!ok)throw new Error('Copy unavailable');}
        status.textContent=`Copied ${hex.value}`;
      } catch {status.textContent='Clipboard access is unavailable in this browser. You can copy the HEX value manually.';}
    };
    document.getElementById('nx18RunHtml').onclick=()=>{document.getElementById('nx18Preview').srcdoc='<!doctype html><meta http-equiv="Content-Security-Policy" content="default-src \'none\'; img-src data:; style-src \'unsafe-inline\';"><meta charset="utf-8">'+document.getElementById('nx18Html').value;};
  };

  modules.personalize = () => {
    const raw=read('nx18_appearance',{});
    const saved={
      accent:['cyan','violet','rose','emerald','amber'].includes(raw?.accent)?raw.accent:'cyan',
      density:['comfortable','compact'].includes(raw?.density)?raw.density:'comfortable',
      roundness:['soft','sharp'].includes(raw?.roundness)?raw.roundness:'soft'
    };
    modal('PERSONALIZATION STUDIO', `
      ${box('Accent palette', `<div class="nx18-swatches">${[['cyan','Cyan'],['violet','Violet'],['rose','Rose'],['emerald','Emerald'],['amber','Amber']].map(([v,n])=>`<button class="nx18-swatch" data-accent="${v}" aria-pressed="${saved.accent===v}"><i class="nx18-${v}"></i>${n}</button>`).join('')}</div>`)}
      ${box('Workspace density', `<div class="nx16-actions"><button class="action" data-density="comfortable" aria-pressed="${saved.density==='comfortable'}">Comfortable</button><button class="action" data-density="compact" aria-pressed="${saved.density==='compact'}">Compact</button></div>`)}
      ${box('Card corners', `<div class="nx16-actions"><button class="action" data-round="soft" aria-pressed="${saved.roundness==='soft'}">Soft</button><button class="action" data-round="sharp" aria-pressed="${saved.roundness==='sharp'}">Sharp</button></div><p class="hint" id="nx18AppearanceStatus" aria-live="polite">Your choices are saved locally on this device.</p><button class="primary" id="nx18ResetAppearance">Reset appearance</button>`)}
    `, 'MAKE NEXUS YOURS');
    let prefs={...saved};
    const apply=()=>{document.documentElement.dataset.nx18Accent=prefs.accent;document.documentElement.dataset.nx18Density=prefs.density;document.documentElement.dataset.nx18Round=prefs.roundness;const savedOk=write('nx18_appearance',prefs);const status=document.getElementById('nx18AppearanceStatus');if(status)status.textContent=savedOk?'Your choices are saved locally on this device.': 'Changes are active for this session, but browser storage is unavailable; they may not persist.';};
    document.querySelectorAll('[data-accent]').forEach(b=>b.onclick=()=>{prefs.accent=b.dataset.accent;apply();document.querySelectorAll('[data-accent]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));});
    document.querySelectorAll('[data-density]').forEach(b=>b.onclick=()=>{prefs.density=b.dataset.density;apply();document.querySelectorAll('[data-density]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));});
    document.querySelectorAll('[data-round]').forEach(b=>b.onclick=()=>{prefs.roundness=b.dataset.round;apply();document.querySelectorAll('[data-round]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));});
    document.getElementById('nx18ResetAppearance').onclick=()=>{
      prefs={accent:'cyan',density:'comfortable',roundness:'soft'};
      apply();
      document.querySelectorAll('[data-accent]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.accent==='cyan')));
      document.querySelectorAll('[data-density]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.density==='comfortable')));
      document.querySelectorAll('[data-round]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.round==='soft')));
      const status=document.getElementById('nx18AppearanceStatus');if(status)status.textContent='Default appearance restored and saved.';
    };
  };

  const applySaved=()=>{const p=read('nx18_appearance',null);if(p){document.documentElement.dataset.nx18Accent=p.accent||'cyan';document.documentElement.dataset.nx18Density=p.density||'comfortable';document.documentElement.dataset.nx18Round=p.roundness||'soft';}};
  applySaved();

  const cards=[
    ['deviceToolkit','DEVICE TOOLKIT','Storage estimates, browser diagnostics and local file inspection.','Mobile Utilities','◈'],
    ['developerLab','DEVELOPER LAB','JSON Studio, Regex Tester, Color Lab and isolated HTML preview.','Developer Tools','⌘'],
    ['personalize','PERSONALIZATION STUDIO','Accent palettes, compact layout and card styling.','Appearance','✧']
  ];
  const host=document.querySelector('#modules .modules');
  if(host){
    cards.forEach(([id,title,desc,tag,icon])=>{
      if(host.querySelector(`[data-module="${id}"]`))return;
      const card=document.createElement('article');card.className='module nx18-module';card.dataset.module=id;
      card.innerHTML=`<div class="nx18-module-icon">${icon}</div><div><h3>${title}</h3><p>${desc}</p><small>${tag}</small></div><button class="arrow" type="button" aria-label="Open ${title}">←</button>`;
      card.addEventListener('click',event=>{
        if(event.target.closest('button') && !event.target.closest('.arrow'))return;
        modules[id]?.();
      });
      card.querySelector('.arrow')?.addEventListener('click',event=>{event.stopPropagation();modules[id]?.();});
      host.append(card);
    });
  }
  const moduleCount=host?.querySelectorAll('[data-module]').length;
  if(Number.isFinite(moduleCount)){
    const stat=document.querySelector('.stats div:nth-child(2) b'); if(stat)stat.textContent=`${moduleCount} modules`;
    const chip=document.querySelector('#modules .chip'); if(chip)chip.textContent=`${moduleCount} modules`;
  }
  document.querySelectorAll('[data-module="personalizeQuick"]').forEach(b=>b.addEventListener('click',()=>modules.personalize()));
})();
