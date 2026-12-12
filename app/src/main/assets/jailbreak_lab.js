/* REVOX STUDIOS V12.1 compatible module. */
/* Included in REVOX STUDIOS V12.0 release bundle. */
/* REVOX STUDIOS 11.3 — Jailbreak & Root Lab (read-only education and device capability checks). */
(() => {
  'use strict';
  if (typeof modules === 'undefined' || typeof modal !== 'function') return;
  const $ = s => document.querySelector(s);
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const KEY = 'nexus-x-jailbreak-lab-checklist-v1';
  const checklist = [
    'I have a recent backup of important photos and files.',
    'I understand that system modification can reduce device security.',
    'I will not install unknown APKs, profiles, certificates, or configuration files.',
    'I will not share passwords, verification codes, or account recovery keys.',
    'I checked the device maker’s official support and warranty information.',
    'I understand that this browser tool cannot verify Root or Jailbreak status.'
  ];
  const readChecks = () => { try { const v = JSON.parse(localStorage.getItem(KEY) || '[]'); return Array.isArray(v) ? v : []; } catch { return []; } };
  const saveChecks = v => { try { localStorage.setItem(KEY, JSON.stringify(v)); return true; } catch { return false; } };
  function platformInfo() {
    const ua = navigator.userAgent || 'Unavailable';
    let platform = 'Unknown platform';
    if (/Android/i.test(ua)) platform = 'Android';
    else if (/iPhone|iPad|iPod/i.test(ua)) platform = 'Apple mobile device';
    else if (/Windows/i.test(ua)) platform = 'Windows';
    else if (/Macintosh|Mac OS/i.test(ua)) platform = 'macOS';
    else if (/Linux/i.test(ua)) platform = 'Linux';
    const browser = /Edg\//.test(ua) ? 'Microsoft Edge' : /Firefox\//.test(ua) ? 'Firefox' : /Chrome\//.test(ua) ? 'Chrome / Android WebView' : /Safari\//.test(ua) ? 'Safari / WebKit' : 'Other / embedded browser';
    return {platform,browser,ua,language:navigator.language || 'Unknown',online:navigator.onLine ? 'Online' : 'Offline',secure:window.isSecureContext ? 'Yes' : 'No',storage:('storage' in navigator && navigator.storage && navigator.storage.estimate) ? 'Available' : 'Limited',indexedDB:('indexedDB' in window) ? 'Available' : 'Unavailable',standalone: (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches) ? 'Installed app / standalone' : 'Browser tab'};
  }
  function makeReport(info, checks) {
    return [
      'REVOX STUDIOS — JAILBREAK & ROOT LAB',
      'Read-only device information and safety checklist',
      '', `Platform: ${info.platform}`, `Browser: ${info.browser}`, `Language: ${info.language}`,
      `Network state: ${info.online}`, `Secure context: ${info.secure}`, `Local storage API: ${info.storage}`,
      `IndexedDB: ${info.indexedDB}`, `Display mode: ${info.standalone}`,
      '', 'ROOT / JAILBREAK STATUS: NOT CHECKED',
      'A web page or ordinary WebView cannot reliably confirm whether Android Root or iOS Jailbreak is present. This report does not attempt exploit-based detection.',
      '', 'SAFETY CHECKLIST', ...checklist.map((item,i)=>(checks.includes(i)?'[x] ':'[ ] ')+item),
      '', 'SAFETY NOTE',
      'Jailbreak and Root modify normal platform security boundaries and may affect data protection, app compatibility, updates, and warranty/support. Avoid unknown tools and never provide credentials to websites or apps claiming one-tap unlocking.',
      '', 'User agent:', info.ua
    ].join('\n');
  }
  function download(text, name) {
    const url = URL.createObjectURL(new Blob([text], {type:'text/plain;charset=utf-8'}));
    const a = document.createElement('a'); a.href=url; a.download=name; document.body.append(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1500);
  }
  modules.jailbreak = function () {
    const info = platformInfo();
    modal('Jailbreak & Root Lab', `
      <div class="nxjl-hero"><div><span class="devwb-kicker">DEVICE SECURITY · READ ONLY</span><h3>Understand your device.</h3><p>Learn the difference between Root and Jailbreak, review basic browser capabilities, and keep a local safety checklist.</p></div><div class="nxjl-mark">RX<br><small>LAB</small></div></div>
      <div class="toolbox"><div class="section-head"><h3>Device overview</h3><span class="chip">Local check</span></div><div class="nxjl-grid" id="nxjlInfo"></div><button class="action" type="button" id="nxjlRefresh">↻ Refresh device information</button><p class="hint">These are browser-visible details only. A web page cannot reliably determine Root/Jailbreak state or inspect protected system files.</p></div>
      <div class="toolbox"><h3>Root vs Jailbreak</h3><div class="nxjl-compare"><article><b>Android · Root</b><p>Elevated access to parts of Android normally restricted to apps. It can change the device’s security model and may affect updates, app checks, and support.</p></article><article><b>iPhone · Jailbreak</b><p>Modification of iOS restrictions to allow changes outside Apple’s normal app and system controls. Compatibility depends on the exact device and iOS release.</p></article></div></div>
      <div class="toolbox"><div class="section-head"><h3>Safety checklist</h3><span class="chip" id="nxjlProgress">0 / 6 reviewed</span></div><p class="hint">Tick each item after you have considered it. Progress is saved only in this browser on this device.</p><div class="nxjl-checklist" id="nxjlChecklist"></div><div class="nxjl-actions"><button class="primary" type="button" id="nxjlExport">Export safety report</button><button class="action" type="button" id="nxjlReset">Reset checklist</button></div><div class="nxjl-notice"><b>Watch out for one-tap claims</b><p>Be cautious of social-media links or apps promising universal Root/Jailbreak. Never install unknown profiles or packages, disable device protections, or share account credentials to “unlock” a phone.</p></div></div>
      <div class="toolbox"><h3>What this lab does not do</h3><p class="hint">It does not exploit vulnerabilities, bypass locks, modify firmware, install Root/Jailbreak, or claim to detect protected system state. It is an educational and read-only companion.</p></div>
    `, 'NEXUS DEVICE SECURITY');
    const drawInfo = () => {
      const x = platformInfo();
      const rows = [['Platform',x.platform],['Browser',x.browser],['Language',x.language],['Network',x.online],['Secure context',x.secure],['Local storage',x.storage],['IndexedDB',x.indexedDB],['Display',x.standalone],['Root / Jailbreak','Not detectable here']];
      $('#nxjlInfo').innerHTML = rows.map(([k,v])=>`<div><small>${esc(k)}</small><b>${esc(v)}</b></div>`).join('');
    };
    const drawChecks = () => {
      const done = readChecks();
      $('#nxjlChecklist').innerHTML = checklist.map((item,i)=>`<label><input type="checkbox" data-nxjl-check="${i}" ${done.includes(i)?'checked':''}><span>${esc(item)}</span></label>`).join('');
      $('#nxjlProgress').textContent = `${done.length} / ${checklist.length} reviewed`;
      $('#nxjlChecklist').querySelectorAll('[data-nxjl-check]').forEach(el=>el.onchange=()=>{
        const next = readChecks().filter(n=>n!==Number(el.dataset.nxjlCheck));
        if(el.checked) next.push(Number(el.dataset.nxjlCheck));
        saveChecks(next); $('#nxjlProgress').textContent = `${next.length} / ${checklist.length} reviewed`;
      });
    };
    drawInfo(); drawChecks();
    $('#nxjlRefresh').onclick=drawInfo;
    $('#nxjlExport').onclick=()=>download(makeReport(platformInfo(),readChecks()),'NEXUS-X-Device-Safety-Report.txt');
    $('#nxjlReset').onclick=()=>{if(!confirm('Reset the safety checklist on this device?'))return;saveChecks([]);drawChecks();};
  };
})();
