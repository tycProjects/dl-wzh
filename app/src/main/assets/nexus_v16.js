/* REVOX STUDIOS V16.0 — integrated Developer Studio. Local-first; no arbitrary system execution. */
(() => {
  'use strict';
  const $ = s => document.querySelector(s);
  const esc = s => String(s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const get = (k, fallback=[]) => { try { return JSON.parse(localStorage.getItem('nx2_'+k)) ?? fallback; } catch { return fallback; } };
  const put = (k, value) => { try { localStorage.setItem('nx2_'+k, JSON.stringify(value)); return true; } catch { return false; } };
  const box = (title, body) => `<section class="toolbox"><h3>${title}</h3>${body}</section>`;
  const action = (id, label, cls='action') => `<button type="button" class="${cls}" id="${id}">${label}</button>`;
  const record = id => {
    const events=get('nx15_usage',[]); events.unshift({type:'module',name:id,at:Date.now()}); put('nx15_usage',events.slice(0,500));
    const counts=get('nx15_module_usage',{}); counts[id]=(counts[id]||0)+1; put('nx15_module_usage',counts);
    if (typeof window.log === 'function') window.log('Opened '+id);
  };
  const download = (name, content, type='text/plain;charset=utf-8') => {
    const blob=new Blob([content],{type}), url=URL.createObjectURL(blob), a=document.createElement('a');
    a.href=url; a.download=name; a.click(); setTimeout(()=>URL.revokeObjectURL(url),15000);
  };
  const addCard = (id, title, desc, icon, color, fn) => {
    const grid=$('#modules .modules'); if(!grid || grid.querySelector(`[data-module="${id}"]`)) return;
    const card=document.createElement('article'); card.className='module nx16-module'; card.dataset.module=id;
    card.innerHTML=`<div class="module-icon ${color}">${icon}</div><div><h3>${title}</h3><p>${desc}</p><small>REVOX STUDIOS V16.0 · LOCAL TOOL</small></div><button class="arrow" type="button" aria-label="Open ${title}">←</button>`;
    card.setAttribute('role','button'); card.tabIndex=0;
    const open=()=>{record(id);fn();}; card.addEventListener('click',open);
    card.addEventListener('keydown',e=>{if(e.target===card&&(e.key==='Enter'||e.key===' ')){e.preventDefault();open();}});
    grid.append(card);
  };

  modules.codeWorkbench = () => {
    const saved=get('nx16_workbench',{html:'<!doctype html>\n<html lang="en"><body><main><h1>Hello NEXUS</h1><p>Your project starts here.</p><button id="demo">Test button</button></main></body></html>',css:'body{font-family:system-ui;background:#0b1020;color:#eef2ff;padding:32px}main{max-width:680px;margin:10vh auto;padding:28px;border:1px solid #34405f;border-radius:20px}button{padding:10px 16px;border:0;border-radius:10px;background:#7967ff;color:white}',js:"document.querySelector('#demo')?.addEventListener('click',()=>alert('NEXUS preview works!'));"} );
    modal('NEXUS DEVELOPER WORKBENCH', `
      ${box('Multi-file web workspace',`<p class="hint">Edit HTML, CSS and JavaScript separately. Your work is saved on this device. Preview code runs in an isolated frame with network access blocked.</p>
      <label class="nx16-label">HTML</label><textarea class="codearea nx16-editor" id="nx16Html" spellcheck="false"></textarea>
      <label class="nx16-label">CSS</label><textarea class="codearea nx16-editor nx16-short" id="nx16Css" spellcheck="false"></textarea>
      <label class="nx16-label">JavaScript</label><textarea class="codearea nx16-editor nx16-short" id="nx16Js" spellcheck="false"></textarea>
      <div class="nx16-actions">${action('nx16Save','Save Workspace','primary')}${action('nx16Preview','Run Safe Preview')}${action('nx16ExportHtml','Export index.html')}${action('nx16ExportCss','Export styles.css')}${action('nx16ExportJs','Export app.js')}</div>
      <p class="hint" id="nx16Status" aria-live="polite">Ready · No files are uploaded.</p>`)}
      ${box('Live preview',`<iframe id="nx16Frame" class="nx16-preview" title="Sandboxed code preview" sandbox="allow-scripts"></iframe><p class="hint">Preview restrictions: no same-origin access, no network requests, no top-level navigation, and no access to the parent app.</p>`)}
    `,'DEVELOPER STUDIO');
    $('#nx16Html').value=saved.html; $('#nx16Css').value=saved.css; $('#nx16Js').value=saved.js;
    const collect=()=>({html:$('#nx16Html').value,css:$('#nx16Css').value,js:$('#nx16Js').value});
    const makePreview=()=>{
      const v=collect();
      const scriptBlob=new Blob([v.js],{type:'text/javascript'}), scriptUrl=URL.createObjectURL(scriptBlob);
      const csp=`default-src 'none'; img-src data: blob:; style-src 'unsafe-inline'; script-src blob:; connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'`;
      const doc=`<!doctype html><html><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="${csp}"><meta name="viewport" content="width=device-width,initial-scale=1"><style>${v.css.replace(/</g,'\\3C ')}</style></head><body>${v.html}<script src="${scriptUrl}"></script></body></html>`;
      const frame=$('#nx16Frame'); frame.srcdoc=doc;
      frame.onload=()=>URL.revokeObjectURL(scriptUrl);
      $('#nx16Status').textContent='Preview rendered in isolated frame.';
    };
    $('#nx16Save').onclick=()=>{const ok=put('nx16_workbench',collect());$('#nx16Status').textContent=ok?'Workspace saved on this device.':'Storage is full; export your files to keep a backup.';};
    $('#nx16Preview').onclick=makePreview;
    $('#nx16ExportHtml').onclick=()=>download('index.html',collect().html,'text/html;charset=utf-8');
    $('#nx16ExportCss').onclick=()=>download('styles.css',collect().css,'text/css;charset=utf-8');
    $('#nx16ExportJs').onclick=()=>download('app.js',collect().js,'text/javascript;charset=utf-8');
    makePreview();
  };

  modules.projectManager = () => {
    let projects=get('nx16_projects',[]);
    const draw=()=>{
      const host=$('#nx16ProjectList'); if(!host)return;
      host.innerHTML=projects.length?projects.map((p,i)=>`<div class="logitem nx16-project"><div><b>${esc(p.name)}</b><small>${esc(p.kind)} · Updated ${new Date(p.updated).toLocaleString()}</small><small>${p.content.length.toLocaleString()} characters</small></div><div class="nx16-actions"><button class="action" data-open="${i}">Open</button><button class="action danger" data-delete="${i}">Delete</button></div></div>`).join(''):'<p class="hint">No saved projects yet.</p>';
      host.querySelectorAll('[data-open]').forEach(b=>b.onclick=()=>{const p=projects[+b.dataset.open];modal('PROJECT FILE',`${box(esc(p.name),`<p class="hint">${esc(p.kind)} · Local project file</p><textarea class="codearea" id="nx16ProjectContent" spellcheck="false"></textarea><div class="nx16-actions">${action('nx16ProjectSave','Save changes','primary')}${action('nx16ProjectDownload','Download file')}</div>`)}`,'PROJECT MANAGER');$('#nx16ProjectContent').value=p.content;$('#nx16ProjectSave').onclick=()=>{p.content=$('#nx16ProjectContent').value;p.updated=Date.now();put('nx16_projects',projects);$('#modalBody').insertAdjacentHTML('beforeend','<p class="good">Saved locally.</p>');};$('#nx16ProjectDownload').onclick=()=>download(p.name.replace(/[^\w.-]+/g,'_'),$('#nx16ProjectContent').value);});
      host.querySelectorAll('[data-delete]').forEach(b=>b.onclick=()=>{projects.splice(+b.dataset.delete,1);put('nx16_projects',projects);draw();});
    };
    modal('PROJECT MANAGER',`${box('Create or import a project file',`<input class="field" id="nx16ProjectName" maxlength="80" placeholder="Project name"><select class="field" id="nx16ProjectKind"><option>HTML</option><option>CSS</option><option>JavaScript</option><option>JSON</option><option>Text / README</option><option>Kotlin</option><option>XML</option><option>Gradle</option></select><textarea class="codearea" id="nx16ProjectContent" rows="7" placeholder="Paste your project source here..."></textarea><div class="nx16-actions">${action('nx16ProjectAdd','Save project file','primary')}<label class="action nx16-file-label">Import text file<input type="file" id="nx16ProjectImport" accept=".html,.htm,.css,.js,.mjs,.json,.txt,.md,.kt,.kts,.xml,.gradle,.properties"></label></div><p class="hint">Imports only the text file you choose. ZIP/APK compilation and extraction are not performed.</p>`)}${box('Saved project files',`<div id="nx16ProjectList"></div>`)} `,'PROJECT WORKSPACE');
    $('#nx16ProjectAdd').onclick=()=>{const name=$('#nx16ProjectName').value.trim()||'Untitled project';const content=$('#nx16ProjectContent').value;if(!content.trim()){alert('Add source content first.');return;}projects.unshift({name,kind:$('#nx16ProjectKind').value,content,updated:Date.now()});projects=projects.slice(0,80);if(JSON.stringify(projects).length>3500000){projects.shift();alert('Local project storage limit reached. Export or remove older files.');return;}if(!put('nx16_projects',projects)){alert('Storage full. Export or remove older projects.');return;}$('#nx16ProjectName').value='';$('#nx16ProjectContent').value='';draw();};
    $('#nx16ProjectImport').onchange=async e=>{const file=e.target.files?.[0];if(!file)return;if(file.size>1024*1024){alert('Choose a text file smaller than 1 MB.');e.target.value='';return;}try{const content=await file.text();projects.unshift({name:file.name,kind:file.name.split('.').pop().toUpperCase(),content,updated:Date.now()});projects=projects.slice(0,80);if(JSON.stringify(projects).length>3500000){projects.shift();alert('Local project storage limit reached. Export or remove older files.');return;}if(!put('nx16_projects',projects)){alert('Storage full. Export or remove older files.');return;}draw();}catch{alert('Could not read this text file.');}e.target.value='';};
    draw();
  };

  modules.releaseCenter = () => {
    const items=[
      ['Android target SDK','App targets API 36 or higher for new submissions as of 31 Aug 2026.'],
      ['Unique application ID','Confirm the package name is yours and will remain stable.'],
      ['Release signing','Create and safely back up your own upload key. Never share the key or password.'],
      ['Privacy policy','Host an accurate privacy policy at a public HTTPS URL.'],
      ['Data safety form','Declare actual data collection, sharing, permissions and SDK behavior.'],
      ['Store listing','Prepare icon, feature graphic, screenshots and accurate descriptions.'],
      ['Content rating & audience','Complete Play Console declarations truthfully.'],
      ['Device testing','Test startup, navigation, file selection, offline mode and data retention.'],
      ['AAB verification','Build and test a signed Android App Bundle from Android Studio.'],
      ['Review unresolved warnings','Resolve Gradle, manifest, WebView and Play Console warnings.']
    ];
    const checked=get('nx16_release_checks',{});
    modal('GOOGLE PLAY RELEASE CENTER',`${box('Release readiness checklist',`<p class="hint">This checklist records your own review. It does not certify approval or upload an app.</p>${items.map((it,i)=>`<label class="nx16-check"><input type="checkbox" data-release="${i}" ${checked[i]?'checked':''}><span><b>${esc(it[0])}</b><small>${esc(it[1])}</small></span></label>`).join('')}<div class="nx16-actions">${action('nx16ReleaseReport','Export readiness report','primary')}${action('nx16ReleaseReset','Reset checklist')}</div><p class="hint" id="nx16ReleaseStatus"></p>`)}
      ${box('Current Android project settings',`<div class="logitem"><b>compileSdk / targetSdk</b><small>36 / 36</small></div><div class="logitem"><b>minSdk</b><small>23</small></div><div class="logitem"><b>Build plugin</b><small>Android Gradle Plugin 8.9.1 (minimum compatible for API 36)</small></div><div class="logitem"><b>Release version</b><small>16.0 · versionCode 30</small></div><p class="hint">The source archive is not a signed AAB. A real Gradle build and device test are still required.</p>`)}
    `,'GOOGLE PLAY PREPARATION');
    const inputs=[...document.querySelectorAll('[data-release]')];
    const saveChecks=()=>{const v={};inputs.forEach(x=>v[x.dataset.release]=x.checked);put('nx16_release_checks',v);const done=inputs.filter(x=>x.checked).length;$('#nx16ReleaseStatus').textContent=`${done} of ${items.length} checklist items reviewed.`;};
    inputs.forEach(x=>x.onchange=saveChecks);saveChecks();
    $('#nx16ReleaseReport').onclick=()=>{const done=inputs.filter(x=>x.checked).length;const current={};inputs.forEach(x=>current[x.dataset.release]=x.checked);download('NEXUS-X-release-readiness.txt',`REVOX STUDIOS V16.0 — RELEASE READINESS\nReviewed: ${done}/${items.length}\n\n${items.map((it,i)=>`${current[i]?'[x]':'[ ]'} ${it[0]}\n${it[1]}`).join('\n\n')}\n\nThis is a self-review checklist, not Google Play approval. Build and test a signed AAB before submission.`);};
    $('#nx16ReleaseReset').onclick=()=>{put('nx16_release_checks',{});inputs.forEach(x=>x.checked=false);saveChecks();};
  };

  // Improve the original code fixer with a reversible, explicit safe-fix preview.
  modules.autoFixer = () => {
    modal('AUTO CODE FIXER',`${box('Paste source to inspect',`<textarea class="codearea" id="nx16FixSource" rows="9" placeholder="Paste HTML, CSS or JavaScript..."></textarea><div class="nx16-actions">${action('nx16FixAnalyze','Analyze source','primary')}${action('nx16FixApply','Apply safe fixes')}</div>`)}${box('Analysis & proposed changes',`<div id="nx16FixReport"><p class="hint">No source analyzed yet.</p></div><textarea class="codearea" id="nx16FixOutput" rows="9" placeholder="Fixed source will appear here..." spellcheck="false"></textarea><button class="action" id="nx16FixDownload">Download result</button><p class="hint">Only removes standalone debugger statements and simple console.log lines. It does not compile or guarantee correctness.</p>`)}`,'DEVELOPER TOOLS');
    const analyze=()=>{
      const src=$('#nx16FixSource').value, rows=[];
      if(!src.trim()){ $('#nx16FixReport').innerHTML='<p class="hint">Paste source first.</p>';return; }
      const tests=[
        ['Debugger statements',/\bdebugger\s*;?/g,'Remove before release'],
        ['Console logging',/console\.(?:log|debug|info)\s*\(/g,'Review debug output'],
        ['Dynamic evaluation',/\beval\s*\(/g,'Avoid evaluating dynamic strings'],
        ['Potential hard-coded secret',/(?:api[_-]?key|secret|password|token)\s*[:=]\s*["'][^"']{6,}/ig,'Move secrets out of client-side code'],
        ['TODO / FIXME markers',/\b(?:TODO|FIXME)\b/g,'Complete or document unfinished work']
      ];
      tests.forEach(([name,re,advice])=>{const count=[...src.matchAll(re)].length;if(count)rows.push({name,count,advice});});
      const opens=(src.match(/\{/g)||[]).length, closes=(src.match(/\}/g)||[]).length;
      if(opens!==closes)rows.push({name:'Brace count mismatch',count:Math.abs(opens-closes),advice:'Check syntax manually'});
      $('#nx16FixReport').innerHTML=rows.length?rows.map(x=>`<div class="logitem"><b>${esc(x.name)} · ${x.count}</b><small>${esc(x.advice)}</small></div>`).join(''):'<p class="good">No configured warning patterns detected.</p>';
      $('#nx16FixOutput').value='';
    };
    $('#nx16FixAnalyze').onclick=analyze;
    $('#nx16FixApply').onclick=()=>{
      let src=$('#nx16FixSource').value;
      if(!src.trim()){alert('Paste source first.');return;}
      src=src.split(/\r?\n/).filter(line=>! /^\s*debugger\s*;?\s*$/.test(line) && ! /^\s*console\.(?:log|debug|info)\s*\(.*\)\s*;?\s*$/.test(line)).join('\n');
      $('#nx16FixOutput').value=src;$('#nx16FixReport').insertAdjacentHTML('beforeend','<p class="good">Safe line-level cleanup applied. Review the output before using it.</p>');
    };
    $('#nx16FixDownload').onclick=()=>{if($('#nx16FixOutput').value)download('nexus-fixed-source.txt',$('#nx16FixOutput').value);};
  };

  modules.projectScanner = () => {
    modal('PROJECT SCANNER',`${box('Scan source files locally',`<p class="hint">Select up to 12 text/source files (each up to 1 MB). Files are analyzed locally and are not uploaded.</p><input class="field" type="file" id="nx16ScanFiles" multiple accept=".html,.htm,.css,.js,.mjs,.json,.xml,.gradle,.kts,.kt,.txt,.md,.properties"><div class="nx16-actions">${action('nx16ScanRun','Scan selected files','primary')}</div><textarea class="codearea" id="nx16ScanPaste" rows="5" placeholder="Or paste a source/config file here..."></textarea>${action('nx16ScanPasteRun','Scan pasted content')}`)}${box('Scan report',`<div id="nx16ScanReport"><p class="hint">No scan performed.</p></div>`)}`,'PROJECT ANALYSIS');
    const scan=(files)=>{
      if(!files.length){$('#nx16ScanReport').innerHTML='<p class="hint">Select or paste source first.</p>';return;}
      const results=files.map(({name,text})=>{
        const lines=text.split(/\r?\n/).length;
        const secret=(text.match(/(?:api[_-]?key|secret|password|token)\s*[:=]\s*["'][^"']{6,}/ig)||[]).length;
        const http=(text.match(/http:\/\//ig)||[]).length;
        const evals=(text.match(/\beval\s*\(|document\.write\s*\(/g)||[]).length;
        const perms=(text.match(/android\.permission\.[A-Z_]+/g)||[]).length;
        return `<div class="logitem"><b>${esc(name)}</b><small>${text.length.toLocaleString()} chars · ${lines} lines · possible secrets: ${secret} · HTTP URLs: ${http} · dynamic execution patterns: ${evals} · permission references: ${perms}</small></div>`;
      });
      $('#nx16ScanReport').innerHTML=results.join('')+'<p class="hint">Heuristic source review only. No hidden project files, binaries, dependencies, certificates, or runtime behavior are inspected.</p>';
    };
    $('#nx16ScanRun').onclick=async()=>{
      const files=[...($('#nx16ScanFiles').files||[])];
      if(files.length>12){alert('Choose no more than 12 files.');return;}
      if(files.some(f=>f.size>1024*1024)){alert('Each file must be 1 MB or smaller.');return;}
      try{scan(await Promise.all(files.map(async f=>({name:f.name,text:await f.text()}))));}catch{alert('Could not read one or more files.');}
    };
    $('#nx16ScanPasteRun').onclick=()=>scan([{name:'Pasted source',text:$('#nx16ScanPaste').value}]);
  };


  modules.pluginStore = () => {
    const entries=[
      ['Developer Workbench','Open the HTML/CSS/JS editor and isolated preview.','codeWorkbench'],
      ['Project Manager','Import, edit and export local source files.','projectManager'],
      ['Project Scanner','Review selected text/source files locally.','projectScanner'],
      ['Auto Code Fixer','Inspect code and preview narrow safe cleanup.','autoFixer'],
      ['Google Play Release Center','Open the publishing readiness checklist.','releaseCenter'],
      ['Workspace Settings','Change themes and local app preferences.','settings']
    ];
    modal('NEXUS EXTENSION CENTER',`${box('Built-in tools',entries.map(([name,desc,id],i)=>`<div class="logitem"><div><b>${esc(name)}</b><small>${esc(desc)}</small></div><button class="action" type="button" data-nx16-open="${i}">Open</button></div>`).join(''))}<p class="hint">This is a launcher for built-in features. REVOX STUDIOS does not download or execute third-party plugins.</p>`,'EXTENSION CENTER');
    document.querySelectorAll('[data-nx16-open]').forEach(b=>b.onclick=()=>{const id=entries[Number(b.dataset.nx16Open)][2];close();if(modules[id])modules[id]();});
  };

  // Add functional developer-focused tools while preserving all earlier modules.
  addCard('codeWorkbench','NEXUS DEVELOPER WORKBENCH','Multi-file HTML/CSS/JS editor, sandbox preview and export.','</>','violet',modules.codeWorkbench);
  addCard('projectManager','PROJECT MANAGER','Create, import, edit and export local source files.','▤','cyan',modules.projectManager);
  addCard('releaseCenter','GOOGLE PLAY RELEASE CENTER','Release checklist and readiness report for Android publishing.','✓','green',modules.releaseCenter);

  const count=$('#modules .modules')?.querySelectorAll('[data-module]').length||0;
  const stat=$('.stats div:nth-child(2) b'); if(stat)stat.textContent=count+' modules';
  const chip=$('#modules .chip'); if(chip)chip.textContent=count+' modules';
  const title=$('title');if(title)title.textContent='REVOX STUDIOS V16.0 — Developer Command Center';
  const brand=$('.brand sup');if(brand)brand.textContent='V16.0';
  document.querySelectorAll('.version').forEach(x=>x.textContent='BUILD 16.0');
  const footer=document.querySelector('footer');if(footer?.lastElementChild)footer.lastElementChild.textContent='V16.0';
  const desc=$('.hero > p');if(desc)desc.textContent='A privacy-first developer workspace for code, projects, diagnostics and Android release preparation.';
})();
