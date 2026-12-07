/* REVOX STUDIOS V24.0 — Core Scanner exposed in Tool Studio. Offline core preserved. */
// REVOX STUDIOS V18.4 — Hybrid server and multi-provider AI release.
/* REVOX STUDIOS V15.2 — legacy module engine retained for backward compatibility. */
/* REVOX STUDIOS V14.0 — legacy workspace modules retained */
const $=s=>document.querySelector(s),$$=s=>[...document.querySelectorAll(s)];
const db={get(k,d=[]){try{return JSON.parse(localStorage.getItem('nx2_'+k))??d}catch{return d}},set(k,v){localStorage.setItem('nx2_'+k,JSON.stringify(v))}};
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
function log(msg){let a=db.get('logs');a.unshift({msg,time:new Date().toLocaleString('ar-u-nu-latn')});db.set('logs',a.slice(0,40));renderLogs();dashboard()}
function renderLogs(){let a=db.get('logs');$('#logList').innerHTML=a.length?a.map(x=>`<div class="logitem"><span>◆ ${esc(x.msg)}</span><small>${esc(x.time)}</small></div>`).join(''):'<div class="empty">No activity recorded yet.</div>'}
function modal(t,h,e='NEXUS MODULE'){ $('#modalTitle').textContent=t;$('#modalEyebrow').textContent=e;$('#modalBody').innerHTML=h;$('#modal').classList.add('show')}
function close(){ $('#modal').classList.remove('show');window.dispatchEvent(new Event('nx-modal-close')); } $('#closeModal').onclick=close;$('#modal').onclick=e=>{if(e.target.id==='modal')close()};
function dashboard(){$('#taskCount').textContent=db.get('tasks').filter(x=>x.done).length;$('#projectCount').textContent=db.get('projects').length;$('#noteCount').textContent=db.get('notes').length;$('#sessionCount').textContent=db.get('sessions').length}
const modules={
apk(){modal('APK Studio',`<div class="toolbox"><h3>Your Projects</h3><p>Create a card for each project and track its status and versions. This studio does not build APKs or modify app packages automatically.</p><input class="field" id="pName" placeholder="Project name"><select class="field" id="pStatus"><option>In development</option><option>Ready for testing</option><option>On hold</option></select><button class="action" id="pAdd">＋ Add Project</button><div id="pList"></div></div><div class="toolbox"><h3>Build Checklist</h3>${['Set the package name','Review permissions and avoid unnecessary requests','Test the interface on different screen sizes','Test offline mode, if available','Save a backup','Try installing on a test device'].map((x,i)=>`<label style="display:block;margin:9px"><input type="checkbox" class="apkcheck"> ${x}</label>`).join('')}<p id="pProgress" class="hint">0 of 6 steps</p></div>`);renderProjects();$('#pAdd').onclick=()=>{let n=$('#pName').value.trim();if(!n)return;let a=db.get('projects');a.unshift({n,status:$('#pStatus').value});db.set('projects',a);$('#pName').value='';renderProjects();log('Added APK project: '+n)};$$('.apkcheck').forEach(x=>x.onchange=()=>{$('#pProgress').textContent=$$('.apkcheck:checked').length+' of 6 steps completed'})},
terminal(){modal('Terminal X',`<p class="hint">Local educational simulation — it does not run system commands or connect externally.</p><div class="terminal" id="term">REVOX STUDIOS SANDBOX v2.0\nType help to see available commands.</div><div class="terminal-input"><input id="cmd" placeholder="help"><button class="action" id="exec">Run</button></div>`);let run=()=>{let c=$('#cmd').value.trim(),out=$('#term');if(!c)return;let map={help:'help | date | about | status | modules | tips | clear',about:'REVOX STUDIOS v2.0 — local productivity lab',status:'Core online / Storage local / Network access not used',modules:'APK Studio, Game Center, File Intelligence, Code Lab, Addon Forge',tips:'Use the activity log to track changes. Save your notes regularly.',date:new Date().toString()};out.textContent+=(out.textContent.endsWith('\\n')?'':'\\n')+'> '+c+(c==='clear'?'':'\\n'+(map[c]||'Unknown command. Type help.')+'\\n');out.scrollTop=out.scrollHeight;$('#cmd').value='';log('Terminal X: '+c)};$('#exec').onclick=run;$('#cmd').onkeydown=e=>{if(e.key==='Enter')run()}},
games(){modal('Game Center',`<div class="toolbox"><h3>Game Library</h3><input class="field" id="gName" placeholder="Game name"><input class="field" id="gGenre" placeholder="Genre / notes"><button class="action" id="gAdd">Add to Library</button><div id="gList"></div></div><div class="toolbox"><h3>Log a Gaming Session</h3><input class="field" id="gDuration" placeholder="Duration (e.g. 45 minutes)"><textarea class="field" id="gNote" placeholder="FPS notes, settings, or what you want to improve"></textarea><button class="action" id="gSession">Save Session</button><div id="sList"></div></div><p class="hint">A regular web app cannot read real FPS or directly change CODM settings. Use the official game and system tools.</p>`);renderGames();$('#gAdd').onclick=()=>{let n=$('#gName').value.trim();if(!n)return;let a=db.get('games');a.push({n,genre:$('#gGenre').value});db.set('games',a);$('#gName').value='';renderGames();log('Added game: '+n)};$('#gSession').onclick=()=>{let a=db.get('sessions');a.unshift({duration:$('#gDuration').value,note:$('#gNote').value,date:new Date().toLocaleDateString('en-US')});db.set('sessions',a);$('#gNote').value='';renderGames();log('Log a Gaming Session')}},
files(){modal('File Intelligence',`<div class="toolbox"><h3>Local File Explorer</h3><p>Choose files from your device. Basic file information is read in your browser and is never uploaded.</p><div class="filebox">Choose multiple files<br><input type="file" id="pick" multiple></div><div id="fList"></div></div><div class="toolbox"><h3>File Type Guide</h3><p>ZIP/RAR: Archives · APK: Android package · HTML/CSS/JS: Web files · PNG/JPG: Images · TXT/JSON: Data and text.</p><p class="hint">This version only displays file information. It does not extract archives, install APKs, or verify file safety.</p></div>`);$('#pick').onchange=e=>{$('#fList').innerHTML=[...e.target.files].map(f=>`<div class="logitem"><span>${esc(f.name)}<br><small>${esc(f.type||'Unknown type')}</small></span><b>${(f.size/1048576).toFixed(2)} MB</b></div>`).join('');log('Browsed '+e.target.files.length+' file')}},
code(){modal('Code Lab',`<div class="toolbox"><h3>HTML / CSS / JS Editor</h3><p class="hint">Write sample code and preview it in an isolated frame. Do not paste untrusted code.</p><textarea class="codearea" id="editor"><!doctype html>\n<html><body style="font-family:Arial;background:#10182b;color:white;text-align:center;padding:25px"><h1>NEXUS LAB</h1><p>Welcome to the Code Lab</p><button onclick="document.body.style.background='#26375d'">Change background</button></body></html></textarea><button class="action" id="preview">▶ Preview</button><button class="action" id="saveSnippet">Save as Snippet</button><iframe class="preview" id="frame" sandbox="allow-scripts"></iframe></div><div class="toolbox"><h3>Saved Snippets</h3><div id="snippets"></div></div>`);let render=()=>{$('#frame').srcdoc=$('#editor').value;log('Previewed code in Code Lab')};$('#preview').onclick=render;$('#saveSnippet').onclick=()=>{let a=db.get('snippets');a.unshift({name:'Snippet '+(a.length+1),code:$('#editor').value});db.set('snippets',a);renderSnippets();log('Saved code snippet')};render();renderSnippets()},
addons(){modal('Addon Forge — Add-on System',`<div class="toolbox"><p>Create organizational add-ons and personal shortcuts for your workspace. External files are not installed and unknown add-ons are not executed.</p><input class="field" id="aName" placeholder="Add-on name"><input class="field" id="aDesc" placeholder="Purpose"><button class="action" id="aSave">＋ Save Add-on</button><div id="aList"></div></div><div class="secret"><h3>Developer Portal</h3><p>Future releases may support interface templates, color packs, and a reviewed library of trusted add-ons.</p></div>`);renderAddons();$('#aSave').onclick=()=>{let n=$('#aName').value.trim();if(!n)return;let a=db.get('addons');a.push({n,d:$('#aDesc').value});db.set('addons',a);$('#aName').value='';$('#aDesc').value='';renderAddons();log('Created add-on: '+n)}},
notes(){modal('Notes',`<div class="toolbox"><input class="field" id="noteTitle" placeholder="Note title"><textarea class="field" id="noteBody" placeholder="Write your idea or note..."></textarea><button class="action" id="noteSave">Save Note</button><div id="noteList"></div></div>`);renderNotes();$('#noteSave').onclick=()=>{let t=$('#noteTitle').value.trim(),b=$('#noteBody').value.trim();if(!t&&!b)return;let a=db.get('notes');a.unshift({t:t||'Note',b,date:new Date().toLocaleDateString('en-US')});db.set('notes',a);$('#noteTitle').value='';$('#noteBody').value='';renderNotes();log('Saved note')}},
tasks(){modal('Task List',`<div class="toolbox"><input class="field" id="taskInput" placeholder="New task"><button class="action" id="taskAdd">Add Task</button><div id="taskList"></div></div>`);renderTasks();$('#taskAdd').onclick=()=>{let t=$('#taskInput').value.trim();if(!t)return;let a=db.get('tasks');a.push({t,done:false});db.set('tasks',a);$('#taskInput').value='';renderTasks();dashboard();log('Add Task')}},
vault(){modal('Secret Room ✦',`<div class="secret"><h3>✦ Secret Room — Level One</h3><p>Welcome, explorer. You found an old REVOX CORE log. First secret: the best tools are not the ones with the most buttons, but the ones that protect your work and help you understand what is happening.</p><p><b>Discovery code:</b> NX-ORIGIN-02</p><button class="action" id="claimSecret">Reveal Secret</button><div id="secretReward"></div></div><div class="toolbox"><h3>Your Secret Collection</h3><div id="secrets"></div></div>`);renderSecrets();$('#claimSecret').onclick=()=>{let a=db.get('secrets');if(!a.includes('NX-ORIGIN-02'))a.push('NX-ORIGIN-02');db.set('secrets',a);$('#secretReward').innerHTML='<p class="good">Badge unlocked: Core Explorer ✧</p>';renderSecrets();log('Secret discovered: Core Explorer')}},
stats(){modal('Workspace Statistics',`<div class="dashboard-grid"><div class="dashbox"><small>Projects</small><b>${db.get('projects').length}</b></div><div class="dashbox"><small>Notes</small><b>${db.get('notes').length}</b></div><div class="dashbox"><small>Tasks</small><b>${db.get('tasks').length}</b></div><div class="dashbox"><small>Sessions</small><b>${db.get('sessions').length}</b></div></div><p class="hint">Statistics are calculated from data stored locally in this browser.</p>`)},
settings(){modal('REVOX STUDIOS Settings',`<div class="toolbox"><h3>Appearance & Colors</h3><div class="color-swatches">${[['#080b16','#9d7cff','#59e6ed'],['#091a20','#42d6b5','#7cbcff'],['#160c20','#ff75c8','#b18aff'],['#10151c','#ffb86b','#75d6ff']].map((c,i)=>`<button class="swatch" style="background:linear-gradient(135deg,${c[1]},${c[2]})" data-palette="${i}" title="Palette ${i+1}"></button>`).join('')}</div><button class="action" id="lightMode">Toggle Light / Dark Mode</button></div><div class="toolbox"><h3>Privacy & Data</h3><p>Project and note data is stored locally in this browser.</p><button class="action danger" id="exportData">Export JSON Backup</button><button class="action danger" id="resetData">Erase All REVOX STUDIOS Data</button></div><div class="toolbox"><h3>About</h3><p>REVOX STUDIOS — a personal local toolkit. Some advanced system features require a native Android app and explicit permissions.</p></div>`);$$('[data-palette]').forEach(b=>b.onclick=()=>{document.documentElement.dataset.palette=b.dataset.palette;db.set('palette',b.dataset.palette);log('Changed color palette')});$('#lightMode').onclick=()=>document.body.classList.toggle('light');$('#exportData').onclick=()=>{let data={};['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets'].forEach(k=>data[k]=db.get(k));let blob=new Blob([JSON.stringify(data,null,2)],{type:'application/json'}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='nexus-x-backup.json';a.click();URL.revokeObjectURL(url);log('Exported backup')};$('#resetData').onclick=()=>{if(confirm('Are you sure? This will erase local REVOX STUDIOS data.')){Object.keys(localStorage).filter(k=>k.startsWith('nx2_')).forEach(k=>localStorage.removeItem(k));log('Reset Data')}}}
};

// Share the legacy module registry with the V17/V18 command shell and add-on modules.
// All versions now extend the same object, so shell shortcuts invoke the real handlers.
window.modules = modules;

function renderProjects(){let el=$('#pList');if(!el)return;el.innerHTML=db.get('projects').map((p,i)=>`<div class="projectrow"><span style="flex:1">▣ ${esc(p.n)} <small>${esc(p.status)}</small></span><button class="textbtn danger" data-rm="${i}">Delete</button></div>`).join('')||'<div class="empty">No projects yet.</div>';$$('[data-rm]').forEach(b=>b.onclick=()=>{let a=db.get('projects');a.splice(+b.dataset.rm,1);db.set('projects',a);renderProjects();dashboard()})}
function renderGames(){let gl=$('#gList'),sl=$('#sList');if(gl)gl.innerHTML=db.get('games').map(g=>`<div class="logitem"><span>${esc(g.n)} <small>${esc(g.genre||'')}</small></span></div>`).join('')||'<div class="empty">The library is empty.</div>';if(sl)sl.innerHTML=db.get('sessions').slice(0,6).map(s=>`<div class="logitem"><span>${esc(s.duration||'session')}<br><small>${esc(s.note||'No notes')}</small></span><small>${esc(s.date)}</small></div>`).join('')||'<div class="empty">No gaming sessions yet.</div>'}
function renderAddons(){let el=$('#aList')||$('#addonList');if(!el)return;el.innerHTML=db.get('addons').map((a,i)=>`<div class="logitem"><span>✣ ${esc(a.n)}<br><small>${esc(a.d||'Personal shortcut')}</small></span><button class="textbtn danger" data-addonrm="${i}">Delete</button></div>`).join('')||'<div class="empty">No saved add-ons.</div>';$$('[data-addonrm]').forEach(b=>b.onclick=()=>{let a=db.get('addons');a.splice(+b.dataset.addonrm,1);db.set('addons',a);renderAddons()})}
function renderNotes(){let el=$('#noteList');if(!el)return;el.innerHTML=db.get('notes').map((n,i)=>`<div class="noteitem"><span><b>${esc(n.t)}</b><br>${esc(n.b)}<br><small>${esc(n.date)}</small></span><button class="textbtn danger" data-notedel="${i}">×</button></div>`).join('')||'<div class="empty">Your notebook is empty.</div>';$$('[data-notedel]').forEach(b=>b.onclick=()=>{let a=db.get('notes');a.splice(+b.dataset.notedel,1);db.set('notes',a);renderNotes();dashboard()})}
function renderTasks(){let el=$('#taskList');if(!el)return;el.innerHTML=db.get('tasks').map((t,i)=>`<div class="taskrow ${t.done?'done':''}"><input type="checkbox" data-task="${i}" ${t.done?'checked':''}><span>${esc(t.t)}</span><button class="textbtn danger" data-taskdel="${i}">×</button></div>`).join('')||'<div class="empty">No tasks.</div>';$$('[data-task]').forEach(b=>b.onchange=()=>{let a=db.get('tasks');a[+b.dataset.task].done=b.checked;db.set('tasks',a);renderTasks();dashboard()});$$('[data-taskdel]').forEach(b=>b.onclick=()=>{let a=db.get('tasks');a.splice(+b.dataset.taskdel,1);db.set('tasks',a);renderTasks();dashboard()})}
function renderSnippets(){let el=$('#snippets');if(!el)return;el.innerHTML=db.get('snippets').map((s,i)=>`<button class="action" data-snippet="${i}">${esc(s.name)}</button>`).join('')||'<div class="empty">No snippets saved.</div>';$$('[data-snippet]').forEach(b=>b.onclick=()=>{$('#editor').value=db.get('snippets')[+b.dataset.snippet].code;$('#frame').srcdoc=$('#editor').value})}
function renderSecrets(){let el=$('#secrets');if(el)el.innerHTML=db.get('secrets').map(s=>`<span class="chip">${esc(s)}</span>`).join('')||'<small class="muted">No secrets discovered yet.</small>'}

// REVOX STUDIOS V3 — safer APK preflight, addon templates, and persistent settings
modules.apk=function(){
 modal('APK Studio — Pre-installation Check',`
 <div class="toolbox"><h3>APK File Checker</h3>
 <p>Choose an APK file from your device for a basic structure and size check. This does not install the app or guarantee that it is error-free or malware-free.</p>
 <input class="field" type="file" id="apkPick" accept=".apk,application/vnd.android.package-archive">
 <div id="apkReport" class="reportbox">No file selected yet.</div></div>
 <div class="toolbox"><h3>Installation Troubleshooting Checklist</h3>
 <ul class="checklist"><li>Make sure the download completed without interruption.</li><li>Make sure enough storage space is available.</li><li>Use a version compatible with your Android release and device architecture.</li><li>Do not remove the old version until you have verified the new one.</li><li>Download APK files only from the developer or a trusted store.</li></ul>
 <p class="hint">Errors such as “App not installed” may be caused by a different signing key, an incompatible Android version, or a damaged file. This checker cannot repair an APK or create a new signature.</p></div>
 <div class="toolbox"><h3>APK Project Log</h3><input class="field" id="pName" placeholder="Project name"><select class="field" id="pStatus"><option>In development</option><option>Ready for testing</option><option>On hold</option></select><button class="action" id="pAdd">＋ Add Project</button><div id="pList"></div></div>`);
 renderProjects();
 $('#pAdd').onclick=()=>{let n=$('#pName').value.trim();if(!n)return;let a=db.get('projects');a.unshift({n,status:$('#pStatus').value});db.set('projects',a);$('#pName').value='';renderProjects();log('Added APK project: '+n)};
 $('#apkPick').onchange=async e=>{
  const f=e.target.files[0],r=$('#apkReport'); if(!f)return;
  const size=(f.size/1048576).toFixed(2);
  if(!f.name.toLowerCase().endsWith('.apk')){r.innerHTML='<b class="danger">The file does not have an APK extension.</b>';return}
  if(f.size<1024){r.innerHTML='<b class="danger">The file is very small and the download may be incomplete.</b>';return}
  try{
   const b=await f.slice(0,8).arrayBuffer(),v=new Uint8Array(b);
   const zip=v.length>=4&&v[0]===0x50&&v[1]===0x4b&&[0x03,0x05,0x07].includes(v[2])&&[0x04,0x06,0x08].includes(v[3]);
   r.innerHTML=`<b>${esc(f.name)}</b><p>Size: ${size} MB</p><p>ZIP signature: ${zip?'<span class="good">Detected (basic check)</span>':'<span class="danger">Unknown — the file may be damaged or not a valid APK</span>'}</p><p class="hint">This is only a preliminary check. The package is not extracted, and its certificate or device compatibility is not verified.</p>`;
   log('Basic file check: APK: '+f.name);
  }catch(err){r.textContent='Could not read the file in the browser.'}
 };
};
modules.files=function(){
 modal('File Intelligence — File Check',`<div class="toolbox"><h3>Local File Check</h3><p>Files stay on your device. The app displays basic information only and does not upload anything to a server.</p><input type="file" id="pick" class="field" multiple><div id="fList"></div></div>
 <div class="toolbox"><h3>Safety Guidelines</h3><p>Do not install APKs from unknown sources. Check the developer name, permissions, and download source. A preliminary check is not a security certification.</p></div>`);
 $('#pick').onchange=e=>{$('#fList').innerHTML=[...e.target.files].map(f=>`<div class="logitem"><span>${esc(f.name)}<br><small>${esc(f.type||'Unknown type')}</small></span><b>${(f.size/1048576).toFixed(2)} MB</b></div>`).join('');log('Browsed '+e.target.files.length+' file')};
};
modules.addons=function(){
 const templates=[['Project Monitor','Project status and notes'],['UI Template','Shortcut for planning a new screen'],['Color Pack','Save a workspace color palette'],['APK Test Checklist','Review steps before installation']];
 modal('Addon Forge — Addon Forge',`<div class="toolbox"><h3>Ready-made Add-ons</h3><p>Safe organizational templates saved inside REVOX STUDIOS.</p><div id="addonTemplates">${templates.map((t,i)=>`<div class="logitem"><span><b>${t[0]}</b><br><small>${t[1]}</small></span><button class="action" data-template="${i}">Add</button></div>`).join('')}</div></div>
 <div class="toolbox"><h3>Create a Personal Add-on</h3><input class="field" id="aName" placeholder="Add-on name"><input class="field" id="aDesc" placeholder="Describe its purpose"><button class="action" id="aSave">＋ Save Add-on</button><div id="aList"></div></div>
 <p class="hint">Add-ons do not run APK files or external code. This protects your data from unknown add-ons.</p>`);
 renderAddons();
 $$('[data-template]').forEach(b=>b.onclick=()=>{let t=templates[+b.dataset.template],a=db.get('addons');a.push({n:t[0],d:t[1]});db.set('addons',a);renderAddons();log('Added add-on template: '+t[0])});
 $('#aSave').onclick=()=>{let n=$('#aName').value.trim();if(!n)return;let a=db.get('addons');a.push({n,d:$('#aDesc').value.trim()});db.set('addons',a);$('#aName').value='';$('#aDesc').value='';renderAddons();log('Created add-on: '+n)};
};
modules.settings=function(){
 const saved=db.get('prefs',{palette:db.get('palette','0'),light:false,density:'normal',motion:true});
 modal('REVOX STUDIOS Settings',`<div class="toolbox"><h3>Appearance</h3><p>Color palettes</p><div class="color-swatches">${[['#9d7cff','#59e6ed'],['#42d6b5','#7cbcff'],['#ff75c8','#b18aff'],['#ffb86b','#75d6ff'],['#7da7ff','#a5e6a0']].map((c,i)=>`<button class="swatch" style="background:linear-gradient(135deg,${c[0]},${c[1]})" data-palette="${i}" title="Palette ${i+1}"></button>`).join('')}</div>
 <label class="settingrow">Light mode <input type="checkbox" id="prefLight" ${saved.light?'checked':''}></label>
 <label class="settingrow">Reduce motion <input type="checkbox" id="prefMotion" ${saved.motion?'':'checked'}></label>
 <label class="settingrow">Interface size <select id="prefDensity"><option value="normal">Normal</option><option value="compact">Compact</option><option value="large">Large</option></select></label></div>
 <div class="toolbox"><h3>Data & Backup</h3><p>All data is stored locally in this browser.</p><button class="action" id="exportData">Export JSON Backup</button><label class="action importlabel">Import Backup<input type="file" id="importData" accept=".json,application/json"></label><button class="action danger" id="resetData">Erase All Data</button></div>
 <div class="toolbox"><h3>Version Information</h3><p>REVOX STUDIOS V3 — APK Guard. It does not build APKs or guarantee installation fixes; it helps you review files and settings.</p></div>`);
 $('#prefDensity').value=saved.density||'normal';
 function savePrefs(){let p={palette:db.get('palette','0'),light:$('#prefLight').checked,motion:$('#prefMotion').checked,density:$('#prefDensity').value};db.set('prefs',p);document.body.classList.toggle('light',p.light);document.body.classList.toggle('reduce-motion',!p.motion);document.body.dataset.density=p.density}
 $$('[data-palette]').forEach(b=>b.onclick=()=>{document.documentElement.dataset.palette=b.dataset.palette;db.set('palette',b.dataset.palette);savePrefs();log('Changed color palette')});
 ['prefLight','prefMotion','prefDensity'].forEach(id=>$('#'+id).onchange=savePrefs);
 $('#exportData').onclick=()=>{let data={version:3};['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','prefs','palette'].forEach(k=>data[k]=db.get(k));let blob=new Blob([JSON.stringify(data,null,2)],{type:'application/json'}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='nexus-x-v3-backup.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1500);log('Exported backup')};
 $('#importData').onchange=async e=>{let f=e.target.files[0];if(!f)return;try{let d=JSON.parse(await f.text()),keys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','prefs','palette'];keys.forEach(k=>{if(k in d)db.set(k,d[k])});alert('Supported data was imported.');location.reload()}catch{alert('The backup file is invalid.')}};
 $('#resetData').onclick=()=>{if(confirm('Confirm erasing local REVOX STUDIOS data?')){Object.keys(localStorage).filter(k=>k.startsWith('nx2_')).forEach(k=>localStorage.removeItem(k));location.reload()}};
 savePrefs();
};

$$('.module').forEach(el=>el.onclick=()=>modules[el.dataset.module]());$$('.quick').forEach(b=>b.onclick=()=>modules[b.dataset.module]());
$$('.worktile').forEach(b=>b.onclick=()=>{$$('.worktile').forEach(x=>x.classList.remove('selected'));b.classList.add('selected');let n={dev:'وضع التطوير مفعّل: اختصارات المشاريع ومختبر البرمجة جاهزان.',game:'وضع الألعاب مفعّل: مركز الألعاب وسجل الجلسات جاهزان.',files:'وضع الملفات مفعّل: ذكاء الملفات جاهز للاستخدام.',creative:'وضع الإبداع مفعّل: الملاحظات والمهام والخزنة جاهزة.'};$('#modeNote').textContent=n[b.dataset.mode];log('Workspace changed: '+b.dataset.mode)});
$$('[data-jump]').forEach(b=>b.onclick=()=>document.getElementById(b.dataset.jump).scrollIntoView({behavior:'smooth'}));
$('#clearLog').onclick=()=>{db.set('logs',[]);renderLogs()};$('#themeBtn').onclick=()=>document.body.classList.toggle('light');$('#settingsBtn').onclick=()=>modules.settings();$('#quickSearch').onclick=()=>{modal('Quick Search',`<input class="searchbox" id="searchInput" placeholder="Search for a module or section..."><div id="searchResults" class="toolbox"></div>`);let search=()=>{let q=$('#searchInput').value.toLowerCase(),items=[['APK Studio','apk'],['Terminal X','terminal'],['Game Center','games'],['File Intelligence','files'],['Code Lab','code'],['Addon Forge','addons'],['Notes','notes'],['Secret Room','vault'],['Tasks','tasks'],['Statistics','stats']];$('#searchResults').innerHTML=items.filter(x=>x[0].toLowerCase().includes(q)).map(x=>`<button class="action" data-result="${x[1]}">${x[0]}</button>`).join('')||'No results found';$$('[data-result]').forEach(b=>b.onclick=()=>{close();modules[b.dataset.result]()})};$('#searchInput').oninput=search;search()};
$('#addAddon').onclick=()=>{let n=$('#addonName').value.trim();if(!n)return;let a=db.get('addons');a.push({n,d:$('#addonDesc').value});db.set('addons',a);$('#addonName').value='';$('#addonDesc').value='';renderAddons();log('Added shortcut: '+n)};
if(db.get('palette',null)!==null)document.documentElement.dataset.palette=db.get('palette');
renderLogs();dashboard();


/* ===== REVOX STUDIOS V4 REPAIR LAYER =====
   Defensive storage, consistent preferences, safer file checks,
   robust backup validation, and global button/error handling.
*/
(function(){
  'use strict';
  const $v4 = s => document.querySelector(s);
  const $$v4 = s => [...document.querySelectorAll(s)];
  const DB_PREFIX = 'nx2_';
  const DEFAULTS = {
    projects:[], games:[], sessions:[], notes:[], tasks:[],
    addons:[], logs:[], snippets:[], secrets:[]
  };
  const safeParse = (value, fallback) => {
    try { const v = JSON.parse(value); return v == null ? fallback : v; }
    catch { return fallback; }
  };

  // Keep the original storage namespace so existing V3 data is preserved.
  db.get = function(key, fallback){
    const base = Object.prototype.hasOwnProperty.call(DEFAULTS, key) ? DEFAULTS[key] : fallback;
    try {
      const fallbackValue = base === undefined ? [] : structuredCloneSafe(base);
      const raw = localStorage.getItem(DB_PREFIX + key);
      const parsed = raw === null ? fallbackValue : safeParse(raw, fallbackValue);
      return window.NexusStorageGuard
        ? window.NexusStorageGuard.normalize(key, parsed, fallbackValue)
        : parsed;
    } catch(err) {
      console.warn('NEXUS storage read:', err);
      return base === undefined ? [] : structuredCloneSafe(base);
    }
  };
  db.set = function(key, value){
    try {
      localStorage.setItem(DB_PREFIX + key, JSON.stringify(value));
      return true;
    } catch(err) {
      console.warn('NEXUS storage write:', err);
      notifyV4('Save failed. Storage may be full or unavailable.');
      return false;
    }
  };
  function structuredCloneSafe(v){ return JSON.parse(JSON.stringify(v)); }

  function notifyV4(message){
    let n = $v4('#nxToast');
    if(!n){
      n = document.createElement('div');
      n.id = 'nxToast';
      n.className = 'nx-toast';
      n.setAttribute('role','status');
      document.body.appendChild(n);
    }
    n.textContent = message;
    n.classList.add('show');
    clearTimeout(notifyV4.timer);
    notifyV4.timer = setTimeout(()=>n.classList.remove('show'), 2600);
  }
  window.addEventListener('error', e => {
    console.error('NEXUS runtime error:', e.error || e.message);
    notifyV4('An unexpected error occurred. Details were logged to the console.');
  });
  window.addEventListener('unhandledrejection', e => {
    console.error('NEXUS async error:', e.reason);
    notifyV4('Could not complete the operation. Check the file or try again.');
  });

  // Apply all persisted visual preferences on every launch.
  function applyPrefs(){
    const p = db.get('prefs', {palette: db.get('palette','0'), light:false, motion:true, density:'normal'});
    document.documentElement.dataset.palette = String(p.palette ?? db.get('palette','0'));
    document.body.classList.toggle('light', !!p.light);
    document.body.classList.toggle('reduce-motion', p.motion === false);
    document.body.dataset.density = ['normal','compact','large'].includes(p.density) ? p.density : 'normal';
    const theme = $v4('#themeBtn');
    if(theme) theme.setAttribute('aria-label', p.light ? 'Light mode' : 'Dark mode');
  }
  function storePrefs(patch){
    const old = db.get('prefs', {palette:db.get('palette','0'),light:false,motion:true,density:'normal'});
    const next = Object.assign({}, old, patch);
    db.set('prefs', next);
    db.set('palette', String(next.palette));
   
 applyPrefs();
    return next;
  }

  // Replace theme toggle so it persists and stays in sync with Settings.
  if($v4('#themeBtn')){
    $v4('#themeBtn').onclick = () => {
      const p = db.get('prefs', {palette:db.get('palette','0'),light:false,motion:true,density:'normal'});
      storePrefs({light: !p.light});
      notifyV4('Appearance saved');
    };
  }

  // Safer, complete-ish ZIP container preflight for APKs: checks local header and EOCD marker.
  // It is still not an Android package/signature/compatibility validator.
  modules.apk = function(){
    modal('APK Studio — Pre-installation Check', `
      <div class="toolbox">
        <h3>Enhanced APK Checker</h3>
        <p>Choose an APK file. The checker reviews its filename, size, ZIP header, and archive ending. The file is not installed, executed, or uploaded.</p>
        <input class="field" type="file" id="apkPickV4" accept=".apk,application/vnd.android.package-archive">
        <div id="apkReportV4" class="reportbox">Waiting for a file selection APK.</div>
      </div>
      <div class="toolbox"><h3>Common Installation Issues</h3>
        <ul class="checklist">
          <li>Incomplete download or damaged file.</li><li>Insufficient storage space.</li>
          <li>Incompatible Android version or architecture.</li><li>Signing conflict with an already installed version.</li>
          <li>A split package requires all parts together; it is not a standalone APK.</li>
        </ul>
        <p class="hint">This check does not read AndroidManifest.xml or verify the signing certificate or app integrity. A basic pass does not guarantee installation.</p>
      </div>
      <div class="toolbox"><h3>Your Projects</h3>
        <input class="field" id="pName" placeholder="Project name">
        <select class="field" id="pStatus"><option>In development</option><option>Ready for testing</option><option>On hold</option></select>
        <button type="button" class="action" id="pAdd">＋ Add Project</button><div id="pList"></div>
      </div>`);
    renderProjects();
    const add = $v4('#pAdd');
    if(add) add.onclick = () => {
      const n = $v4('#pName').value.trim();
      if(!n){notifyV4('Enter a project name first');return;}
      const a = db.get('projects'); a.unshift({n,status:$v4('#pStatus').value});
      if(db.set('projects',a)){ $v4('#pName').value=''; renderProjects(); log('Added APK project: '+n); }
    };
    const pick = $v4('#apkPickV4');
    pick.onchange = async e => {
      const f=e.target.files && e.target.files[0], box=$v4('#apkReportV4');
      if(!f) return;
      box.textContent='Checking the file locally...';
      const nameOK=/\.apk$/i.test(f.name);
      const sizeOK=f.size>=1024;
      if(!nameOK || !sizeOK){
        box.innerHTML=`<b class="danger">${!nameOK?'The file extension is not APK.':'The file is very small and may be incomplete.'}</b>`;
        return;
      }
      try{
        const head=new Uint8Array(await f.slice(0,8).arrayBuffer());
        const tailStart=Math.max(0,f.size-65557);
        const tail=new Uint8Array(await f.slice(tailStart).arrayBuffer());
        const localHeader=head.length>=4 && head[0]===0x50 && head[1]===0x4b && [0x03,0x05,0x07].includes(head[2]) && [0x04,0x06,0x08].includes(head[3]);
        let eocd=false;
        for(let i=tail.length-22;i>=Math.max(0,tail.length-65557);i--){
          if(tail[i]===0x50 && tail[i+1]===0x4b && tail[i+2]===0x05 && tail[i+3]===0x06){eocd=true;break;}
        }
        const mb=(f.size/1048576).toFixed(2);
        box.innerHTML=`<b>${esc(f.name)}</b>
          <p>Size: ${mb} MB</p>
          <p>ZIP header: ${localHeader?'<span class="good">Found</span>':'<span class="danger">Unclear</span>'}</p>
          <p>Archive end marker: ${eocd?'<span class="good">Found</span>':'<span class="danger">Not found</span>'}</p>
          <p class="hint">${localHeader&&eocd?'ZIP structure looks plausible at a basic level.':'The file may be incomplete or not a valid APK archive.'} This does not verify APK contents or compatibility with your phone.</p>`;
        log('APK check V4: '+f.name);
      }catch(err){box.textContent='Could not read the file. Try another copy from a trusted source.';}
    };
  };

  // File explorer: avoid unsafe HTML interpolation and show readable metadata.
  modules.files = function(){
    modal('File Intelligence — File Explorer', `
      <div class="toolbox"><h3>Choose Files</h3><p>Names and sizes are read locally in the browser.</p>
      <input type="file" id="pickV4" class="field" multiple><div id="fListV4"></div></div>
      <div class="toolbox"><h3>Important</h3><p>This section does not extract archives, install apps, or provide a security certification. Do not open files from unknown sources.</p></div>`);
    $v4('#pickV4').onchange=e=>{
      const files=[...(e.target.files||[])];
      $v4('#fListV4').innerHTML=files.map(f=>`<div class="logitem"><span>${esc(f.name)}<br><small>${esc(f.type||'Unknown type')}</small></span><b>${(f.size/1048576).toFixed(2)} MB</b></div>`).join('')||'<p class="empty">No files selected.</p>';
      if(files.length) log('Browsed '+files.length+' file');
    };
  };

  // Addon Forge: duplicate protection, edit/remove, templates, and input validation.
  modules.addons = function(){
    const templates=[
      ['Project Monitor','Project status and notes'],
      ['UI Template','Shortcut for planning a new screen'],
      ['Color Pack','Save a workspace color palette'],
      ['APK Test Checklist','Review steps before installation'],
      ['Idea Notebook','A quick place to save ideas']
    ];
    modal('Addon Forge — Addon Forge',`
      <div class="toolbox"><h3>Ready-made Templates</h3><div class="templategrid">
      ${templates.map((t,i)=>`<div class="logitem"><span><b>${esc(t[0])}</b><br><small>${esc(t[1])}</small></span><button type="button" class="action" data-template-v4="${i}">Add</button></div>`).join('')}
      </div></div>
      <div class="toolbox"><h3>Create Add-on</h3><input class="field" id="aNameV4" maxlength="40" placeholder="Add-on name">
      <input class="field" id="aDescV4" maxlength="120" placeholder="Describe the function">
      <button type="button" class="action" id="aSaveV4">＋ Save Add-on</button><div id="aListV4"></div></div>
      <p class="hint">Add-ons are organizational tools inside REVOX STUDIOS only; they do not run external files or unknown code.</p>`);
    const list=()=> {
      const a=db.get('addons');
      $v4('#aListV4').innerHTML=a.map((x,i)=>`<div class="logitem"><span><b>${esc(x.n)}</b><br><small>${esc(x.d||'Personal Add-on')}</small></span><span><button type="button" class="action" data-edit-addon="${i}">Edit</button><button type="button" class="action danger" data-del-addon="${i}">Delete</button></span></div>`).join('')||'<div class="empty">No saved add-ons.</div>';
      $$v4('[data-edit-addon]').forEach(b=>b.onclick=()=>{
        const i=+b.dataset.editAddon, a=db.get('addons'), x=a[i]; if(!x)return;
        const n=prompt('Add-on name:',x.n)||x.n, d=prompt('Add-on description:',x.d||'') ?? (x.d||'');
        a[i]={n:n.trim()||x.n,d}; db.set('addons',a); list(); log('Edit Add-on: '+a[i].n);
      });
      $$v4('[data-del-addon]').forEach(b=>b.onclick=()=>{
        const i=+b.dataset.delAddon, a=db.get('addons'); if(!a[i])return;
        if(confirm('Delete this add-on?')){const x=a.splice(i,1)[0];db.set('addons',a);list();log('Deleted add-on: '+x.n);}
      });
    };
    $$v4('[data-template-v4]').forEach(b=>b.onclick=()=>{
      const t=templates[+b.dataset.templateV4],a=db.get('addons');
      if(a.some(x=>String(x.n).toLowerCase()===t[0].toLowerCase())){notifyV4('This add-on already exists');return;}
      a.push({n:t[0],d:t[1]});db.set('addons',a);list();log('Add Template: '+t[0]);
    });
    $v4('#aSaveV4').onclick=()=>{
      const n=$v4('#aNameV4').value.trim(),d=$v4('#aDescV4').value.trim();
      if(!n){notifyV4('Enter Add-on name');return;}
      const a=db.get('addons');
      if(a.some(x=>String(x.n).toLowerCase()===n.toLowerCase())){notifyV4('That add-on name is already in use');return;}
      a.push({n,d});db.set('addons',a);$v4('#aNameV4').value='';$v4('#aDescV4').value='';list();log('Created add-on: '+n);
    };
    list();
  };

  // Settings with reliable live preview, import validation, export, reset, and theme sync.
  modules.settings = function(){
    const saved=db.get('prefs',{palette:db.get('palette','0'),light:false,motion:true,density:'normal'});
    const palettes=[['#9d7cff','#59e6ed'],['#42d6b5','#7cbcff'],['#ff75c8','#b18aff'],['#ffb86b','#75d6ff'],['#7da7ff','#a5e6a0']];
    modal('REVOX STUDIOS Settings V6',`
      <div class="toolbox"><h3>Colors & Appearance</h3><div class="color-swatches">
      ${palettes.map((c,i)=>`<button type="button" class="swatch" style="background:linear-gradient(135deg,${c[0]},${c[1]})" data-palette-v4="${i}" aria-label="Color Palette ${i+1}"></button>`).join('')}</div>
      <label class="settingrow">Light mode <input type="checkbox" id="prefLightV4" ${saved.light?'checked':''}></label>
      <label class="settingrow">Reduce motion <input type="checkbox" id="prefMotionV4" ${saved.motion===false?'':'checked'}></label>
      <label class="settingrow">Interface size <select id="prefDensityV4"><option value="normal">Normal</option><option value="compact">Compact</option><option value="large">Large</option></select></label>
      </div>
      <div class="toolbox"><h3>Backup</h3><button type="button" class="action" id="exportV4">Export Backup JSON</button>
      <label class="action importlabel">Import Backup JSON<input type="file" id="importV4" accept=".json,application/json"></label>
      <button type="button" class="action danger" id="resetV4">Reset Data</button></div>
      <div class="toolbox"><h3>About REVOX STUDIOS</h3><p>V4.0 — Local web project. It does not turn itself into an APK or have native Android permissions.</p></div>`);
    const density=$v4('#prefDensityV4'); density.value=['normal','compact','large'].includes(saved.density)?saved.density:'normal';
    const current=()=>({
      palette:db.get('palette','0'),
      light:$v4('#prefLightV4').checked,
      motion:$v4('#prefMotionV4').checked,
      density:density.value
    });
    const save=()=>{storePrefs(current());notifyV4('Settings saved');};
    ['prefLightV4','prefMotionV4'].forEach(id=>$v4('#'+id).onchange=save);
    density.onchange=save;
    $$v4('[data-palette-v4]').forEach(b=>b.onclick=()=>{storePrefs({...current(),palette:b.dataset.paletteV4});log('Changed color palette');notifyV4('Color palette applied');});
    $v4('#exportV4').onclick=()=>{
      const keys=Object.keys(DEFAULTS).concat(['prefs','palette','arcadeBest','arcadeAwards','arcadeLastPlayed','missionXP','dailyMissionState']);
      const data={app:'REVOX STUDIOS',version:6,exportedAt:new Date().toISOString(),data:{}};
      keys.forEach(k=>data.data[k]=db.get(k));
      const blob=new Blob([JSON.stringify(data,null,2)],{type:'application/json'});
      const url=URL.createObjectURL(blob),a=document.createElement('a');
      a.href=url;a.download='nexus-x-v6-backup.json';document.body.appendChild(a);a.click();a.remove();
      setTimeout(()=>URL.revokeObjectURL(url),2000);log('Exported backup V4');
    };
    $v4('#importV4').onchange=async e=>{
      const f=e.target.files?.[0];if(!f)return;
      if(f.size>5*1024*1024){notifyV4('Backup exceeds the 5 MB limit');e.target.value='';return;}
      try{
        const parsed=JSON.parse(await f.text()), data=parsed.data||parsed;
        if(!data||typeof data!=='object'||Array.isArray(data))throw new Error('bad backup');
        const allowed=Object.keys(DEFAULTS).concat(['prefs','palette']);
        let count=0;
        allowed.forEach(k=>{
          if(Object.prototype.hasOwnProperty.call(data,k)){
            const value=data[k];
            if(k==='prefs' && (!value || typeof value!=='object' || Array.isArray(value)))return;
            if(k!=='prefs' && k!=='palette' && !Array.isArray(value))return;
            db.set(k,value);count++;
          }
        });
        if(!count)throw new Error('empty backup');
        applyPrefs();notifyV4('Imported '+count+' items.');log('Import Backup');setTimeout(()=>location.reload(),700);
      }catch(err){notifyV4('Backup file is invalid or contains no data REVOX STUDIOS');}
      e.target.value='';
    };
    $v4('#resetV4').onclick=()=>{
      if(!confirm('This will delete REVOX STUDIOS data stored in this browser. Do you want to continue?'))return;
      Object.keys(localStorage).filter(k=>k.startsWith(DB_PREFIX)).forEach(k=>localStorage.removeItem(k));
      notifyV4('Completed Reset workspace data reset');setTimeout(()=>location.reload(),500);
    };
    applyPrefs();
  };

  // Repair navigation and close behavior, add keyboard escape, avoid dead clicks.
  if($v4('#closeModal')) $v4('#closeModal').onclick=close;
  if($v4('#modal')) $v4('#modal').onclick=e=>{if(e.target.id==='modal')close();};
  document.addEventListener('keydown',e=>{if(e.key==='Escape')close();});
  $$v4('[data-jump]').forEach(b=>b.onclick=()=>{
    const target=document.getElementById(b.dataset.jump);
    if(target) target.scrollIntoView({behavior:document.body.classList.contains('reduce-motion')?'auto':'smooth',block:'start'});
  });
  const searchBtn=$v4('#quickSearch');
  if(searchBtn) searchBtn.onclick=()=>{
    modal('Quick Search',`<input class="searchbox" id="searchInputV4" placeholder="Search for a tool or section..."><div id="searchResultsV4" class="toolbox"></div>`);
    const items=[['APK Studio','apk'],['Terminal X','terminal'],['Game Center','games'],['File Intelligence','files'],['Code Lab','code'],['Addon Forge','addons'],['Notes','notes'],['Secret Room','vault'],['Tasks','tasks'],['Statistics','stats'],['Settings','settings']];
    const run=()=>{
      const q=$v4('#searchInputV4').value.trim().toLocaleLowerCase('en-US');
      $v4('#searchResultsV4').innerHTML=items.filter(x=>x[0].toLocaleLowerCase('en-US').includes(q)).map(x=>`<button type="button" class="action" data-search-v4="${x[1]}">${esc(x[0])}</button>`).join('')||'<p class="empty">No results found.</p>';
      $$v4('[data-search-v4]').forEach(b=>b.onclick=()=>{close();modules[b.dataset.searchV4]();});
    };
    $v4('#searchInputV4').oninput=run;run();$v4('#searchInputV4').focus();
  };
  if($v4('#clearLog')) $v4('#clearLog').onclick=()=>{
    if(!db.get('logs').length){notifyV4('The log is already empty');return;}
    if(confirm('Clear only the activity log?')){db.set('logs',[]);renderLogs();notifyV4('Activity log cleared');}
  };
  if($v4('#addAddon')) $v4('#addAddon').onclick=()=>{
    const n=$v4('#addonName').value.trim(), d=$v4('#addonDesc').value.trim();
    if(!n){notifyV4('Enter Add-on name first');return;}
    const a=db.get('addons');
    if(a.some(x=>String(x.n).toLowerCase()===n.toLowerCase())){notifyV4('This add-on already exists');return;}
    a.push({n,d});
    if(db.set('addons',a)){
      $v4('#addonName').value='';$v4('#addonDesc').value='';
      renderAddons();log('Added shortcut: '+n);notifyV4('Completed Add shortcut');
    }
  };

  // Keep data counters and log rendering stable even if a stored value is malformed.
  try{applyPrefs();renderLogs();dashboard();}catch(err){console.error(err);}
  if('serviceWorker' in navigator && (location.protocol==='https:' || location.hostname==='localhost')){
    window.addEventListener('load',()=>navigator.serviceWorker.register('./sw.js').catch(err=>console.warn('SW:',err)));
  }
})();


/* ===== REVOX STUDIOS V5 — stability + Arcade Lab ===== */
(function(){
  'use strict';
  const q=s=>document.querySelector(s), qa=s=>[...document.querySelectorAll(s)];
  const defaults={projects:[],games:[],sessions:[],notes:[],tasks:[],addons:[],logs:[],snippets:[],secrets:[]};
  const oldGet=db.get.bind(db), oldSet=db.set.bind(db);
  db.get=function(k,d){
    const fallback=Object.prototype.hasOwnProperty.call(defaults,k)?defaults[k]:(d===undefined?[]:d);
    try{
      const raw=localStorage.getItem('nx2_'+k);
      if(raw===null)return JSON.parse(JSON.stringify(fallback));
      const val=JSON.parse(raw);
      if(Object.prototype.hasOwnProperty.call(defaults,k) && !Array.isArray(val))return JSON.parse(JSON.stringify(fallback));
      if(k==='prefs' && (!val || typeof val!=='object' || Array.isArray(val)))return fallback;
      return val;
    }catch(e){console.warn('NEXUS invalid local data:',k,e);return JSON.parse(JSON.stringify(fallback));}
  };
  db.set=function(k,v){
    try{localStorage.setItem('nx2_'+k,JSON.stringify(v));return true;}
    catch(e){console.warn('NEXUS save failed:',e);if(typeof notifyV4==='function')notifyV4('Unable to Save: Not enough storage space.');return false;}
  };

  // Add a fun, fully local mini challenge.
  modules.arcade=function(){
    modal('Arcade Lab — Core Challenge',`
      <div class="toolbox arcade-hero">
        <div class="arcade-orb">RX</div>
        <h3>Memory Challenge</h3>
        <p>Watch the color sequence, then tap the colors in the correct order. Each round increases the challenge.</p>
        <div class="arcade-stats"><span>Level <b id="arcLevel">1</b></span><span>Best Score <b id="arcBest">0</b></span><span>Your Score <b id="arcScore">0</b></span></div>
        <button class="action" id="arcStart">Start Challenge</button>
        <div class="arcade-grid" id="arcGrid">
          ${['a','b','c','d'].map((x,i)=>`<button type="button" class="arc-key arc-${x}" data-arc="${i}" aria-label="Button ${i+1}"></button>`).join('')}
        </div>
        <p id="arcMessage" class="hint" aria-live="polite">Press Start to watch the sequence.</p>
      </div>
      <div class="toolbox"><h3>Your Achievements</h3><div id="arcAwards" class="award-list"></div></div>
    `);
    let level=1, score=0, sequence=[], input=[], accepting=false, timer=null;
    const best=Number(db.get('arcadeBest',0))||0;
    q('#arcBest').textContent=best;
    const awards=db.get('arcadeAwards',[]);
    const paintAwards=()=>{q('#arcAwards').innerHTML=awards.map(x=>`<span class="chip">✦ ${esc(x)}</span>`).join('')||'<small class="muted">No achievements unlocked yet.</small>';};
    paintAwards();
    const flash=i=>{
      const b=q(`[data-arc="${i}"]`);if(!b)return;
      b.classList.add('lit');setTimeout(()=>b.classList.remove('lit'),380);
    };
    const playSequence=()=>{
      accepting=false;input=[];(q('#arcMessage')||{}).textContent='ركّز على الألوان…';
      let i=0;clearInterval(timer);
      timer=setInterval(()=>{
        if(!q('#arcMessage')){clearInterval(timer);return;}
        if(i>=sequence.length){clearInterval(timer);accepting=true;(q('#arcMessage')||{}).textContent='دورك! أعد التسلسل نفسه.';return;}
        flash(sequence[i++]);
      },650);
    };
    const finish=win=>{
      accepting=false;clearInterval(timer);
      if(win){
        score+=level*10;q('#arcScore').textContent=score;
        level++;q('#arcLevel').textContent=level;
        if(score>db.get('arcadeBest',0))db.set('arcadeBest',score);
        if(level>3 && !awards.includes('Core Memory')){awards.push('Core Memory');db.set('arcadeAwards',awards);paintAwards();}
        (q('#arcMessage')||{}).textContent='Great! The next round is harder.';
        sequence.push(Math.floor(Math.random()*4));
        setTimeout(playSequence,700);
      }else{
        (q('#arcMessage')||{}).textContent=`Challenge over! Your score: ${score} points. Press Start to try again.`;
        if(score>=50 && !awards.includes('Core Master')){awards.push('Core Master');db.set('arcadeAwards',awards);paintAwards();}
        db.set('arcadeLastPlayed',new Date().toLocaleDateString('en-CA'));log('Arcade Lab: Score '+score+' points');
      }
    };
    q('#arcStart').onclick=()=>{
      level=1;score=0;sequence=[Math.floor(Math.random()*4)];
      q('#arcLevel').textContent='1';q('#arcScore').textContent='0';
      playSequence();
    };
    qa('[data-arc]').forEach(b=>b.onclick=()=>{
      if(!accepting)return;
      const i=Number(b.dataset.arc);flash(i);
      if(i!==sequence[input.length]){finish(false);return;}
      input.push(i);
      if(input.length===sequence.length)finish(true);
    });
  };

  // Include Arcade in search and make all module cards reliably clickable.
  qa('.module[data-module]').forEach(el=>{
    el.onclick=()=>{const name=el.dataset.module;if(modules[name])modules[name]();};
  });
  qa('.quick[data-module]').forEach(el=>{
    el.onclick=()=>{const name=el.dataset.module;if(modules[name])modules[name]();};
  });
  const search=q('#quickSearch');
  if(search)search.onclick=()=>{
    modal('Quick Search',`<input class="searchbox" id="searchInputV5" placeholder="Search for a tool or section..."><div id="searchResultsV5" class="toolbox"></div>`);
    const items=[['APK Studio','apk'],['Terminal X','terminal'],['Game Center','games'],['File Intelligence','files'],['Code Lab','code'],['Addon Forge','addons'],['Arcade Lab','arcade'],['Notes','notes'],['Secret Room','vault'],['Tasks','tasks'],['Statistics','stats'],['Settings','settings']];
    const draw=()=>{
      const term=q('#searchInputV5').value.trim().toLocaleLowerCase('en-US');
      q('#searchResultsV5').innerHTML=items.filter(x=>x[0].toLocaleLowerCase('en-US').includes(term)).map(x=>`<button type="button" class="action" data-search5="${x[1]}">${esc(x[0])}</button>`).join('')||'<p class="empty">No results found.</p>';
      qa('[data-search5]').forEach(b=>b.onclick=()=>{const key=b.dataset.search5;close();if(modules[key])modules[key]();});
    };
    q('#searchInputV5').oninput=draw;draw();q('#searchInputV5').focus();
  };
  // Route settings from the top bar and sync palette/light settings on startup.
  if(q('#settingsBtn'))q('#settingsBtn').onclick=()=>modules.settings();
  if(q('#themeBtn'))q('#themeBtn').onclick=()=>{
    const p=db.get('prefs',{palette:db.get('palette','0'),light:false,motion:true,density:'normal'});
    p.light=!p.light;
    db.set('prefs',p);
    db.set('palette',String(p.palette??'0'));
    document.documentElement.dataset.palette=String(p.palette??'0');
    document.body.classList.toggle('light',!!p.light);
    document.body.classList.toggle('reduce-motion',p.motion===false);
    document.body.dataset.density=['normal','compact','large'].includes(p.density)?p.density:'normal';
    if(typeof notifyV4==='function')notifyV4(p.light?'Enabled  Light mode':'Enabled  Dark mode');
  };
  try{
    if(typeof applyPrefs==='function')applyPrefs();
    if(typeof renderLogs==='function')renderLogs();
    if(typeof dashboard==='function')dashboard();
  }catch(e){console.warn('NEXUS startup refresh:',e);}
})();


/* ===== REVOX STUDIOS V6 — Mission Control + complete backup ===== */
(function(){
  'use strict';
  const q=s=>document.querySelector(s), qa=s=>[...document.querySelectorAll(s)];
  const dayKey=()=>{const d=new Date();return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');};
  const missionsForToday=()=>{
    const day=dayKey();
    const saved=db.get('dailyMissionState',{day:'',claimed:[]});
    if(saved.day===day && Array.isArray(saved.claimed)) return saved;
    const next={day,claimed:[]}; db.set('dailyMissionState',next); return next;
  };
  const tasks=[
    {id:'note',title:'Core Writer',desc:'Saved note new Today',xp:20,done:()=>db.get('notes').some(x=>x.date===new Date().toLocaleDateString('en-US'))},
    {id:'project',title:'Project Engineer',desc:'Add a project to APK Studio',xp:30,done:()=>db.get('projects').length>0},
    {id:'arcade',title:'Challenge Player',desc:'Record Score in Arcade Lab Today',xp:25,done:()=>db.get('arcadeLastPlayed','')===dayKey()},
    {id:'task',title:'Task Organizer',desc:'Complete at least one task',xp:20,done:()=>db.get('tasks').some(x=>x.done)}
  ];
  modules.missions=function(){
    let state=missionsForToday();
    const xp=Number(db.get('missionXP',0))||0;
    modal('Mission Control — Mission Control',`
      <div class="toolbox mission-hero"><div class="mission-emblem">✧</div><h3>Daily Core Missions</h3><p>Complete simple activities in REVOX STUDIOS and earn experience points. Missions refresh daily according to your device date.</p><div class="mission-xp"><span>Balance XP</span><b id="missionXP">${xp}</b></div></div>
      <div class="toolbox"><h3>Today’s List</h3><div id="missionList"></div><p class="hint">Missions count when you complete the required activity inside the app. There are no paid rewards or external connections.</p></div>
    `);
    const draw=()=>{
      state=missionsForToday();
      const current=Number(db.get('missionXP',0))||0;
      q('#missionXP').textContent=current;
      q('#missionList').innerHTML=tasks.map(t=>{
        const done=!!t.done(), claimed=state.claimed.includes(t.id);
        return `<div class="mission-row"><div class="mission-copy"><b>${esc(t.title)}</b><small>${esc(t.desc)}</small><span class="mission-reward">+${t.xp} XP</span></div><button type="button" class="action ${claimed?'mission-claimed':''}" data-claim-mission="${t.id}" ${!done||claimed?'disabled':''}>${claimed?'Claimed':done?'Claim':'Incomplete'}</button></div>`;
      }).join('');
      qa('[data-claim-mission]').forEach(b=>b.onclick=()=>{
        const t=tasks.find(x=>x.id===b.dataset.claimMission); if(!t||!t.done()||state.claimed.includes(t.id))return;
        state.claimed.push(t.id); db.set('dailyMissionState',state); db.set('missionXP',(Number(db.get('missionXP',0))||0)+t.xp);
        log('Daily Mission Reward: '+t.title+' (+'+t.xp+' XP)'); draw();
      });
    };
    draw();
  };
  // Track today's arcade activity without changing previous scores or achievements.
  const originalArcade=modules.arcade;
  modules.arcade=function(){ originalArcade(); };
  // Keep mission module discoverable in the quick search.
  const search=q('#quickSearch');
  if(search){
    const old=search.onclick;
    search.onclick=()=>{
      if(typeof old==='function') old();
      const input=q('#searchInputV5')||q('#searchInputV4')||q('#searchInput');
      const results=q('#searchResultsV5')||q('#searchResultsV4')||q('#searchResults');
      if(input&&results){
        const add=()=>{
          const term=input.value.trim().toLocaleLowerCase('en-US');
          const matches=!term || 'mission control Mission Control'.includes(term) || 'Mission Control'.includes(term);
          let b=results.querySelector('[data-mission-search]');
          if(matches && !b){results.insertAdjacentHTML('beforeend','<button type="button" class="action" data-mission-search>Mission Control — Mission Control</button>');b=results.querySelector('[data-mission-search]');}
          if(!matches && b)b.remove();
          if(b)b.onclick=()=>{close();modules.missions();};
        };
        input.addEventListener('input',add); add();
      }
    };
  }
  // Upgrade backup schema so arcade and mission progress are preserved.
  const oldSettings=modules.settings;
  modules.settings=function(){
    oldSettings();
    const title=q('#modalTitle'); if(title) title.textContent='REVOX STUDIOS Settings V6';
    const body=q('#modalBody'); if(!body)return;
    const about=[...body.querySelectorAll('.toolbox')].find(x=>x.textContent.includes('About REVOX STUDIOS'));
    if(about) about.innerHTML='<h3>About REVOX STUDIOS</h3><p>V6.0 — Local web project with an Android project Android Studio. does notAbout ZIP by itself into APK.</p><p class="hint">Backups now include Arcade Lab points, achievements, and daily missions.</p>';
    const exportBtn=q('#exportV4');
    if(exportBtn) exportBtn.onclick=()=>{
      const keys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','prefs','palette','arcadeBest','arcadeAwards','arcadeLastPlayed','missionXP','dailyMissionState'];
      const data={app:'REVOX STUDIOS',version:6,exportedAt:new Date().toISOString(),data:{}};
      keys.forEach(k=>data.data[k]=db.get(k,k==='arcadeBest'||k==='missionXP'?0:k==='palette'?'0':k==='prefs'?{}:[]));
      const blob=new Blob([JSON.stringify(data,null,2)],{type:'application/json'});
      const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='nexus-x-v6-backup.json';document.body.appendChild(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2000);log('Exported backup V6');
    };
    const importInput=q('#importV4');
    if(importInput) importInput.onchange=async e=>{
      const f=e.target.files?.[0]; if(!f)return;
      if(f.size>5*1024*1024){notifyV4('Backup exceeds 5MB');e.target.value='';return;}
      try{
        const parsed=JSON.parse(await f.text()), data=parsed.data||parsed;
        if(!data||typeof data!=='object'||Array.isArray(data))throw Error('invalid');
        const arrayKeys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','arcadeAwards'];
        const scalarKeys=['arcadeBest','arcadeLastPlayed','missionXP','dailyMissionState','prefs','palette'];
        let count=0;
        for(const k of arrayKeys){if(Array.isArray(data[k])){db.set(k,data[k]);count++;}}
        for(const k of scalarKeys){if(Object.prototype.hasOwnProperty.call(data,k)){
          const v=data[k];
          if(k==='arcadeBest'||k==='missionXP'){if(Number.isFinite(Number(v))&&Number(v)>=0){db.set(k,Number(v));count++;}}
          else if(k==='arcadeLastPlayed'&&typeof v==='string'){db.set(k,v);count++;}
          else if(k==='dailyMissionState'&&v&&typeof v==='object'&&!Array.isArray(v)&&typeof v.day==='string'&&Array.isArray(v.claimed)){db.set(k,v);count++;}
          else if(k==='prefs'&&v&&typeof v==='object'&&!Array.isArray(v)){db.set(k,v);count++;}
          else if(k==='palette'&&(typeof v==='string'||typeof v==='number')){db.set(k,String(v));count++;}
        }}
        if(!count)throw Error('empty'); applyPrefs();notifyV4('Imported '+count+' items.');log('Import Backup V6');setTimeout(()=>location.reload(),700);
      }catch(err){notifyV4('Backup file is invalid or contains no data REVOX STUDIOS');}
      e.target.value='';
    };
  };
})();


/* ===== REVOX STUDIOS V7 — Reactor Suite, Core Scanner, resilient Vault ===== */
(function(){
  'use strict';
  const $=s=>document.querySelector(s), $$=s=>[...document.querySelectorAll(s)];
  const safeText=s=>String(s??'');
  const keys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','prefs','palette','arcadeBest','arcadeAwards','arcadeLastPlayed','missionXP','dailyMissionState','focusSessions','focusTotalMinutes','focusState','habits','habitChecks','buildChecklist','networkEvents'];
  const originalClose=close;
  let focusTicker=null, focusRemaining=25*60, focusMode='focus', focusRunning=false;
  const pad=n=>String(n).padStart(2,'0');
  const timeText=n=>`${pad(Math.floor(n/60))}:${pad(n%60)}`;
  function stopTicker(){if(focusTicker){clearInterval(focusTicker);focusTicker=null;}focusRunning=false;}
  function drawTimer(){const el=$('#focusClock');if(el)el.textContent=timeText(focusRemaining);const st=$('#focusStatus');if(st)st.textContent=focusRunning?'Session is running':(focusRemaining===0?'Session completed':'Paused');const b=$('#focusToggle');if(b)b.textContent=focusRunning?'Pause':'Start';}
  function startTimer(){if(focusRunning)return;if(focusRemaining<=0)focusRemaining=(focusMode==='focus'?25:5)*60;focusRunning=true;focusTicker=setInterval(()=>{focusRemaining=Math.max(0,focusRemaining-1);drawTimer();if(focusRemaining===0){stopTicker();const minutes=focusMode==='focus'?25:5;const sessions=db.get('focusSessions',[]);sessions.unshift({mode:focusMode,minutes,at:new Date().toISOString()});db.set('focusSessions',sessions.slice(0,200));db.set('focusTotalMinutes',(Number(db.get('focusTotalMinutes',0))||0)+minutes);if(typeof log==='function')log('Completed session: Focus Reactor: '+minutes+' minutes');drawTimer();const status=$('#focusStatus');if(status)status.textContent='Completed! Well done. Take a short break.';}},1000);drawTimer();}
  modules.focus=function(){stopTicker();focusMode='focus';focusRemaining=25*60;modal('Focus Reactor — Focus Reactor',`<div class="toolbox reactor-hero"><div class="reactor-orb">RX</div><h3>Focus Time</h3><p>Simple sessions help divide study or work time. The timer runs only inside the app.</p><div class="reactor-clock" id="focusClock">25:00</div><p id="focusStatus" class="hint">Ready to start a new session</p><div class="reactor-modes"><button type="button" class="action selected" data-focus-mode="focus">Focus · 25 minutes</button><button type="button" class="action" data-focus-mode="break">Break · 5 minutes</button></div><div class="reactor-actions"><button type="button" class="primary" id="focusToggle">Start</button><button type="button" class="action" id="focusReset">Reset</button></div></div><div class="toolbox"><h3>Focus Statistics</h3><div class="dashboard-grid"><div class="dashbox"><small>Total Minutes</small><b>${Number(db.get('focusTotalMinutes',0))||0}</b></div><div class="dashbox"><small>Completed Sessions</small><b>${db.get('focusSessions',[]).length}</b></div></div><div class="hint">The timer pauses when this window closes, so it never continues without your knowledge.</div></div>`);
    $$('[data-focus-mode]').forEach(b=>b.onclick=()=>{stopTicker();focusMode=b.dataset.focusMode;focusRemaining=(focusMode==='focus'?25:5)*60;$$('[data-focus-mode]').forEach(x=>x.classList.toggle('selected',x===b));drawTimer();});
    $('#focusToggle').onclick=()=>{if(focusRunning){stopTicker();drawTimer();}else startTimer();};
    $('#focusReset').onclick=()=>{stopTicker();focusRemaining=(focusMode==='focus'?25:5)*60;drawTimer();};drawTimer();
  };
  modules.diagnostics=function(){
    const checks=[];
    const add=(name,ok,detail)=>checks.push({name,ok:!!ok,detail});
    let storageOK=false;try{const k='nx2_diag_probe';localStorage.setItem(k,'1');storageOK=localStorage.getItem(k)==='1';localStorage.removeItem(k);}catch{}
    add('Local Storage',storageOK,storageOK?'Read and write available':'Could not access localStorage');
    add('JavaScript',typeof window!=='undefined', 'App runtime available');
    add('File API',typeof File!=='undefined'&&typeof Blob!=='undefined','Choose files and create backups');
    add('Service Worker','serviceWorker' in navigator,'Offline Storage '+(('serviceWorker' in navigator)?'Supported by this runtime':'Not supported in this context'));
    add('Secure Context',location.protocol==='https:'||location.hostname==='localhost'||location.protocol==='file:',`Runtime: ${location.protocol.replace(':','')}`);
    const types=[['projects','items'],['games','items'],['sessions','items'],['notes','items'],['tasks','items'],['addons','items'],['logs','items'],['snippets','items'],['secrets','items']];
    let dataOK=true;for(const [k] of types){const v=db.get(k,[]);if(!Array.isArray(v))dataOK=false;}
    add('Data Structure Integrity',dataOK,dataOK?'Core data lists can be read':'Some data needs review');
    const bytes=keys.reduce((n,k)=>{try{return n+new Blob([JSON.stringify(db.get(k,null))]).size}catch{return n}},0);
    add('Data Size',bytes<4*1024*1024,`${(bytes/1024).toFixed(1)} KB Approx. used in keys REVOX STUDIOS`);
    modal('Core Scanner — System Diagnostics',`<div class="toolbox"><div class="scanner-head"><div class="scanner-pulse">◎</div><div><h3>Local Core Scan</h3><p class="hint">Checks core app functions only. It does not scan your phone or files for viruses.</p></div></div><div class="scanner-list">${checks.map(c=>`<div class="scanner-row"><span class="scanner-mark ${c.ok?'ok':'warn'}">${c.ok?'✓':'!'}</span><div><b>${c.name}</b><small>${c.detail}</small></div><strong>${c.ok?'OK':'Review'}</strong></div>`).join('')}</div><button type="button" class="action" id="scanAgain">Run Scan Again</button></div><div class="toolbox"><h3>Important</h3><p>This is an internal interface and storage check, not a security certification or compatibility test APK.</p></div>`);
    $('#scanAgain').onclick=()=>modules.diagnostics();
  };
  // A checksum catches accidental corruption; it is not a security signature.
  function checksum(str){let h=2166136261;for(let i=0;i<str.length;i++){h^=str.charCodeAt(i);h=Math.imul(h,16777619);}return (h>>>0).toString(16).padStart(8,'0');}
  function makeBackup(){const data={};keys.forEach(k=>{const fallback=(k==='arcadeBest'||k==='missionXP'||k==='focusTotalMinutes')?0:(k==='arcadeLastPlayed'||k==='palette')?'':(k==='prefs'||k==='dailyMissionState')?{}:[];data[k]=db.get(k,fallback);});const payload={app:'REVOX STUDIOS',version:7,createdAt:new Date().toISOString(),data};const raw=JSON.stringify(payload);return JSON.stringify({...payload,checksum:checksum(raw)},null,2);}
  function validBackup(parsed){if(!parsed||typeof parsed!=='object'||Array.isArray(parsed))throw Error('invalid backup');if(parsed.app&&parsed.app!=='REVOX STUDIOS')throw Error('wrong app');const data=parsed.data||parsed;if(!data||typeof data!=='object'||Array.isArray(data))throw Error('invalid data');if(parsed.checksum){const copy={...parsed};delete copy.checksum;if(checksum(JSON.stringify(copy))!==parsed.checksum)throw Error('checksum');}
    const arrayKeys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','arcadeAwards','focusSessions'];
    const scalar={arcadeBest:v=>Number.isFinite(Number(v))&&Number(v)>=0,missionXP:v=>Number.isFinite(Number(v))&&Number(v)>=0,focusTotalMinutes:v=>Number.isFinite(Number(v))&&Number(v)>=0,arcadeLastPlayed:v=>typeof v==='string',palette:v=>typeof v==='string'||typeof v==='number',prefs:v=>!!v&&typeof v==='object'&&!Array.isArray(v),dailyMissionState:v=>!!v&&typeof v==='object'&&!Array.isArray(v)&&typeof v.day==='string'&&Array.isArray(v.claimed)};
    const staged={};let count=0;for(const k of arrayKeys){if(k in data){if(!Array.isArray(data[k])||data[k].length>5000)throw Error('array');staged[k]=data[k];count++;}}for(const [k,test] of Object.entries(scalar)){if(k in data){if(!test(data[k]))throw Error('scalar');staged[k]=data[k];count++;}}
    if(!count)throw Error('empty');return staged;
  }
  const priorSettings=modules.settings;
  modules.settings=function(){priorSettings();const title=$('#modalTitle');if(title)title.textContent='REVOX STUDIOS Settings V7';const about=[...($('#modalBody')?.querySelectorAll('.toolbox')||[])].find(x=>x.textContent.includes('About REVOX STUDIOS'));if(about)about.innerHTML='<h3>About REVOX STUDIOS</h3><p>V7.0 — Reactor Suite + Core Scanner + Data Vault.</p><p class="hint">Backup supports data V6 andV7 and includes an integrity check to help prevent accidental import of damaged files.</p>';
    const exp=$('#exportV4');if(exp)exp.onclick=()=>{const blob=new Blob([makeBackup()],{type:'application/json'}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='nexus-x-v7-backup.json';document.body.appendChild(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2500);log('Exported backup V7');};
    const imp=$('#importV4');if(imp)imp.onchange=async e=>{const f=e.target.files?.[0];if(!f)return;if(f.size>10*1024*1024){notifyV4('Backup exceeds 10MB');e.target.value='';return;}const before={};try{const staged=validBackup(JSON.parse(await f.text()));for(const k of Object.keys(staged))before[k]=localStorage.getItem('nx2_'+k);for(const [k,v] of Object.entries(staged)){if(!db.set(k,v))throw Error('storage');}notifyV4(`Imported ${Object.keys(staged).length} items successfully`);log('Import Backup V7');setTimeout(()=>location.reload(),650);}catch(err){for(const [k,v] of Object.entries(before)){try{if(v===null)localStorage.removeItem('nx2_'+k);else localStorage.setItem('nx2_'+k,v);}catch{}}notifyV4('Import failed: The file is damaged or incompatible. New data was not applied.');}e.target.value='';};
  };
  // Make modal closure deterministic: no timer should outlive its panel.
  close=function(){stopTicker();originalClose();};
  // Register two new modules in the visible catalog.
  const grid=$$('.modules')[0];
  if(grid){
    const cards=[['focus','Focus Reactor','Focus Reactor','Study and work timer with session history','cyan','◷'],['diagnostics','Core Scanner','Core Diagnostics','Check storage and core app functions','green','◎']];
    for(const [id,name,sub,desc,color,ico] of cards){if(grid.querySelector(`[data-module="${id}"]`))continue;const el=document.createElement('article');el.className='module';el.dataset.module=id;el.innerHTML=`<div class="module-icon ${color}">${ico}</div><div><h3>${name}</h3><p>${desc}</p><small>${sub}</small></div><button class="arrow" type="button">←</button>`;el.onclick=()=>modules[id]();grid.appendChild(el);}
  }
  // Replace brittle layered search handlers with one current, complete index.
  const search=$('#quickSearch');if(search)search.onclick=()=>{modal('Search REVOX STUDIOS V7',`<input class="searchbox" id="searchInputV7" placeholder="Search for a tool..." autocomplete="off"><div id="searchResultsV7" class="toolbox"></div>`);const items=[['APK Studio','apk'],['Terminal X','terminal'],['Game Center','games'],['File Intelligence','files'],['Code Lab','code'],['Addon Forge','addons'],['Arcade Lab','arcade'],['Mission Control','missions'],['Focus Reactor','focus'],['Core Scanner','diagnostics'],['Notes','notes'],['Secret Room','vault'],['Tasks','tasks'],['Statistics','stats'],['Settings','settings']];const draw=()=>{const term=$('#searchInputV7').value.trim().toLocaleLowerCase('en-US');$('#searchResultsV7').innerHTML=items.filter(x=>(x[0]+' '+x[1]).toLocaleLowerCase('en-US').includes(term)).map(x=>`<button type="button" class="action" data-search-v7="${x[1]}">${x[0]}</button>`).join('')||'<p class="empty">No results found.</p>';$$('[data-search-v7]').forEach(b=>b.onclick=()=>{const id=b.dataset.searchV7;close();modules[id]();});};$('#searchInputV7').oninput=draw;draw();$('#searchInputV7').focus();};
  // Update visible version labels.
  document.querySelectorAll('.version').forEach(x=>x.textContent='BUILD 7.0');
  const sup=$('.brand sup');if(sup)sup.textContent='V7';
  const title=$('title');if(title)title.textContent='REVOX STUDIOS V7 — Smart Workspace';
  const footer=$('footer');if(footer&&footer.lastElementChild)footer.lastElementChild.textContent='V7.0';
})();


/* ===== REVOX STUDIOS V8 — REAL ACTIONS / UI ENGINE ===== */
(function(){
 'use strict';
 const q=s=>document.querySelector(s), qa=s=>[...document.querySelectorAll(s)];
 const get=(k,d)=>db.get(k,d), put=(k,v)=>db.set(k,v);
 const notify=msg=>typeof notifyV4==='function'?notifyV4(msg):alert(msg);
 const today=()=>new Date().toLocaleDateString('en-US');
 const palettes=[['#080b16','#9d7cff','#59e6ed'],['#071b20','#39d9bd','#8bffdb'],['#190b20','#ff68bd','#c39aff'],['#17120a','#ffb45f','#ffe08b'],['#0b1427','#70a6ff','#8de5ff'],['#101522','#f06d7c','#8b9cff']];
 function prefs(){return Object.assign({palette:'0',light:false,motion:true,density:'normal'},get('prefs',{}));}
 function applyPrefs(){const p=prefs();const i=Math.max(0,Math.min(palettes.length-1,Number(p.palette)||0));document.documentElement.dataset.palette=String(i);document.body.classList.toggle('light',!!p.light);document.body.classList.toggle('reduce-motion',p.motion===false);document.body.dataset.density=['normal','compact','large'].includes(p.density)?p.density:'normal';}
 function savePrefs(patch){const p={...prefs(),...patch};put('prefs',p);put('palette',String(p.palette));applyPrefs();return p;}
 function download(name,content,type='application/json'){const blob=new Blob([content],{type}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=name;document.body.appendChild(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2500);}
 function checksum(str){let h=2166136261;for(let i=0;i<str.length;i++){h^=str.charCodeAt(i);h=Math.imul(h,16777619);}return (h>>>0).toString(16).padStart(8,'0');}
 const backupKeys=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','prefs','palette','arcadeBest','arcadeAwards','arcadeLastPlayed','missionXP','dailyMissionState','focusSessions','focusTotalMinutes','focusState','habits','habitChecks','buildChecklist','networkEvents'];
 function backupText(){const data={};backupKeys.forEach(k=>{const d=['arcadeBest','missionXP','focusTotalMinutes'].includes(k)?0:['palette','arcadeLastPlayed'].includes(k)?'0':(['prefs','dailyMissionState','focusState','habitChecks'].includes(k)?{}:[]);data[k]=get(k,d);});const payload={app:'REVOX STUDIOS',version:10,createdAt:new Date().toISOString(),data};return JSON.stringify({...payload,checksum:checksum(JSON.stringify(payload))},null,2);}
 function validateBackup(x){if(!x||typeof x!=='object'||Array.isArray(x)||x.app!=='REVOX STUDIOS'||!x.data||typeof x.data!=='object'||Array.isArray(x.data))throw Error('Unrecognized backup');const cp={...x};delete cp.checksum;if(x.checksum&&checksum(JSON.stringify(cp))!==x.checksum)throw Error('Checksum verification failed');const out={};const arr=['projects','games','sessions','notes','tasks','addons','logs','snippets','secrets','arcadeAwards','focusSessions','habits','buildChecklist','networkEvents'];for(const k of arr)if(k in x.data){if(!Array.isArray(x.data[k])||x.data[k].length>5000)throw Error('Invalid list data: '+k);out[k]=x.data[k];}const tests={focusState:v=>v&&typeof v==='object'&&!Array.isArray(v)&&['focus','break'].includes(v.mode)&&Number.isFinite(+v.remaining)&&+v.remaining>=0&&+v.remaining<=1500,habitChecks:v=>v&&typeof v==='object'&&!Array.isArray(v)&&Object.keys(v).length<=1000,arcadeBest:v=>Number.isFinite(+v)&&+v>=0,missionXP:v=>Number.isFinite(+v)&&+v>=0,focusTotalMinutes:v=>Number.isFinite(+v)&&+v>=0,arcadeLastPlayed:v=>typeof v==='string',palette:v=>Number.isFinite(+v),prefs:v=>v&&typeof v==='object'&&!Array.isArray(v),dailyMissionState:v=>v&&typeof v==='object'&&!Array.isArray(v)&&typeof v.day==='string'&&Array.isArray(v.claimed)};for(const [k,test] of Object.entries(tests))if(k in x.data){if(!test(x.data[k]))throw Error('Invalid value: '+k);out[k]=x.data[k];}if(!Object.keys(out).length)throw Error('Backup is empty');return out;}

 // Fully working task manager: add, complete, filter, delete, and clear completed.
 modules.tasks=function(){
  modal('Task Matrix — Task Management',`<div class="toolbox"><h3>New task</h3><div class="v8-form"><input class="field" id="v10TaskInput" maxlength="120" placeholder="What do you need to do?"><button type="button" class="primary small" id="v10TaskAdd">Add</button></div><div class="v10-task-meta"><label>Due date<input class="field" type="date" id="v10TaskDue"></label><label>Priority<select class="field" id="v10TaskPriority"><option value="normal">Normal</option><option value="high">High</option><option value="low">Low</option></select></label></div><div class="v8-progress"><span id="v10TaskProgress"></span></div><p class="hint" id="v10TaskSummary"></p><div class="v8-task-filters"><button class="action selected" data-v10-filter="all">All</button><button class="action" data-v10-filter="open">Open</button><button class="action" data-v10-filter="done">Completed</button><button class="action" data-v10-filter="overdue">Overdue</button></div><div id="v10TaskList"></div><button type="button" class="action danger" id="v10ClearDone">Delete Completed</button></div>`);
  let filter='all';
  const localDay=()=>{const d=new Date();return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');};
  const priorityRank={high:0,normal:1,low:2};
  const draw=()=>{
   const all=get('tasks',[]).map((x,i)=>({...((x&&typeof x==='object')?x:{t:String(x)}),_i:i}));
   const done=all.filter(x=>!!x.done).length, overdue=all.filter(x=>!x.done&&x.due&&x.due<localDay()).length;
   const bar=q('#v10TaskProgress');if(bar)bar.style.width=(all.length?done/all.length*100:0)+'%';
   const summary=q('#v10TaskSummary');if(summary)summary.textContent=`${done} completed of ${all.length} · ${overdue} overdue`;
   const shown=all.filter(x=>filter==='all'||(filter==='done'?!!x.done:filter==='overdue'?(!x.done&&x.due&&x.due<localDay()):!x.done)).sort((a,b)=>(priorityRank[a.priority]??1)-(priorityRank[b.priority]??1)||String(a.due||'9999').localeCompare(String(b.due||'9999'))||a._i-b._i);
   const list=q('#v10TaskList');if(!list)return;
   list.innerHTML=shown.map(x=>`<div class="taskrow ${x.done?'done':''}"><input type="checkbox" data-v10-task="${x._i}" ${x.done?'checked':''} aria-label="Complete task"><span class="v10-task-copy"><b>${esc(x.t||'task')}</b><small>${x.due?'Due: '+esc(x.due):'No due date'} · <span class="v10-priority ${esc(x.priority||'normal')}">${x.priority==='high'?'High priority':x.priority==='low'?'Low priority':'Normal priority'}</span></small></span><button type="button" class="textbtn danger" data-v10-task-del="${x._i}">Delete</button></div>`).join('')||'<div class="empty">No tasks match this filter.</div>';
   qa('[data-v10-task]').forEach(b=>b.onchange=()=>{const a=get('tasks',[]),x=a[+b.dataset.v10Task];if(!x)return;x.done=b.checked;put('tasks',a);draw();dashboard();log(b.checked?'Completed a task':'Reopened a task');});
   qa('[data-v10-task-del]').forEach(b=>b.onclick=()=>{const a=get('tasks',[]);if(!a[+b.dataset.v10TaskDel])return;a.splice(+b.dataset.v10TaskDel,1);put('tasks',a);draw();dashboard();log('Deleted a task');});
  };
  q('#v10TaskAdd').onclick=()=>{const t=q('#v10TaskInput').value.trim();if(!t){notify('Enter a task before adding it');return;}const a=get('tasks',[]);a.push({t,done:false,due:q('#v10TaskDue').value||'',priority:q('#v10TaskPriority').value,createdAt:new Date().toISOString()});if(put('tasks',a)){q('#v10TaskInput').value='';q('#v10TaskDue').value='';q('#v10TaskPriority').value='normal';draw();dashboard();log('Add Task: '+t);}};
  q('#v10TaskInput').onkeydown=e=>{if(e.key==='Enter')q('#v10TaskAdd').click();};
  qa('[data-v10-filter]').forEach(b=>b.onclick=()=>{filter=b.dataset.v10Filter;qa('[data-v10-filter]').forEach(x=>x.classList.toggle('selected',x===b));draw();});
  q('#v10ClearDone').onclick=()=>{const a=get('tasks',[]),left=a.filter(x=>!x.done);if(left.length===a.length){notify('There are no completed tasks');return;}if(confirm('Delete all completed tasks?')){put('tasks',left);draw();dashboard();log('Deleted completed tasks');}};
  draw();
 };

 // Notes: create, search, edit and delete, all persisted locally.
 modules.notes=function(){modal('Memory Studio — Notes',`<div class="toolbox"><input class="field" id="v8NoteTitle" maxlength="80" placeholder="Note title"><textarea class="field" id="v8NoteBody" rows="4" maxlength="5000" placeholder="Write your note..."></textarea><button class="primary small" type="button" id="v8NoteSave">Save Note</button></div><div class="toolbox"><input class="searchbox" id="v8NoteSearch" placeholder="Search your notes..."><div id="v8NoteList"></div></div>`);let edit=-1;const draw=()=>{const term=q('#v8NoteSearch').value.trim().toLowerCase(),a=get('notes',[]);q('#v8NoteList').innerHTML=a.map((n,i)=>({...n,_i:i})).filter(n=>(n.t+' '+n.b).toLowerCase().includes(term)).map(n=>`<article class="v8-note"><div><b>${esc(n.t||'Note')}</b><small>${esc(n.date||'')}</small><p>${esc(n.b||'')}</p></div><div class="v8-note-actions"><button class="action" data-v8-note-edit="${n._i}">Edit</button><button class="action danger" data-v8-note-del="${n._i}">Delete</button></div></article>`).join('')||'<div class="empty">No matching notes.</div>';qa('[data-v8-note-edit]').forEach(b=>b.onclick=()=>{const n=get('notes',[])[+b.dataset.v8NoteEdit];if(!n)return;edit=+b.dataset.v8NoteEdit;q('#v8NoteTitle').value=n.t||'';q('#v8NoteBody').value=n.b||'';q('#v8NoteSave').textContent='Save Changes';q('#v8NoteTitle').focus();});qa('[data-v8-note-del]').forEach(b=>b.onclick=()=>{if(!confirm('Delete this note?'))return;const a=get('notes',[]);a.splice(+b.dataset.v8NoteDel,1);put('notes',a);edit=-1;draw();dashboard();log('Delete Note');});};q('#v8NoteSave').onclick=()=>{const t=q('#v8NoteTitle').value.trim(),b=q('#v8NoteBody').value.trim();if(!t&&!b){notify('Enter a title or content');return;}const a=get('notes',[]),wasEdit=edit>=0,item={t:t||'Note',b,date:today()};if(wasEdit)a[edit]=item;else a.unshift(item);if(put('notes',a)){q('#v8NoteTitle').value='';q('#v8NoteBody').value='';q('#v8NoteSave').textContent='Save Note';edit=-1;draw();dashboard();log(wasEdit?'Edited note':'Saved note');}};q('#v8NoteSearch').oninput=draw;draw();};

 // Game library with deletion and validated session logs.
 modules.games=function(){modal('Game Center — Game Center',`<div class="toolbox"><h3>My Library</h3><input class="field" id="v8GameName" maxlength="70" placeholder="Game name"><input class="field" id="v8GameGenre" maxlength="70" placeholder="Genre or note"><button class="primary small" id="v8GameAdd">Add game</button><div id="v8GameList"></div></div><div class="toolbox"><h3>Log a Gaming Session</h3><label class="hint">Game</label><select class="field" id="v8SessionGame"></select><input class="field" id="v8SessionMinutes" type="number" min="1" max="1440" placeholder="Duration in minutes"><textarea class="field" id="v8SessionNote" maxlength="1000" placeholder="Your Notes"></textarea><button class="action" id="v8SessionSave">Save Session</button><div id="v8SessionList"></div></div><p class="hint">History is stored locally. The app cannot read real FPS or control other games.</p>`);const draw=()=>{const games=get('games',[]);q('#v8GameList').innerHTML=games.map((g,i)=>`<div class="logitem"><span><b>${esc(g.n)}</b><br><small>${esc(g.genre||'')}</small></span><button class="action danger" data-v8-game-del="${i}">Delete</button></div>`).join('')||'<p class="empty">The library is empty.</p>';q('#v8SessionGame').innerHTML='<option value="">General session</option>'+games.map((g,i)=>`<option value="${i}">${esc(g.n)}</option>`).join('');q('#v8SessionList').innerHTML=get('sessions',[]).slice(0,10).map(x=>`<div class="logitem"><span>${esc(x.game||'General session')} · ${esc(x.duration||'')} minutes<br><small>${esc(x.note||'')}</small></span><small>${esc(x.date||'')}</small></div>`).join('')||'<p class="empty">No saved sessions.</p>';qa('[data-v8-game-del]').forEach(b=>b.onclick=()=>{const a=get('games',[]);a.splice(+b.dataset.v8GameDel,1);put('games',a);draw();log('Removed a game from the library');});};q('#v8GameAdd').onclick=()=>{const n=q('#v8GameName').value.trim();if(!n){notify('Enter Game name');return;}const a=get('games',[]);if(a.some(x=>x.n.toLowerCase()===n.toLowerCase())){notify('This game already exists');return;}a.push({n,genre:q('#v8GameGenre').value.trim()});put('games',a);q('#v8GameName').value='';q('#v8GameGenre').value='';draw();dashboard();log('Added game: '+n);};q('#v8SessionSave').onclick=()=>{const minutes=Number(q('#v8SessionMinutes').value);if(!Number.isInteger(minutes)||minutes<1||minutes>1440){notify('Enter a duration between 1 and 1440 minutes');return;}const gi=q('#v8SessionGame').value,game=gi===''?'General session':(get('games',[])[+gi]?.n||'General session');const a=get('sessions',[]);a.unshift({game,duration:minutes,note:q('#v8SessionNote').value.trim(),date:today(),createdAt:new Date().toISOString()});put('sessions',a.slice(0,500));q('#v8SessionMinutes').value='';q('#v8SessionNote').value='';draw();dashboard();log('Saved gaming session: '+game);};draw();};

 // Projects: persistent checklist, status editing and removal.
 modules.apk=function(){const checklist=['Set package name','Review permissions','Test screen sizes','Test offline operation','Save a backup','Test installation'];modal('APK Studio — Manage Projects',`<div class="toolbox"><p class="hint">Manage and track your projects, with a basic APK structure check. This section does not build APKs or install apps.</p><input class="field" id="v8ProjectName" maxlength="80" placeholder="Project name"><select class="field" id="v8ProjectStatus"><option>In development</option><option>Ready for testing</option><option>Completed</option><option>On hold</option></select><button class="primary small" id="v8ProjectAdd">Add project</button><div id="v8ProjectList"></div></div><div class="toolbox"><h3>Build Checklist</h3>${checklist.map((x,i)=>`<label class="settingrow"><span>${x}</span><input type="checkbox" data-v8-build="${i}"></label>`).join('')}<p id="v8BuildCount" class="hint"></p></div><div class="toolbox"><h3>File check APK basic</h3><input class="field" type="file" id="v8ApkPick" accept=".apk"><div id="v8ApkReport" class="reportbox">Choose a file APK to check the header ZIP andArchive ending only.</div></div>`);const draw=()=>{const a=get('projects',[]);q('#v8ProjectList').innerHTML=a.map((p,i)=>`<div class="projectrow"><span style="flex:1"><b>${esc(p.n)}</b><br><small>${esc(p.status||'In development')}</small></span><select class="field" style="width:auto" data-v8-project-status="${i}"><option ${p.status==='In development'?'selected':''}>In development</option><option ${p.status==='Ready for testing'?'selected':''}>Ready for testing</option><option ${p.status==='Completed'?'selected':''}>Completed</option><option ${p.status==='On hold'?'selected':''}>On hold</option></select><button class="action danger" data-v8-project-del="${i}">Delete</button></div>`).join('')||'<p class="empty">No projects.</p>';qa('[data-v8-project-status]').forEach(b=>b.onchange=()=>{const a=get('projects',[]);a[+b.dataset.v8ProjectStatus].status=b.value;put('projects',a);draw();log('Updated project status');});qa('[data-v8-project-del]').forEach(b=>b.onclick=()=>{if(!confirm('Delete project?'))return;const a=get('projects',[]);a.splice(+b.dataset.v8ProjectDel,1);put('projects',a);draw();dashboard();log('Deleted project');});};q('#v8ProjectAdd').onclick=()=>{const n=q('#v8ProjectName').value.trim();if(!n){notify('Enter Project name');return;}const a=get('projects',[]);a.unshift({n,status:q('#v8ProjectStatus').value,createdAt:new Date().toISOString()});put('projects',a);q('#v8ProjectName').value='';draw();dashboard();log('Add project: '+n);};const ck=get('buildChecklist',[]);qa('[data-v8-build]').forEach(b=>{b.checked=!!ck[+b.dataset.v8Build];b.onchange=()=>{const a=Array(6).fill(false);qa('[data-v8-build]').forEach(x=>a[+x.dataset.v8Build]=x.checked);put('buildChecklist',a);count();};});function count(){const n=qa('[data-v8-build]:checked').length;q('#v8BuildCount').textContent=n+' of 6 steps completed';}count();q('#v8ApkPick').onchange=async e=>{const f=e.target.files?.[0];if(!f)return;const out=q('#v8ApkReport');out.textContent='Running local check...';try{if(!/\.apk$/i.test(f.name)||f.size<1024)throw Error('File is not APK valid by name or is too small');const h=new Uint8Array(await f.slice(0,4).arrayBuffer()),tail=new Uint8Array(await f.slice(Math.max(0,f.size-65557)).arrayBuffer());const head=h[0]===80&&h[1]===75&&[3,5,7].includes(h[2]);let end=false;for(let i=tail.length-22;i>=0;i--)if(tail[i]===80&&tail[i+1]===75&&tail[i+2]===5&&tail[i+3]===6){end=true;break;}out.textContent=`${f.name}\nSize: ${(f.size/1048576).toFixed(2)} MB\nZIP header: ${head?'Found':'Not found'}\nend ZIP: ${end?'Found':'Not found'}\n${head&&end?'Structure looks plausible at a basic level.':'The file may be incomplete or damaged.'}\nThis is not a virus scan and does not verify signing or compatibility Android.`;log('APK check: '+f.name);}catch(err){out.textContent=err.message;}};draw();};

 // Text snippets: load into editor, rename and delete.
 modules.code=function(){modal('Code Lab — Code Editor',`<div class="toolbox"><textarea class="codearea" id="v8Editor" spellcheck="false"><!doctype html><html><body style="font-family:Arial;background:#10182b;color:white;text-align:center;padding:24px"><h1>REVOX STUDIOS</h1><p>Local HTML sandbox</p><button onclick="document.body.style.background='#26375d'">Try the button</button></body></html></textarea><div class="v8-actions"><button class="primary small" id="v8Preview">Preview</button><button class="action" id="v8SaveSnippet">Save</button><button class="action" id="v8DownloadSnippet">Download HTML</button></div><iframe class="preview" id="v8Frame" sandbox="allow-scripts"></iframe></div><div class="toolbox"><h3>Saved Snippets</h3><div id="v8Snippets"></div></div><p class="hint">The preview is isolated in an iframe and does not grant code access to phone files.</p>`);const render=()=>{q('#v8Frame').srcdoc=q('#v8Editor').value;};q('#v8Preview').onclick=render;q('#v8SaveSnippet').onclick=()=>{const code=q('#v8Editor').value.trim();if(!code){notify('The editor is empty');return;}const a=get('snippets',[]);a.unshift({name:'Snippet '+(a.length+1),code,at:new Date().toISOString()});put('snippets',a.slice(0,100));draw();log('Saved code snippet');};q('#v8DownloadSnippet').onclick=()=>download('nexus-snippet.html',q('#v8Editor').value,'text/html');function draw(){q('#v8Snippets').innerHTML=get('snippets',[]).map((x,i)=>`<div class="logitem"><span>${esc(x.name||'Snippet')}</span><div><button class="action" data-v8-snippet-load="${i}">Open</button><button class="action danger" data-v8-snippet-del="${i}">Delete</button></div></div>`).join('')||'<p class="empty">No snippets saved.</p>';qa('[data-v8-snippet-load]').forEach(b=>b.onclick=()=>{q('#v8Editor').value=get('snippets',[])[+b.dataset.v8SnippetLoad].code;render();});qa('[data-v8-snippet-del]').forEach(b=>b.onclick=()=>{const a=get('snippets',[]);a.splice(+b.dataset.v8SnippetDel,1);put('snippets',a);draw();});}draw();render();};

 // File utility: metadata + local text preview + SHA-256 when browser supports it.
 modules.files=function(){modal('File Intelligence — File Tools',`<div class="toolbox"><p>Choose files to inspect their names, sizes, types, and SHA-256 hashes when supported. Files are not uploaded.</p><input class="field" id="v8Files" type="file" multiple><div id="v8FileList"></div></div><div class="toolbox"><h3>Preview Text</h3><pre id="v8TextPreview" class="reportbox">Choose a file TXT, JSON, or HTML files up to 1 MB can be previewed.</pre></div><p class="hint">A hash helps compare files; it does not prove that a file is safe.</p>`);q('#v8Files').onchange=async e=>{const files=[...e.target.files];const box=q('#v8FileList');box.innerHTML='';for(const f of files){const row=document.createElement('div');row.className='logitem';const info=document.createElement('span');info.textContent=f.name+' · '+(f.type||'Unknown type');const size=document.createElement('b');size.textContent=(f.size/1048576).toFixed(2)+' MB';const actions=document.createElement('div');const read=document.createElement('button');read.className='action';read.textContent='Preview';read.disabled=f.size>1024*1024||!(/\.(txt|json|html|css|js|md|xml|csv|log)$/i.test(f.name));read.onclick=async()=>{if(read.disabled)return;q('#v8TextPreview').textContent=await f.text();};actions.append(read);if(window.crypto && window.crypto.subtle){const hash=document.createElement('button');hash.className='action';hash.textContent='SHA-256';hash.onclick=async()=>{try{const digest=await crypto.subtle.digest('SHA-256',await f.arrayBuffer());q('#v8TextPreview').textContent=[...new Uint8Array(digest)].map(x=>x.toString(16).padStart(2,'0')).join('');}catch{notify('Could not calculate the hash in this runtime');}};actions.append(hash);}row.append(info,size,actions);box.append(row);}if(files.length)log('Data Analysis '+files.length+' file');};};

 // Accurate timer based on a deadline (not interval tick count), with pause/reset.
 let focusTimer=null,focusEnd=0,remaining=25*60,mode='focus',running=false;
 const format=s=>String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0');
 function stop(){if(focusTimer)clearInterval(focusTimer);focusTimer=null;running=false;}
 function update(){const el=q('#v8FocusClock');if(el)el.textContent=format(remaining);const b=q('#v8FocusToggle');if(b)b.textContent=running?'Pause':'Start';const p=q('#v8FocusStatus');if(p)p.textContent=running?'Timer running':'Timer paused';}
 function tick(){remaining=Math.max(0,Math.ceil((focusEnd-Date.now())/1000));update();if(remaining===0){stop();const mins=mode==='focus'?25:5;const a=get('focusSessions',[]);a.unshift({mode,minutes:mins,at:new Date().toISOString()});put('focusSessions',a.slice(0,300));put('focusTotalMinutes',(Number(get('focusTotalMinutes',0))||0)+mins);if(typeof log==='function')log('Completed session: '+(mode==='focus'?'Focus':'Break'));notify('Session complete! Well done.');update();}}
 modules.focus=function(){stop();mode='focus';remaining=1500;modal('Focus Reactor — Focus Reactor',`<div class="toolbox reactor-hero"><div class="reactor-orb">RX</div><h3>Smart Timer</h3><div class="reactor-clock" id="v8FocusClock">25:00</div><p class="hint" id="v8FocusStatus">Timer paused</p><div class="reactor-modes"><button class="action selected" data-v8-mode="focus">Focus · 25 minutes</button><button class="action" data-v8-mode="break">Break · 5 minutes</button></div><div class="reactor-actions"><button class="primary" id="v8FocusToggle">Start</button><button class="action" id="v8FocusReset">Reset</button></div></div><div class="toolbox"><h3>Focus History</h3><p>Total Minutes: <b>${Number(get('focusTotalMinutes',0))||0}</b></p><div>${get('focusSessions',[]).slice(0,8).map(x=>`<div class="logitem"><span>${x.mode==='focus'?'Focus':'Break'} · ${x.minutes} minutes</span><small>${new Date(x.at).toLocaleString('en-US')}</small></div>`).join('')||'<p class="empty">No completed sessions yet.</p>'}</div></div>`);qa('[data-v8-mode]').forEach(b=>b.onclick=()=>{stop();mode=b.dataset.v8Mode;remaining=(mode==='focus'?25:5)*60;qa('[data-v8-mode]').forEach(x=>x.classList.toggle('selected',x===b));update();});q('#v8FocusToggle').onclick=()=>{if(running){remaining=Math.max(0,Math.ceil((focusEnd-Date.now())/1000));stop();update();}else{if(remaining<=0)remaining=(mode==='focus'?25:5)*60;running=true;focusEnd=Date.now()+remaining*1000;focusTimer=setInterval(tick,250);update();}};q('#v8FocusReset').onclick=()=>{stop();remaining=(mode==='focus'?25:5)*60;update();};update();};

 // Settings with live palettes, animation switch, persistent theme, and atomic backup import.
 modules.settings=function(){const p=prefs();modal('REVOX STUDIOS Settings V24.0',`<div class="toolbox"><h3>Live Color Themes</h3><div class="color-swatches">${palettes.map((c,i)=>`<button type="button" class="swatch v8-swatch" style="background:linear-gradient(135deg,${c[1]},${c[2]})" data-v8-palette="${i}" aria-label="Color ${i+1}"></button>`).join('')}</div><label class="settingrow">Light mode <input type="checkbox" id="v8Light" ${p.light?'checked':''}></label><label class="settingrow">Animations <input type="checkbox" id="v8Motion" ${p.motion?'checked':''}></label><label class="settingrow">Interface size <select id="v8Density"><option value="normal">Normal</option><option value="compact">Compact</option><option value="large">Large</option></select></label><p class="hint">Settings are saved on this device and applied immediately.</p></div><div class="toolbox"><h3>Data Vault — Backup</h3><button class="primary small" id="v8Export">Export Full Backup</button><label class="action importlabel">Import Backup<input type="file" id="v8Import" accept=".json,application/json"></label><p class="hint">Before import, the file structure and checksum are verified. A temporary backup is saved to allow rollback if storage fails.</p></div><div class="toolbox"><h3>Data Management</h3><button class="action danger" id="v8Reset">Clear REVOX STUDIOS Data</button><p class="hint">This permanently clears data in this browser. Export a backup first if you need your data.</p></div><div class="toolbox"><h3>About the App</h3><p>REVOX STUDIOS V24.0 — Offline local tools that run inside the app. Some features, such as building APKs or controlling other games, require external Android tools.</p></div>`);q('#v8Density').value=p.density;q('#v8Light').onchange=e=>{savePrefs({light:e.target.checked});notify('Appearance changed');};q('#v8Motion').onchange=e=>{savePrefs({motion:e.target.checked});notify('Animation settings updated');};q('#v8Density').onchange=e=>{savePrefs({density:e.target.value});notify('Interface size changed');};qa('[data-v8-palette]').forEach(b=>b.onclick=()=>{savePrefs({palette:b.dataset.v8Palette});qa('[data-v8-palette]').forEach(x=>x.classList.toggle('chosen',x===b));notify('Color palette applied');});q('#v8Export').onclick=()=>{download('nexus-x-v13-1-backup.json',backupText());log('Exported backup V13.1');notify('Backup created');};q('#v8Import').onchange=async e=>{const f=e.target.files?.[0];if(!f)return;const old={};try{if(f.size>10*1024*1024)throw Error('File exceeds 10MB');const staged=validateBackup(JSON.parse(await f.text()));Object.keys(staged).forEach(k=>old[k]=localStorage.getItem('nx2_'+k));for(const [k,v] of Object.entries(staged))if(!put(k,v))throw Error('Unable to Save');notify('Imported '+Object.keys(staged).length+' items');log('Imported backup V13.1');setTimeout(()=>location.reload(),700);}catch(err){for(const [k,v] of Object.entries(old)){try{if(v===null)localStorage.removeItem('nx2_'+k);else localStorage.setItem('nx2_'+k,v);}catch{}}notify('Import failed: '+err.message);}e.target.value='';};q('#v8Reset').onclick=()=>{if(!confirm('All REVOX STUDIOS data in this browser will be deleted. Are you sure?'))return;Object.keys(localStorage).filter(k=>k.startsWith('nx2_')).forEach(k=>localStorage.removeItem(k));notify('Data cleared');setTimeout(()=>location.reload(),400);};applyPrefs();};

 // Unified search and global theme button; all module shortcuts point to current modules.
 const catalog=[['APK Studio','apk'],['Terminal X','terminal'],['Game Center','games'],['File Intelligence','files'],['Code Lab','code'],['Addon Forge','addons'],['Arcade Lab','arcade'],['Mission Control','missions'],['Focus Reactor','focus'],['Core Scanner','diagnostics'],['Notes','notes'],['Secret Room','vault'],['Tasks','tasks'],['Statistics','stats'],['Settings','settings']];
 if(q('#quickSearch'))q('#quickSearch').onclick=()=>{modal('Search REVOX STUDIOS',`<input class="searchbox" id="v8Search" placeholder="Enter a tool name..."><div id="v8SearchResults" class="toolbox"></div>`);const draw=()=>{const term=q('#v8Search').value.trim().toLocaleLowerCase('en-US');q('#v8SearchResults').innerHTML=catalog.filter(x=>(x[0]+' '+x[1]).toLocaleLowerCase('en-US').includes(term)).map(x=>`<button type="button" class="action" data-v8-open="${x[1]}">${esc(x[0])}</button>`).join('')||'<p class="empty">No results found.</p>';qa('[data-v8-open]').forEach(b=>b.onclick=()=>{const id=b.dataset.v8Open;close();modules[id]?.();});};q('#v8Search').oninput=draw;draw();q('#v8Search').focus();};
 if(q('#themeBtn'))q('#themeBtn').onclick=()=>{savePrefs({light:!prefs().light});notify(prefs().light?'Light mode':'Dark mode');};
 if(q('#settingsBtn'))q('#settingsBtn').onclick=()=>modules.settings();
 qa('.module[data-module]').forEach(el=>el.onclick=()=>modules[el.dataset.module]?.());qa('.quick[data-module]').forEach(el=>el.onclick=()=>modules[el.dataset.module]?.());
 qa('[data-jump]').forEach(b=>b.onclick=()=>document.getElementById(b.dataset.jump)?.scrollIntoView({behavior:prefs().motion?'smooth':'auto'}));
 // Button press feedback and keyboard accessibility.
 document.addEventListener('pointerdown',e=>{const b=e.target.closest('button');if(!b||b.disabled||document.body.classList.contains('reduce-motion'))return;b.classList.remove('v8-tap');void b.offsetWidth;b.classList.add('v8-tap');setTimeout(()=>b.classList.remove('v8-tap'),260);},{passive:true});
 const oldClose=close;close=function(){stop();oldClose();};
 document.addEventListener('keydown',e=>{if(e.key==='Escape')close();});
 // Register added tools in existing card grid if not already present.
 const grid=q('.modules');if(grid){[['focus','Focus Reactor','Focus Reactor','Focus and break timer with session history','cyan','◷'],['diagnostics','Core Scanner','Core Diagnostics','Check storage and local features','green','◎']].forEach(([id,name,sub,desc,color,ico])=>{if(grid.querySelector(`[data-module="${id}"]`))return;const card=document.createElement('article');card.className='module';card.dataset.module=id;card.innerHTML=`<div class="module-icon ${color}">${ico}</div><div><h3>${name}</h3><p>${desc}</p><small>${sub}</small></div><button class="arrow" type="button">←</button>`;card.onclick=()=>modules[id]?.();grid.append(card);});}

 // V9: Persistent focus timer. It pauses safely when leaving the module and survives reloads.
 const focusStoreKey='focusState';
 let v9FocusInterval=null, v9Mode='focus', v9Remaining=1500, v9Deadline=0, v9Running=false;
 const v9Duration=m=>m==='focus'?1500:300;
 function v9SaveFocus(){put(focusStoreKey,{mode:v9Mode,remaining:Math.max(0,Math.ceil(v9Remaining)),running:v9Running,deadline:v9Running?v9Deadline:0});}
 function v9LoadFocus(){const st=get(focusStoreKey,null);if(st&&['focus','break'].includes(st.mode)&&Number.isFinite(Number(st.remaining))){v9Mode=st.mode;v9Remaining=Math.max(0,Math.min(v9Duration(v9Mode),Number(st.remaining)));if(st.running&&Number(st.deadline)>Date.now()){v9Deadline=Number(st.deadline);v9Remaining=Math.max(0,Math.ceil((v9Deadline-Date.now())/1000));v9Running=true;}else{v9Running=false;v9Deadline=0;if(st.running&&Number(st.deadline)>0&&Number(st.deadline)<=Date.now()&&Number(st.remaining)>0){const mins=v9Duration(v9Mode)/60,a=get('focusSessions',[]);a.unshift({mode:v9Mode,minutes:mins,at:new Date().toISOString()});put('focusSessions',a.slice(0,500));if(v9Mode==='focus')put('focusTotalMinutes',(Number(get('focusTotalMinutes',0))||0)+mins);v9Remaining=0;log('A session completed while the app was closed');}}}else{v9Mode='focus';v9Remaining=1500;v9Running=false;}}
 function v9Stop(persist=true){if(v9FocusInterval){clearInterval(v9FocusInterval);v9FocusInterval=null;}if(v9Running&&v9Deadline)v9Remaining=Math.max(0,Math.ceil((v9Deadline-Date.now())/1000));v9Running=false;v9Deadline=0;if(persist)v9SaveFocus();}
 function v9RenderFocus(){const clock=q('#v9FocusClock');if(clock)clock.textContent=String(Math.floor(v9Remaining/60)).padStart(2,'0')+':'+String(v9Remaining%60).padStart(2,'0');const status=q('#v9FocusStatus');if(status)status.textContent=v9Running?'Session is running — Time is saved automatically':(v9Remaining===0?'Session completed':'Paused');const toggle=q('#v9FocusToggle');if(toggle)toggle.textContent=v9Running?'Pause':'Start';qa('[data-v9-focus-mode]').forEach(b=>b.classList.toggle('selected',b.dataset.v9FocusMode===v9Mode));}
 function v9FinishFocus(){v9Stop(false);v9Remaining=0;const mins=v9Duration(v9Mode)/60;const sessions=get('focusSessions',[]);sessions.unshift({mode:v9Mode,minutes:mins,at:new Date().toISOString()});put('focusSessions',sessions.slice(0,500));if(v9Mode==='focus')put('focusTotalMinutes',(Number(get('focusTotalMinutes',0))||0)+mins);v9SaveFocus();log('Completed session: '+(v9Mode==='focus'?'Focus':'Break'));notify('Session complete!');v9RenderFocus();}
 function v9Tick(){v9Remaining=Math.max(0,Math.ceil((v9Deadline-Date.now())/1000));v9RenderFocus();if(v9Remaining===0)v9FinishFocus();else v9SaveFocus();}
 modules.focus=function(){v9LoadFocus();modal('Focus Reactor — Focus Reactor V9',`<div class="toolbox reactor-hero"><div class="reactor-orb">RX</div><h3>Smart Focus Timer</h3><p>Time is saved automatically, even if you close and reopen the app.</p><div class="reactor-clock" id="v9FocusClock">25:00</div><p id="v9FocusStatus" class="hint">Paused</p><div class="reactor-modes"><button class="action" data-v9-focus-mode="focus">Focus · 25 minutes</button><button class="action" data-v9-focus-mode="break">Break · 5 minutes</button></div><div class="reactor-actions"><button class="primary" id="v9FocusToggle">Start</button><button class="action" id="v9FocusReset">Reset</button></div></div><div class="toolbox"><h3>Your Statistics</h3><div class="dashboard-grid"><div class="dashbox"><small>Focus Minutes</small><b>${Number(get('focusTotalMinutes',0))||0}</b></div><div class="dashbox"><small>Completed Sessions</small><b>${get('focusSessions',[]).length}</b></div></div><p class="hint">The timer uses your device clock. Make sure the date and time are correct.</p></div>`);
 qa('[data-v9-focus-mode]').forEach(b=>b.onclick=()=>{if(v9Running){notify('Pause the timer before changing modes');return;}v9Mode=b.dataset.v9FocusMode;v9Remaining=v9Duration(v9Mode);v9SaveFocus();v9RenderFocus();});
 q('#v9FocusToggle').onclick=()=>{if(v9Running){v9Stop();}else{if(v9Remaining<=0)v9Remaining=v9Duration(v9Mode);v9Running=true;v9Deadline=Date.now()+v9Remaining*1000;v9SaveFocus();v9FocusInterval=setInterval(v9Tick,500);}v9RenderFocus();};
 q('#v9FocusReset').onclick=()=>{v9Stop(false);v9Remaining=v9Duration(v9Mode);v9SaveFocus();v9RenderFocus();};
 if(v9Running){if(v9FocusInterval)clearInterval(v9FocusInterval);v9FocusInterval=setInterval(v9Tick,500);}v9RenderFocus();};
 // Pause countdown accurately whenever another module or the close button is used.
 const v9PreviousClose=close;close=function(){if(v9Running)v9Stop();v9PreviousClose();};
 const v9OldModuleOpen=modules;
 // Habit Matrix: real daily completion records, streaks and persistence.
 modules.habits=function(){const day=()=>{const d=new Date();return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');};let todayKey=day();modal('Habit Matrix — Habit Tracker',`<div class="toolbox"><h3>Add a New Habit</h3><div class="v8-form"><input class="field" id="v9HabitName" maxlength="60" placeholder="Example: Read for 15 minutes"><button class="primary small" id="v9HabitAdd">Add</button></div><p class="hint">Check the habit when you complete it today. Your history is saved on your device.</p></div><div class="toolbox"><div class="section-head"><h3>Today’s Habits</h3><span class="chip" id="v9HabitProgress">0 / 0</span></div><div class="v8-progress"><span id="v9HabitBar"></span></div><div id="v9HabitList"></div></div>`);
 const draw=()=>{const habits=get('habits',[]),checks=get('habitChecks',{});let done=0;const list=q('#v9HabitList');habits.forEach(h=>{if((checks[h.id]||[]).includes(todayKey))done++;});q('#v9HabitProgress').textContent=done+' / '+habits.length;q('#v9HabitBar').style.width=(habits.length?done/habits.length*100:0)+'%';list.innerHTML=habits.map(h=>{const dates=checks[h.id]||[],checked=dates.includes(todayKey);let streak=0,d=new Date(todayKey+'T12:00:00');while(dates.includes(d.toISOString().slice(0,10))){streak++;d.setDate(d.getDate()-1);}return `<div class="v9-habit-row"><label><input type="checkbox" data-v9-habit-check="${esc(h.id)}" ${checked?'checked':''}><span><b>${esc(h.name)}</b><small>${streak} day streak · ${dates.length} days total</small></span></label><button class="action danger" data-v9-habit-del="${esc(h.id)}">Delete</button></div>`;}).join('')||'<div class="empty">You have not added any habits yet. Start with a small, easy habit.</div>';
 qa('[data-v9-habit-check]').forEach(b=>b.onchange=()=>{const id=b.dataset.v9HabitCheck,c=get('habitChecks',{}),a=new Set(c[id]||[]);if(b.checked)a.add(todayKey);else a.delete(todayKey);c[id]=[...a].sort();put('habitChecks',c);draw();log(b.checked?'Completed today’s habit':'Unchecked habit');});
 qa('[data-v9-habit-del]').forEach(b=>b.onclick=()=>{if(!confirm('Delete this habit and its history?'))return;put('habits',get('habits',[]).filter(h=>h.id!==b.dataset.v9HabitDel));const c=get('habitChecks',{});delete c[b.dataset.v9HabitDel];put('habitChecks',c);draw();log('Deleted habit');});};
 q('#v9HabitAdd').onclick=()=>{const name=q('#v9HabitName').value.trim();if(!name){notify('Enter a habit name');return;}const a=get('habits',[]);if(a.some(h=>h.name.toLowerCase()===name.toLowerCase())){notify('This habit already exists');return;}a.push({id:'h'+Date.now().toString(36)+Math.random().toString(36).slice(2,6),name,createdAt:new Date().toISOString()});put('habits',a);q('#v9HabitName').value='';draw();log('Added habit: '+name);};q('#v9HabitName').onkeydown=e=>{if(e.key==='Enter')q('#v9HabitAdd').click();};draw();};
 // Refresh diagnostics with meaningful checks, including storage quota where supported.
 modules.diagnostics=function(){const rows=[];const check=(n,ok,d)=>rows.push({n,ok:!!ok,d});let storage=false;try{const k='nx2_v9_probe';localStorage.setItem(k,'ok');storage=localStorage.getItem(k)==='ok';localStorage.removeItem(k);}catch{}check('Local Storage',storage,storage?'Read/write successful':'Storage unavailable');check('File API',!!window.File&&!!window.Blob,'File selection and export creation');check('SHA-256 hashing',!!(window.crypto&&crypto.subtle),'May require HTTPS or a secure context');check('Service Worker',('serviceWorker'in navigator)&&location.protocol!=='file:','Offline operation depends on browser and runtime support');check('Backup',typeof backupText==='function','JSON export/import with checksum');const dataKeys=['projects','games','sessions','notes','tasks','addons','snippets','habits','networkEvents'];for(const k of dataKeys){const v=get(k,[]);check('Data: '+k,Array.isArray(v),Array.isArray(v)?v.length+' items':'Invalid format');}modal('Core Scanner — V24.0 Diagnostics',`<div class="scanner-head"><div class="scanner-pulse">◎</div><div><h3>Local Scan Results</h3><p class="hint">Checks browser capabilities and data structure only; it is not a security or antivirus scan.</p></div></div><div class="scanner-list">${rows.map(r=>`<div class="scanner-row"><span class="scanner-mark ${r.ok?'ok':'warn'}">${r.ok?'✓':'!'}</span><div><b>${esc(r.n)}</b><small>${esc(r.d)}</small></div><strong>${r.ok?'Ready':'Limited'}</strong></div>`).join('')}</div><button class="primary small" id="v9ScanAgain">Run Scan Again</button>`);q('#v9ScanAgain').onclick=()=>modules.diagnostics();};
 // Privacy Center: transparent local-data disclosure and clear-data controls.
 modules.privacy=function(){modal('Privacy Center — REVOX STUDIOS',`
   <div class="toolbox"><h3>Local-only privacy</h3><p>REVOX STUDIOS V24.0 does not use external account providers, remote AI gateways, cloud profiles, or usage analytics. Tasks, notes, habits, settings, projects, logs, and saved workspace records are stored locally on this device.</p></div>
   <div class="toolbox"><h3>Data and backups</h3><ul class="privacy-list"><li>Selected files are processed locally in the app and are not uploaded.</li><li>Code Lab previews run inside a sandboxed frame.</li><li>Export a local backup before uninstalling or clearing app data.</li><li>Local data is not synchronized across devices.</li></ul><button type="button" class="action" id="privacyOpenSettings">Open Data Settings</button></div>
   <div class="toolbox"><h3>Network behavior</h3><p>Cloud and remote API features are removed. Network Guard reports device connectivity state only. Cyber Lab contains offline educational simulations and does not send test requests. The Android app does not request internet access.</p></div>
 `);q('#privacyOpenSettings').onclick=()=>{close();modules.settings();};};
 // Extend search and add the new working module to the module gallery.
 const v9Catalog=[['مركز القيادة ثلاثي الأبعاد','commandCenter','3d command center nexus core'],['العالم الرقمي','nexusWorld','nexus world'],['التوأم الرقمي','digitalTwin','digital twin device'],['حارس الشبكة','networkGuard','network guard connection'],['أكاديمية ريفوكس','academy','academy lessons learning'],['مصفوفة العادات','habits','habit matrix'],['مفاعل التركيز','focus','focus reactor timer'],['ماسح النواة','diagnostics','core scanner'],['مصفوفة المهام','tasks','task matrix'],['استوديو الذاكرة','notes','memory studio notes'],['مركز الألعاب','games','game center'],['استوديو APK','apk','apk studio'],['ذكاء الملفات','files','file intelligence'],['مختبر البرمجة','code','code lab'],['مصنع الإضافات','addons','addon forge'],['مختبر الألعاب المصغّرة','arcade','arcade lab'],['مركز المهمات','missions','mission control'],['المحطة X','terminal','terminal x'],['خزنة البيانات','settings','data vault settings'],['الغرفة السرية','vault','secret room'],['الإحصائيات','stats','statistics'],['مركز الخصوصية','privacy','privacy policy'],['الإعدادات','settings','preferences']];
 if(q('#quickSearch'))q('#quickSearch').onclick=()=>{modal('البحث في REVOX STUDIOS V24.0',`<input class="searchbox" id="v9Search" placeholder="ابحث باسم الأداة أو وظيفتها..." autocomplete="off"><div class="toolbox" id="v9SearchResults"></div>`);const draw=()=>{const term=q('#v9Search').value.trim().toLocaleLowerCase();q('#v9SearchResults').innerHTML=v9Catalog.filter(x=>x.join(' ').toLocaleLowerCase().includes(term)).map(x=>`<button class="action" type="button" data-v9-search="${x[1]}">${esc(x[0])}</button>`).join('')||'<p class="empty">لم يتم العثور على نتائج.</p>';qa('[data-v9-search]').forEach(b=>b.onclick=()=>{const id=b.dataset.v9Search;close();modules[id]?.();});};q('#v9Search').oninput=draw;draw();q('#v9Search').focus();};
 if(q('#helpBtn'))q('#helpBtn').onclick=()=>{modal('REVOX STUDIOS Help Center',`<div class="toolbox"><h3>Welcome to your workspace</h3><p>REVOX STUDIOS keeps your notes, tasks, projects, and preferences on this device. Use the side navigation to open a tool, or Search to find a feature quickly.</p></div><div class="toolbox"><h3>Quick guides</h3><ul class="privacy-list"><li><b>Personalize:</b> open Visual Theme Studio to choose one of eight color palettes.</li><li><b>Protect your data:</b> open Settings and export a Data Vault backup before reinstalling or clearing app data.</li><li><b>Stay organized:</b> use Task Matrix, Habit Matrix, Notes, and Focus Reactor to manage everyday work.</li><li><b>Learn safely:</b> Cyber Lab contains offline defensive-security lessons; it does not test real websites.</li><li><b>Understand limitations:</b> local data is not synchronized to other devices and the app has no cloud account service.</li></ul></div><div class="toolbox"><h3>Open a useful tool</h3><div class="nx-help-actions"><button class="action" id="nxHelpSettings">Settings & Backup</button><button class="action" id="nxHelpPrivacy">Privacy Center</button><button class="action" id="nxHelpFocus">Focus Timer</button><button class="action" id="nxHelpTasks">Task Matrix</button></div></div>`);const links=[['nxHelpSettings','settings'],['nxHelpPrivacy','privacy'],['nxHelpFocus','focus'],['nxHelpTasks','tasks']];links.forEach(([id,key])=>{const el=q('#'+id);if(el)el.onclick=()=>{close();modules[key]?.();};});};

 const v9Grid=q('.modules');if(v9Grid&&!v9Grid.querySelector('[data-module="habits"]')){const card=document.createElement('article');card.className='module';card.dataset.module='habits';card.innerHTML='<div class="module-icon green">✧</div><div><h3>Habit Matrix</h3><p>Track daily habits and saved streaks.</p><small>Habit Tracker</small></div><button class="arrow" type="button">←</button>';card.onclick=()=>modules.habits();v9Grid.append(card);}



 // Network Guard: privacy-first, read-only connection diagnostics.
 modules.networkGuard=function(){
   modal('Network Guard — Connection Monitor',`
     <div class="toolbox"><h3>Live connection status</h3><p class="hint">Read-only diagnostics. This module does not scan devices, intercept traffic, collect passwords, or reveal Wi-Fi names/IP addresses.</p><div id="nxNetStatus" class="scanner-row"><span class="scanner-mark warn">…</span><div><b>Checking device network</b><small>Waiting for a local status read</small></div><strong>Pending</strong></div><div id="nxNetDetails" class="hint"></div><button class="action" id="nxNetRefresh" type="button">↻ Refresh status</button><label style="display:block;margin:10px 0;font-size:11px"><input type="checkbox" id="nxNetMonitor"> Enable local change monitoring</label></div>
     <div class="toolbox"><h3>Connection observations</h3><div id="nxNetAlerts"><p class="hint">No observations recorded yet.</p></div></div>
     <div class="toolbox"><h3>Recent network events</h3><div id="nxNetHistory"></div><button class="action" id="nxNetExport" type="button">Export JSON report</button><button class="action" id="nxNetClear" type="button">Clear local events</button></div>
     <div class="toolbox"><h3>Security guidance</h3><ul class="privacy-list"><li>Use HTTPS websites and keep Android updated.</li><li>A VPN indicator only means a VPN transport is active; it is not proof of danger.</li><li>Metered networks may have data limits; avoid unknown captive portals.</li><li>This tool cannot determine whether a Wi-Fi network is trustworthy or detect attackers on the network.</li></ul></div>
   `,'NETWORK SECURITY');
   const status=q('#nxNetStatus'),details=q('#nxNetDetails'),alerts=q('#nxNetAlerts'),history=q('#nxNetHistory'),monitor=q('#nxNetMonitor');
   if(!status)return;
   let timer=null,lastSignature='',lastOnline=navigator.onLine;
   const events=()=>db.get('networkEvents',[]);
   const saveEvent=(type,message)=>{const a=events();a.unshift({type,message,time:new Date().toISOString()});db.set('networkEvents',a.slice(0,100));renderHistory();};
   const renderHistory=()=>{const a=events();history.replaceChildren();if(!a.length){const p=document.createElement('p');p.className='hint';p.textContent='No local events yet.';history.append(p);return;}for(const item of a.slice(0,12)){const row=document.createElement('div');row.className='logitem';const label=document.createElement('span');label.textContent=(item.type==='warning'?'⚠ ':'• ')+item.message;const time=document.createElement('small');time.textContent=new Date(item.time).toLocaleString();row.append(label,time);history.append(row);}};
   const renderAlerts=(info)=>{const a=[];if(!info.online)a.push('Device reports no active internet connection.');if(info.validated===false)a.push('Android does not currently validate internet access on the active network.');if(info.metered)a.push('The active connection may be metered; watch data usage.');if(info.vpn)a.push('A VPN transport is active. This is informational, not a threat verdict.');if(info.native===false)a.push('Native Android details are unavailable; showing browser-level information only.');alerts.replaceChildren();if(!a.length)a.push('No notable connection conditions detected by the available indicators.');for(const msg of a){const p=document.createElement('p');p.className='hint';p.textContent='• '+msg;alerts.append(p);}};
   const getInfo=()=>{let native=null;try{if(window.NexusNetwork&&typeof window.NexusNetwork.getStatus==='function')native=JSON.parse(window.NexusNetwork.getStatus());}catch(e){}const c=navigator.connection||navigator.mozConnection||navigator.webkitConnection;return {native:!!native,online:native?!!native.online:navigator.onLine,validated:native?!!native.validated:null,metered:native?!!native.metered:null,vpn:native?!!native.vpn:false,transports:native&&Array.isArray(native.transports)?native.transports:[],effectiveType:c?.effectiveType||'Not exposed',downlink:c?.downlink??null,rtt:c?.rtt??null};};
   const refresh=()=>{const info=getInfo();status.replaceChildren();const mark=document.createElement('span');mark.className='scanner-mark '+(info.online?'ok':'warn');mark.textContent=info.online?'✓':'!';const body=document.createElement('div');const b=document.createElement('b');b.textContent=info.online?'Internet appears available':'No internet connection';const small=document.createElement('small');small.textContent=info.native?'Android network status read locally':'Browser network status';body.append(b,small);const strong=document.createElement('strong');strong.textContent=info.online?'Online':'Offline';status.append(mark,body,strong);const rows=[['Platform',info.native?'Android native':'Browser'],['Transport',info.transports.join(', ')||'Not exposed'],['Validated internet',info.validated===null?'Not exposed':info.validated?'Yes':'No'],['Metered',info.metered===null?'Not exposed':info.metered?'Yes':'No'],['VPN',info.native?(info.vpn?'Active':'Not detected'):'Not exposed'],['Browser connection',info.effectiveType],['Estimated downlink',info.downlink===null?'Not exposed':info.downlink+' Mbps'],['Estimated latency',info.rtt===null?'Not exposed':info.rtt+' ms']];details.replaceChildren();for(const [k,v] of rows){const p=document.createElement('p');p.className='hint';p.textContent=k+': '+v;details.append(p);}renderAlerts(info);const signature=[info.online,info.validated,info.metered,info.vpn,info.transports.join(',')].join('|');if(lastSignature&&signature!==lastSignature)saveEvent('info','Network state changed: '+(info.online?'online':'offline')+' · '+(info.transports.join(', ')||'transport unavailable'));lastSignature=signature;return info;};
   const onOnline=()=>{saveEvent('info','Browser reports internet restored');refresh();};const onOffline=()=>{saveEvent('warning','Browser reports connection lost');refresh();};const c=navigator.connection||navigator.mozConnection||navigator.webkitConnection;const onChange=()=>{saveEvent('info','Browser connection characteristics changed');refresh();};
   window.addEventListener('online',onOnline);window.addEventListener('offline',onOffline);if(c&&c.addEventListener)c.addEventListener('change',onChange);
   q('#nxNetRefresh').onclick=()=>{refresh();log('Refreshed Network Guard diagnostics');};
   monitor.onchange=()=>{if(monitor.checked){timer=setInterval(refresh,15000);saveEvent('info','Local network change monitoring enabled');}else{if(timer)clearInterval(timer);timer=null;saveEvent('info','Local network change monitoring paused');}renderHistory();};
   q('#nxNetExport').onclick=()=>{const report={app:'REVOX STUDIOS',module:'Network Guard',createdAt:new Date().toISOString(),current:getInfo(),events:events()};const blob=new Blob([JSON.stringify(report,null,2)],{type:'application/json'});const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download='nexus-network-guard-report.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);log('Exported Network Guard report');};
   q('#nxNetClear').onclick=()=>{db.set('networkEvents',[]);renderHistory();log('Cleared Network Guard event history');};
   renderHistory();refresh();
   const cleanup=()=>{if(timer)clearInterval(timer);timer=null;window.removeEventListener('online',onOnline);window.removeEventListener('offline',onOffline);if(c&&c.removeEventListener)c.removeEventListener('change',onChange);window.removeEventListener('nx-modal-close',cleanup);};window.addEventListener('nx-modal-close',cleanup,{once:true});
 };

 applyPrefs();

 const privacyFooter=q('footer [data-module="privacy"]');if(privacyFooter)privacyFooter.onclick=()=>modules.privacy();
 const privacyGrid=q('.modules');if(privacyGrid&&!privacyGrid.querySelector('[data-module="privacy"]')){const card=document.createElement('article');card.className='module';card.dataset.module='privacy';card.innerHTML='<div class="module-icon blue">♧</div><div><h3>Privacy Center</h3><p>Information about local data and the privacy policy.</p><small>Privacy Center</small></div><button class="arrow" type="button">←</button>';card.onclick=()=>modules.privacy();privacyGrid.append(card);}
 if(privacyGrid&&!privacyGrid.querySelector('[data-module="networkGuard"]')){const card=document.createElement('article');card.className='module';card.dataset.module='networkGuard';card.innerHTML='<div class="module-icon cyan">⌁</div><div><h3>Network Guard</h3><p>Read-only network status, local change alerts, and diagnostics export.</p><small>Network Security</small></div><button class="arrow" type="button">←</button>';card.onclick=()=>modules.networkGuard();privacyGrid.append(card);}
 const count=privacyGrid?privacyGrid.querySelectorAll('[data-module]').length:0;const stat=q('.stats div:nth-child(2) b');if(stat)stat.textContent=count+' modules';const chip=q('#modules .chip');if(chip)chip.textContent=count+' modules';
 const brand=q('.brand sup');if(brand)brand.textContent='V24.0';qa('.version').forEach(x=>x.textContent='إصدار البناء 24.0');const title=q('title');if(title)title.textContent='REVOX STUDIOS V24.0 — مركز القيادة العربي';const footer=q('footer');if(footer?.lastElementChild)footer.lastElementChild.textContent='V24.0';
})();
