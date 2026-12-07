/* REVOX STUDIOS V12.1 compatible module. */
/* Included in REVOX STUDIOS V12.0 release bundle. */
/* REVOX STUDIOS 11.3 — Android ZIP Project Import & Preflight. */
(() => {
  'use strict';
  if (typeof modules === 'undefined' || typeof modal !== 'function') return;
  const $ = s => document.querySelector(s);
  const escText = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const DB_NAME = 'nexus-x-apk-projects-v1';
  const STORE = 'projects';
  const MAX_ARCHIVE = 60 * 1024 * 1024;
  const MAX_ENTRIES = 12000;
  const MAX_EXPANDED = 300 * 1024 * 1024;
  const MAX_FILE = 80 * 1024 * 1024;
  let activeProject = null;

  function openDB() {
    return new Promise((resolve, reject) => {
      if (!('indexedDB' in window)) return reject(new Error('IndexedDB is unavailable in this browser.'));
      const req = indexedDB.open(DB_NAME, 1);
      req.onupgradeneeded = () => { if (!req.result.objectStoreNames.contains(STORE)) req.result.createObjectStore(STORE, {keyPath:'id'}); };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error || new Error('Could not open local project storage.'));
    });
  }
  async function dbPut(value) { const db = await openDB(); return new Promise((resolve,reject)=>{const tx=db.transaction(STORE,'readwrite');tx.objectStore(STORE).put(value);tx.oncomplete=()=>{db.close();resolve(true)};tx.onerror=()=>{db.close();reject(tx.error)}}); }
  async function dbGetAll() { const db=await openDB(); return new Promise((resolve,reject)=>{const tx=db.transaction(STORE,'readonly');const req=tx.objectStore(STORE).getAll();req.onsuccess=()=>{db.close();resolve(req.result||[])};req.onerror=()=>{db.close();reject(req.error)}}); }
  async function dbDelete(id) { const db=await openDB(); return new Promise((resolve,reject)=>{const tx=db.transaction(STORE,'readwrite');tx.objectStore(STORE).delete(id);tx.oncomplete=()=>{db.close();resolve(true)};tx.onerror=()=>{db.close();reject(tx.error)}}); }
  function u16(v,o){return v.getUint16(o,true)} function u32(v,o){return v.getUint32(o,true)}
  function findEOCD(bytes) {
    const view=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
    const start=Math.max(0,bytes.length-65557);
    for(let i=bytes.length-22;i>=start;i--) if(u32(view,i)===0x06054b50) return {view,offset:i};
    throw new Error('ZIP directory is missing or the archive is incomplete.');
  }
  function safePath(path) {
    if(!path || path.includes('\\') || path.startsWith('/') || /^[A-Za-z]:/.test(path)) return false;
    const clean=path.endsWith('/')?path.slice(0,-1):path;
    const parts=clean.split('/');
    return parts.every(p=>p.length>0 && p!=='.' && p!=='..' && !p.includes(':') && !/[\u0000-\u001f]/.test(p));
  }
  const crcTable=(()=>{const t=new Uint32Array(256);for(let n=0;n<256;n++){let c=n;for(let k=0;k<8;k++)c=(c&1)?(0xedb88320^(c>>>1)):(c>>>1);t[n]=c>>>0;}return t;})();
  function crc32(data){let c=0xffffffff;for(let i=0;i<data.length;i++)c=crcTable[(c^data[i])&255]^(c>>>8);return (c^0xffffffff)>>>0;}
  async function inflateRaw(data, expectedSize) {
    if(typeof DecompressionStream!=='function') throw new Error('This Android WebView cannot decompress ZIP entries. Update Android System WebView / Chrome and try again.');
    let stream;
    try { stream = new Blob([data]).stream().pipeThrough(new DecompressionStream('deflate-raw')); }
    catch { throw new Error('This browser does not support ZIP Deflate decompression.'); }
    const reader=stream.getReader(), chunks=[]; let total=0;
    try {
      while(true) {
        const part=await reader.read();
        if(part.done) break;
        total+=part.value.length;
        if(total>expectedSize || total>MAX_FILE) {
          await reader.cancel();
          throw new Error('ZIP entry expands beyond its declared or allowed size.');
        }
        chunks.push(part.value);
      }
    } finally { try { reader.releaseLock(); } catch {} }
    const out=new Uint8Array(total); let offset=0;
    for(const chunk of chunks){out.set(chunk,offset);offset+=chunk.length;}
    return out;
  }
  async function parseZip(file) {
    if(file.size<22) throw new Error('The selected file is too small to be a ZIP archive.');
    if(file.size>MAX_ARCHIVE) throw new Error('Archive exceeds the 60 MB mobile import limit.');
    const bytes=new Uint8Array(await file.arrayBuffer());
    const {view,offset}=findEOCD(bytes);
    const disk=u16(view,offset+4), startDisk=u16(view,offset+6), diskEntries=u16(view,offset+8), totalEntries=u16(view,offset+10), cdSize=u32(view,offset+12), cdOffset=u32(view,offset+16), commentLen=u16(view,offset+20);
    if(disk!==0 || startDisk!==0 || diskEntries!==totalEntries) throw new Error('Multi-disk ZIP archives are not supported.');
    if(totalEntries===0xffff || cdOffset===0xffffffff || cdSize===0xffffffff) throw new Error('ZIP64 archives are not supported by this mobile importer.');
    if(totalEntries>MAX_ENTRIES) throw new Error('Archive contains too many entries.');
    if(offset+22+commentLen!==bytes.length || cdOffset+cdSize!==offset) throw new Error('ZIP directory offsets or trailing data are invalid.');
    const entries=[]; let p=cdOffset, expanded=0;
    const cdView=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
    for(let i=0;i<totalEntries;i++) {
      if(p+46>bytes.length || u32(cdView,p)!==0x02014b50) throw new Error('Invalid ZIP central directory entry.');
      const flags=u16(cdView,p+8), method=u16(cdView,p+10), crc=u32(cdView,p+16), compressed=u32(cdView,p+20), size=u32(cdView,p+24), nameLen=u16(cdView,p+28), extraLen=u16(cdView,p+30), cmtLen=u16(cdView,p+32), localOffset=u32(cdView,p+42), extAttr=u32(cdView,p+38);
      if(flags&1) throw new Error('Encrypted ZIP entries are not supported.');
      if(method!==0 && method!==8) throw new Error('Unsupported ZIP compression method: '+method+'.');
      if(nameLen===0 || p+46+nameLen+extraLen+cmtLen>cdOffset+cdSize) throw new Error('Malformed ZIP file name or entry.');
      const nameBytes=bytes.slice(p+46,p+46+nameLen);
      const name=new TextDecoder((flags&0x800)?'utf-8':'utf-8',{fatal:false}).decode(nameBytes);
      if(!safePath(name)) throw new Error('Unsafe archive path rejected: '+name);
      const unixMode=extAttr>>>16; if((unixMode&0xf000)===0xa000) throw new Error('Symbolic links are not accepted in Android project archives.');
      if(size>MAX_FILE || compressed>MAX_ARCHIVE) throw new Error('An archive entry exceeds the configured per-file limit.');
      expanded+=size; if(expanded>MAX_EXPANDED) throw new Error('Expanded archive exceeds the 300 MB safety limit.');
      entries.push({name,flags,method,crc,compressed,size,localOffset,directory:name.endsWith('/')});
      p+=46+nameLen+extraLen+cmtLen;
    }
    if(p!==cdOffset+cdSize) throw new Error('ZIP directory size does not match its entries.');
    const byName=new Map(); entries.forEach(e=>{if(!e.directory){if(byName.has(e.name))throw new Error('Duplicate file path in archive: '+e.name);byName.set(e.name,e);}});
    async function readEntry(entry) {
      const o=entry.localOffset;
      if(o+30>bytes.length || u32(cdView,o)!==0x04034b50) throw new Error('Invalid local ZIP header: '+entry.name);
      const localFlags=u16(cdView,o+6), localMethod=u16(cdView,o+8);
      const nameLen=u16(cdView,o+26), extraLen=u16(cdView,o+28), start=o+30+nameLen+extraLen, end=start+entry.compressed;
      if(localFlags!==entry.flags || localMethod!==entry.method) throw new Error('Local ZIP header does not match directory metadata: '+entry.name);
      if(o>=cdOffset || start>cdOffset || end>cdOffset) throw new Error('ZIP entry overlaps the central directory: '+entry.name);
      if(end>bytes.length || o+30+nameLen>bytes.length) throw new Error('Truncated ZIP entry: '+entry.name);
      const localName=new TextDecoder('utf-8',{fatal:false}).decode(bytes.slice(o+30,o+30+nameLen));
      if(localName!==entry.name) throw new Error('ZIP entry name mismatch: '+entry.name);
      const raw=bytes.slice(start,end);
      const result=entry.method===0?raw:await inflateRaw(raw,entry.size);
      if(result.length!==entry.size) throw new Error('Uncompressed size mismatch: '+entry.name);
      if(crc32(result)!==entry.crc) throw new Error('ZIP integrity check failed (CRC mismatch): '+entry.name);
      return result;
    }
    return {entries,byName,readEntry,expanded,archiveBytes:bytes};
  }
  function locateRoot(entries) {
    const files=entries.filter(e=>!e.directory).map(e=>e.name);
    const candidates=new Set(['']);
    for(const f of files){const parts=f.split('/');for(let i=1;i<parts.length;i++)candidates.add(parts.slice(0,i).join('/')+'/');}
    const score=root=>{
      const has=s=>files.includes(root+s);
      let n=0; if(has('settings.gradle')||has('settings.gradle.kts'))n+=5;
      if(has('build.gradle')||has('build.gradle.kts'))n+=3;
      if(has('gradlew'))n+=2;
      if(has('gradle/wrapper/gradle-wrapper.properties'))n+=2;
      if(has('app/build.gradle')||has('app/build.gradle.kts'))n+=4;
      if(has('app/src/main/AndroidManifest.xml'))n+=5;
      return n;
    };
    return [...candidates].map(root=>({root,score:score(root)})).sort((a,b)=>b.score-a.score)[0]||{root:'',score:0};
  }
  function extractText(bytes) { return new TextDecoder('utf-8',{fatal:false}).decode(bytes); }
  function parseManifest(text) {
    const pkg=(text.match(/\bpackage\s*=\s*["']([^"']+)/)||[])[1]||'Not declared in manifest';
    const label=(text.match(/android:label\s*=\s*["']([^"']+)/)||[])[1]||'Not declared';
    const min=(text.match(/android:minSdkVersion\s*=\s*["']([^"']+)/)||[])[1]||'Not declared';
    return {pkg,label,min};
  }
  function gradleInfo(text) {
    return {applicationId:(text.match(/applicationId\s*[=( ]\s*["']([^"']+)/)||[])[1]||'',namespace:(text.match(/namespace\s*[=( ]\s*["']([^"']+)/)||[])[1]||'',compileSdk:(text.match(/compileSdk(?:Version)?\s*[=( ]\s*(\d+)/)||[])[1]||'',minSdk:(text.match(/minSdk(?:Version)?\s*[=( ]\s*(\d+)/)||[])[1]||'',targetSdk:(text.match(/targetSdk(?:Version)?\s*[=( ]\s*(\d+)/)||[])[1]||''};
  }
  function downloadBlob(blob,name) { const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),1500); }
  function reportText(project) {
    const r=project.report;
    return `REVOX STUDIOS — ANDROID PROJECT PREFLIGHT\nProject: ${project.name}\nImported: ${project.importedAt}\nArchive: ${project.fileName}\nArchive size: ${(project.fileSize/1048576).toFixed(2)} MB\n\nRESULT: ${r.ready?'READY FOR A GRADLE BUILD':'NOT READY — FIX REQUIRED ITEMS'}\n\nDetected project root: ${r.root||'(archive root)'}\nFiles: ${r.fileCount}\nExpanded size: ${(r.expanded/1048576).toFixed(2)} MB\nManifest package: ${r.manifest.pkg}\nApplication ID: ${r.gradle.applicationId||'Not detected'}\nNamespace: ${r.gradle.namespace||'Not detected'}\nSDK: compile ${r.gradle.compileSdk||'?'} / min ${r.gradle.minSdk||r.manifest.min||'?'} / target ${r.gradle.targetSdk||'?'}\n\nCHECKS\n${r.checks.map(x=>(x.ok?'[PASS] ':'[FIX] ')+x.name+' — '+x.detail).join('\n')}\n\nIMPORTANT\nThis report validates project structure only. It does not compile, sign, install, or certify an APK. A real APK requires a compatible JDK, Android SDK/build-tools, and Gradle execution.\n\nBUILD ON A COMPUTER\n1. Extract the original ZIP into a normal folder.\n2. Open the folder containing settings.gradle or settings.gradle.kts in Android Studio.\n3. Allow Gradle sync to finish and resolve any missing SDK/plugin versions.\n4. Select Build > Build Bundle(s) / APK(s) > Build APK(s).\n5. Find the generated APK under the app module's build/outputs/apk/ directory.\n6. Test it on a device before sharing.\n`;
  }
  async function inspectArchive(file) {
    const zip=await parseZip(file), rootInfo=locateRoot(zip.entries), root=rootInfo.root;
    const path=s=>root+s;
    const files=[...zip.byName.keys()];
    const has=s=>zip.byName.has(path(s));
    const readText=async s=>has(s)?extractText(await zip.readEntry(zip.byName.get(path(s)))):'';
    const settings=await readText('settings.gradle')||await readText('settings.gradle.kts');
    const rootBuild=await readText('build.gradle')||await readText('build.gradle.kts');
    const appBuild=await readText('app/build.gradle')||await readText('app/build.gradle.kts');
    const manifestText=await readText('app/src/main/AndroidManifest.xml');
    const wrapper=has('gradlew') && has('gradle/wrapper/gradle-wrapper.properties');
    const manifest=parseManifest(manifestText), gradle=gradleInfo(appBuild+'\n'+rootBuild);
    const checks=[];
    const add=(name,ok,detail)=>checks.push({name,ok:!!ok,detail});
    add('Android Gradle project root',rootInfo.score>=5,'Found settings/build files at '+(root||'archive root'));
    add('Gradle settings file',!!settings,'settings.gradle or settings.gradle.kts');
    add('Root Gradle build file',!!rootBuild,'build.gradle or build.gradle.kts');
    add('App module build file',!!appBuild,'app/build.gradle or app/build.gradle.kts');
    add('Android manifest',!!manifestText,'app/src/main/AndroidManifest.xml');
    add('Gradle wrapper',wrapper,wrapper?'Wrapper script and wrapper properties found':'Wrapper missing; Android Studio may still build with a configured Gradle installation');
    add('Application ID',!!gradle.applicationId,gradle.applicationId||'applicationId not detected in app Gradle file');
    add('Namespace',!!gradle.namespace,gradle.namespace||'namespace not detected; inspect Android Gradle configuration');
    add('Project source',files.some(f=>f.startsWith(path('app/src/main/java/'))||f.startsWith(path('app/src/main/kotlin/'))),'Java/Kotlin source directory check');
    add('No suspicious path traversal',true,'Archive paths were checked before reading');
    const ready=checks.filter(x=>['Android Gradle project root','Gradle settings file','Root Gradle build file','App module build file','Android manifest','Application ID'].includes(x.name)).every(x=>x.ok);
    return {fileName:file.name,fileSize:file.size,importedAt:new Date().toISOString(),name:file.name.replace(/\.zip$/i,'').slice(0,80)||'Android Project',blob:file,report:{ready,root,fileCount:files.length,expanded:zip.expanded,manifest,gradle,checks}};
  }
  function render(projects) {
    const list=$('#nxZipProjectList'); if(!list)return;
    list.innerHTML=projects.map(p=>`<article class="nxzip-project"><div><b>${escText(p.name)}</b><small>${p.report.ready?'READY FOR GRADLE BUILD':'NEEDS FIXES'} · ${(p.fileSize/1048576).toFixed(2)} MB</small><p>${escText(p.fileName)} · ${p.report.checks.filter(x=>x.ok).length}/${p.report.checks.length} checks passed</p></div><button class="action" data-nxzip-open="${escText(p.id)}">Report</button><button class="action danger" data-nxzip-delete="${escText(p.id)}">Remove</button></article>`).join('')||'<p class="empty">No Android ZIP projects imported yet.</p>';
    list.querySelectorAll('[data-nxzip-open]').forEach(b=>b.onclick=async()=>{const p=(await dbGetAll()).find(x=>x.id===b.dataset.nxzipOpen);if(p)showReport(p);});
    list.querySelectorAll('[data-nxzip-delete]').forEach(b=>b.onclick=async()=>{if(!confirm('Remove this saved project from REVOX STUDIOS?'))return;await dbDelete(b.dataset.nxzipDelete);render(await dbGetAll());});
  }
  function showReport(p) {
    activeProject=p;
    const r=p.report;
    const checks=r.checks.map(x=>`<div class="nxzip-check"><span class="${x.ok?'ok':'bad'}">${x.ok?'✓':'!'}</span><div><b>${escText(x.name)}</b><small>${escText(x.detail)}</small></div></div>`).join('');
    const target=$('#nxZipReport');
    target.innerHTML=`<div class="nxzip-summary ${r.ready?'ready':'needs'}"><b>${r.ready?'PROJECT STRUCTURE READY':'PROJECT NEEDS ATTENTION'}</b><span>${r.checks.filter(x=>x.ok).length} / ${r.checks.length} checks passed</span></div><div class="nxzip-meta"><div><small>Manifest package</small><b>${escText(r.manifest.pkg)}</b></div><div><small>Application ID</small><b>${escText(r.gradle.applicationId||'Not detected')}</b></div><div><small>Namespace</small><b>${escText(r.gradle.namespace||'Not detected')}</b></div><div><small>SDK levels</small><b>${escText(`Compile ${r.gradle.compileSdk||'?'} · Min ${r.gradle.minSdk||r.manifest.min||'?'} · Target ${r.gradle.targetSdk||'?'}`)}</b></div></div><div class="nxzip-checks">${checks}</div><p class="hint">A passing structure check is not a successful build. REVOX STUDIOS currently prepares and validates the ZIP; it does not run Android Gradle Plugin or sign an APK on this device.</p><div class="nxzip-actions"><button class="primary" id="nxZipDownloadOriginal">Download Original ZIP</button><button class="action" id="nxZipDownloadReport">Export Build Report</button><button class="action" id="nxZipBuildGuide">Build Guide</button></div><div class="nxzip-buildnote"><b>Actual APK build</b><p>Open this project in Android Studio on a computer with JDK + Android SDK, sync Gradle, then choose <b>Build → Build APK(s)</b>. The generated APK is produced by Gradle, not by renaming the ZIP.</p></div>`;
    $('#nxZipDownloadOriginal').onclick=()=>downloadBlob(p.blob,p.fileName);
    $('#nxZipDownloadReport').onclick=()=>downloadBlob(new Blob([reportText(p)],{type:'text/plain;charset=utf-8'}),'NEXUS-X-Build-Report.txt');
    $('#nxZipBuildGuide').onclick=()=>downloadBlob(new Blob([reportText(p)],{type:'text/plain;charset=utf-8'}),'NEXUS-X-Build-Guide.txt');
  }
  modules.apk = function () {
    modal('APK Studio · Android ZIP Builder', `
      <div class="nxzip-hero"><div><span class="devwb-kicker">ANDROID PROJECT PIPELINE · V11.3</span><h3>Import. Inspect. Prepare.</h3><p>Import an Android Studio project ZIP, validate its structure, keep it on this device, and export a build report.</p></div><div class="nxzip-emblem">APK</div></div>
      <div class="toolbox"><h3>1 · Import Android Project ZIP</h3><p class="hint">Supported: standard Android Gradle projects containing settings.gradle, an app module, and AndroidManifest.xml. ZIP limit: 60 MB; expanded limit: 300 MB.</p><input class="field" type="file" id="nxZipPick" accept=".zip,application/zip"><div class="nxzip-progress" id="nxZipStatus" aria-live="polite">Waiting for a ZIP project.</div></div>
      <div class="toolbox"><div class="section-head"><h3>2 · Project Report</h3><span class="chip">Local analysis</span></div><div id="nxZipReport"><p class="empty">Import a project ZIP to see its Gradle, manifest, SDK, and source-file checks.</p></div></div>
      <div class="toolbox"><div class="section-head"><h3>3 · Saved Projects</h3><span class="chip" id="nxZipCount">0 projects</span></div><div id="nxZipProjectList"><p class="empty">Loading saved projects…</p></div></div>
      <div class="toolbox"><h3>What this version can build</h3><p class="hint">This release performs real ZIP parsing and project preflight. APK compilation and signing need a running Gradle + Android SDK toolchain. No APK will be claimed as created until that build engine is integrated and reports a successful output.</p></div>
    `, 'NEXUS ANDROID TOOLCHAIN');
    const status=$('#nxZipStatus');
    const refresh=async()=>{try{const all=await dbGetAll();$('#nxZipCount').textContent=all.length+' project'+(all.length===1?'':'s');render(all);}catch(e){$('#nxZipProjectList').innerHTML='<p class="warning">Local project storage unavailable: '+escText(e.message)+'</p>';}};
    $('#nxZipPick').onchange=async e=>{
      const file=e.target.files?.[0]; if(!file)return;
      status.textContent='Reading ZIP directory and validating project files…'; status.className='nxzip-progress';
      try{
        const p=await inspectArchive(file);p.id='nxzip-'+Date.now()+'-'+Math.random().toString(36).slice(2,8);
        await dbPut(p);showReport(p);await refresh();status.textContent=p.report.ready?'Import complete. Project structure is ready for a Gradle build.':'Import complete. Review the failed checks before building.';status.className='nxzip-progress '+(p.report.ready?'good':'warning');
        if(typeof log==='function')log('Imported Android project ZIP: '+p.fileName);
      }catch(err){status.textContent='Import failed: '+err.message;status.className='nxzip-progress warning';if(typeof log==='function')log('Android ZIP import failed: '+err.message);}
      e.target.value='';
    };
    refresh();
  };
})();
