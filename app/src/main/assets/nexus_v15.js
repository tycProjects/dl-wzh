/* REVOX STUDIOS V15.2 — reliability and analytics wiring. Local-first; no arbitrary code execution. */
(() => {
  'use strict';
  const $ = s => document.querySelector(s);
  const esc = s => String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const store = (k,d=[]) => { try { const v=JSON.parse(localStorage.getItem('nx2_'+k)); return v ?? d; } catch { return d; } };
  const save = (k,v) => { try { localStorage.setItem('nx2_'+k,JSON.stringify(v)); return true; } catch { return false; } };
  const box = (title,body) => `<section class="toolbox"><h3>${title}</h3>${body}</section>`;
  const field = (id,placeholder,tag='textarea') => tag==='textarea' ? `<textarea class="field" id="${id}" rows="7" placeholder="${placeholder}"></textarea>` : `<input class="field" id="${id}" placeholder="${placeholder}">`;
  const btn = (id,label) => `<button class="action" id="${id}" type="button">${label}</button>`;

  modules.autoFixer = () => {
    modal('AUTO CODE FIXER', `${box('Paste code to inspect',`${field('nxFixInput','Paste HTML, CSS or JavaScript here...')}${btn('nxFixRun','Analyze code')}`)}<div id="nxFixReport" class="toolbox"><p class="hint">Static checks only. Code is never executed.</p></div>`,'DEVELOPER TOOLS');
    $('#nxFixRun').onclick=()=>{
      const src=$('#nxFixInput').value, issues=[];
      if(!src.trim()) { $('#nxFixReport').innerHTML='<p class="hint">Paste code first.</p>'; return; }
      const checks=[[/console\.log\s*\(/g,'Debug console.log found','Remove or gate debug logging before release.'],[/debugger\s*;?/g,'Debugger statement found','Remove debugger statements.'],[/\beval\s*\(/g,'eval() usage detected','Avoid eval; use explicit parsing or functions.'],[/innerHTML\s*=\s*[^;]+/g,'innerHTML assignment found','Escape untrusted text or use textContent.'],[/TODO|FIXME/g,'TODO/FIXME marker found','Review the unfinished item before release.']];
      for(const [re,name,fix] of checks){const m=[...src.matchAll(re)]; if(m.length) issues.push({name,fix,count:m.length});}
      const opens=(src.match(/\{/g)||[]).length, closes=(src.match(/\}/g)||[]).length;
      if(opens!==closes) issues.push({name:'Possible unmatched curly braces',fix:'Review opening and closing braces.',count:Math.abs(opens-closes)});
      $('#nxFixReport').innerHTML=issues.length?`<b>${issues.length} check(s) need review</b>${issues.map(x=>`<div class="logitem"><b>${esc(x.name)}</b><small>${x.count} occurrence(s) · ${esc(x.fix)}</small></div>`).join('')}<p class="hint">This is a lightweight heuristic review, not a compiler or full security audit.</p>`:'<b class="good">No issues detected by these basic checks.</b><p class="hint">A clean result does not guarantee that code is bug-free.</p>';
    };
  };

  modules.projectScanner = () => {
    modal('PROJECT SCANNER',`${box('Inspect project files',`<p class="hint">Paste source/config text from a project. Analysis runs locally in this page; nothing is uploaded.</p>${field('nxScanName','Project or file name','input')}${field('nxScanText','Paste code, manifest, Gradle config, or README...')}${btn('nxScanRun','Scan pasted content')}`)}<div id="nxScanReport"></div>`,'PROJECT ANALYSIS');
    $('#nxScanRun').onclick=()=>{
      const t=$('#nxScanText').value, name=$('#nxScanName').value||'Untitled file'; if(!t.trim()){ $('#nxScanReport').innerHTML='<p class="hint">Add content to scan.</p>';return; }
      const rows=[['Content size',`${t.length} characters`],['Lines',String(t.split(/\r?\n/).length)],['Potential secrets',/(api[_-]?key|secret|password|token)\s*[:=]\s*["'][^"']{6,}/i.test(t)?'Possible hard-coded secret — review manually':'No obvious hard-coded secret pattern'],['Cleartext HTTP',/http:\/\//i.test(t)?'HTTP URL found — prefer HTTPS where supported':'No HTTP URL detected'],['Risky web execution',/\beval\s*\(|document\.write\s*\(/.test(t)?'Dynamic execution pattern found — review':'No obvious dynamic execution pattern'],['Android permissions',((t.match(/android\.permission\.[A-Z_]+/g)||[]).length)+' permission reference(s)']];
      $('#nxScanReport').innerHTML=box(`Scan report · ${esc(name)}`,rows.map(([a,b])=>`<div class="logitem"><b>${esc(a)}</b><small>${esc(b)}</small></div>`).join('')+'<p class="hint">Heuristic scan only. It does not inspect files you have not pasted or prove the project is secure.</p>');
    };
  };

  modules.appBuilder = () => {
    modal('APP BUILDER',`${box('Create a starter web app',`<input class="field" id="nxAppName" placeholder="App name" value="My NEXUS App"><select class="field" id="nxAppTheme"><option value="dark">Dark neon</option><option value="light">Light clean</option></select>${btn('nxAppGenerate','Generate starter project')}<p class="hint">Creates a downloadable HTML starter file. It does not compile an APK.</p>`)}<div id="nxAppOutput"></div>`,'PROJECT GENERATOR');
    $('#nxAppGenerate').onclick=()=>{
      const name=($('#nxAppName').value||'My NEXUS App').trim().slice(0,60), light=$('#nxAppTheme').value==='light';
      const html=`<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(name)}</title><style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;font:16px system-ui;background:${light?'#f4f6fb':'#080b16'};color:${light?'#172033':'#eef2ff'}}main{max-width:620px;padding:32px;border-radius:24px;background:${light?'white':'#141b2d'};box-shadow:0 20px 60px #0002}button{padding:12px 18px;border:0;border-radius:12px;background:#7564ff;color:white}</style><main><h1>${esc(name)}</h1><p>Your new project starts here.</p><button onclick="document.querySelector('#status').textContent='Ready to build!'">Test interaction</button><p id="status" aria-live="polite">Welcome.</p></main></html>`;
      const blob=new Blob([html],{type:'text/html'}), url=URL.createObjectURL(blob), a=document.createElement('a');a.href=url;a.download='nexus-starter.html';a.textContent='Download starter HTML';a.className='action';$('#nxAppOutput').replaceChildren(a);setTimeout(()=>URL.revokeObjectURL(url),30000);
    };
  };

  modules.userIntelligence = () => {
    const events=store('nx15_usage',[]), modulesUsed=store('nx15_module_usage',{});
    modal('USER INTELLIGENCE',`${box('Privacy-first local insights',`<div class="dashboard-grid"><div class="dashbox"><small>Recorded app opens</small><b>${events.filter(x=>x.type==='open').length}</b></div><div class="dashbox"><small>Module launches</small><b>${events.filter(x=>x.type==='module').length}</b></div><div class="dashbox"><small>Tracked modules</small><b>${Object.keys(modulesUsed).length}</b></div><div class="dashbox"><small>Stored events</small><b>${events.length}</b></div></div><p class="hint">These are events recorded on this device only. They are not Google Play installs, page views, or a count of other users.</p>`)}${box('Most opened modules',Object.entries(modulesUsed).sort((a,b)=>b[1]-a[1]).slice(0,8).map(([k,v])=>`<div class="logitem"><b>${esc(k)}</b><small>${v} opens</small></div>`).join('')||'<p class="hint">No module activity recorded yet.</p>')}${box('Local-only analytics',`<p>These counters are stored only on this device. No external analytics provider, cloud dashboard, or cross-device tracking is connected.</p>${btn('nxUsageClear','Clear local analytics')}`)}`,'PRIVACY & ANALYTICS');
    $('#nxUsageClear').onclick=()=>{save('nx15_usage',[]);save('nx15_module_usage',{});modal('USER INTELLIGENCE','<p class="good">Local analytics cleared.</p>');};
  };

  modules.pluginStore = () => {
    const catalog=[['Code Formatter','Local formatting helper','available'],['Project Templates','Starter project templates','available'],['Release Checklist','Pre-release quality checklist','available'],['Theme Pack','Additional workspace themes','planned']];
    const enabled=store('nx15_plugins',[]);
    modal('NEXUS PLUGIN STORE',`${box('Extension catalog',catalog.map(([n,d,s],i)=>`<div class="logitem"><div><b>${n}</b><small>${d} · ${s==='planned'?'Coming later':'Built-in local extension'}</small></div><button class="action" data-plugin="${i}" ${s==='planned'?'disabled':''}>${enabled.includes(n)?'Enabled':'Enable'}</button></div>`).join(''))}<p class="hint">This catalog enables only built-in options. It does not download or execute third-party code.</p>`,'EXTENSIONS');
    document.querySelectorAll('[data-plugin]').forEach(b=>b.onclick=()=>{const n=catalog[Number(b.dataset.plugin)][0],a=store('nx15_plugins',[]);save('nx15_plugins',a.includes(n)?a.filter(x=>x!==n):[...a,n]);modules.pluginStore();});
  };

  // Count actual module opens on this device; never collect identity or send data.
  const originalLog=window.log;
  const record=(name)=>{const a=store('nx15_usage',[]);a.unshift({type:'module',name,at:Date.now()});save('nx15_usage',a.slice(0,500));const m=store('nx15_module_usage',{});m[name]=(m[name]||0)+1;save('nx15_module_usage',m);};
  const addCard=(id,title,desc,icon,color,fn)=>{
    const grid=$('#modules .modules'); if(!grid||grid.querySelector(`[data-module="${id}"]`)) return;
    const card=document.createElement('article');card.className='module';card.dataset.module=id;
    card.innerHTML=`<div class="module-icon ${color}">${icon}</div><div><h3>${title}</h3><p>${desc}</p><small>REVOX STUDIOS V15.2</small></div><button class="arrow" type="button" aria-label="Open ${title}">←</button>`;
    card.dataset.nxTracked='true';
    card.setAttribute('role','button'); card.tabIndex=0;
    card.addEventListener('click',()=>{record(id);fn();});
    card.addEventListener('keydown',event=>{if(event.key==='Enter'||event.key===' '){event.preventDefault();card.click();}});
    grid.append(card);
  };
  addCard('autoFixer','AUTO CODE FIXER','Static code checks and safe fix recommendations.','{ }','orange',modules.autoFixer);
  addCard('projectScanner','PROJECT SCANNER','Inspect pasted source and configuration locally.','◎','green',modules.projectScanner);
  addCard('appBuilder','WEB APP STARTER BUILDER','Generate a downloadable starter HTML app.','▣','violet',modules.appBuilder);
  addCard('userIntelligence','USER INTELLIGENCE','Private on-device usage insights and analytics setup.','◷','cyan',modules.userIntelligence);
  addCard('pluginStore','PLUGIN STORE','Enable built-in extensions and project helpers.','✣','blue',modules.pluginStore);

  // Existing Cyber Lab and Network Guard are preserved and remain their original modules.
  const oldCyber=document.querySelector('.module[data-module="cyber"]');
  if(oldCyber){const p=oldCyber.querySelector('p');if(p)p.textContent='Safe XSS / SQL learning simulators and consent-based HTTPS header review.';}
  const oldNet=document.querySelector('.module[data-module="networkGuard"]');
  if(oldNet){const p=oldNet.querySelector('p');if(p)p.textContent='Read-only network status, local diagnostics and exportable reports.';}
  // One delegated listener tracks legacy modules, newer modules, and quick-launch tiles.
  // New developer cards mark themselves as tracked to avoid double-counting.
  document.addEventListener('click', event => {
    const target = event.target.closest('[data-module]');
    if (!target || target.dataset.nxTracked === 'true') return;
    target.dataset.nxTracked = 'true';
    record(target.dataset.module || 'unknown');
  }, true);

  // Derive the visible count from the actual gallery rather than a hard-coded claim.
  const count = document.querySelectorAll('#modules .modules [data-module]').length;
  const stat=document.querySelector('.stats div:nth-child(2) b'); if(stat)stat.textContent=count+' modules';
  const chip=document.querySelector('#modules .chip'); if(chip)chip.textContent=count+' modules';
  const version=document.querySelector('.brand sup');if(version)version.textContent='V15.2';
  document.querySelectorAll('.version').forEach(x=>x.textContent='BUILD 15.2');
  const title=document.querySelector('title');if(title)title.textContent='REVOX STUDIOS V15.2 — AI Command Center';
  const footer=document.querySelector('footer');if(footer?.lastElementChild)footer.lastElementChild.textContent='V15.2';
  const desc=document.querySelector('.hero > p');if(desc)desc.textContent='Developer command center — project analysis, app generation, cyber learning and privacy-first insights.';
  // Local app-open event (bounded, no network transmission).
  const ev=store('nx15_usage',[]);ev.unshift({type:'open',at:Date.now()});save('nx15_usage',ev.slice(0,500));
})();
