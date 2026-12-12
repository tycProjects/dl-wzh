/* REVOX STUDIOS V19.0 — Digital Twin + NEXUS World.
 * Read-only device/network intelligence. No LAN scanning or data upload.
 */
(() => {
  'use strict';
  const modules = window.modules || (window.modules = {});
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({
    '&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'
  }[c]));
  const readNative = (bridge, method) => {
    try {
      if (bridge && typeof bridge[method] === 'function') {
        const raw = bridge[method]();
        return raw ? JSON.parse(raw) : null;
      }
    } catch (error) {
      console.warn('NEXUS native read unavailable:', error?.message || error);
    }
    return null;
  };
  const bytes = value => {
    const n = Number(value);
    if (!Number.isFinite(n) || n < 0) return 'Not available';
    const units = ['B','KB','MB','GB','TB'];
    let size=n, i=0;
    while(size>=1024 && i<units.length-1){size/=1024;i++;}
    return `${size.toFixed(i>=3?2:1)} ${units[i]}`;
  };
  const percent = (used,total) => total > 0 ? Math.max(0,Math.min(100,Math.round(used/total*100))) : null;
  const browserSnapshot = () => {
    const memoryGB = Number(navigator.deviceMemory) || null;
    return {
      native:false,
      manufacturer:'Not exposed in browser',
      model:'Browser / PWA',
      androidVersion:'Not exposed',
      sdkInt:null,
      totalRam:memoryGB ? memoryGB*1024**3 : null,
      availableRam:null,
      totalStorage:null,
      availableStorage:null,
      batteryPercent:null,
      charging:null,
      cpuCores:Number(navigator.hardwareConcurrency)||null,
      online:navigator.onLine,
      memoryEstimate:!!memoryGB
    };
  };
  const getSnapshot = () => readNative(window.NexusDevice,'getSnapshot') || browserSnapshot();
  const getNetwork = () => readNative(window.NexusNetwork,'getStatus') || {
    native:false,
    online:navigator.onLine,
    validated:null,
    metered:null,
    vpn:false,
    transports:[],
    connectionType:navigator.connection?.effectiveType || 'Not exposed'
  };
  const modal = (title, html, eyebrow) => {
    if (typeof window.modal === 'function') window.modal(title,html,eyebrow);
  };
  const metric = (label,value,detail,icon) => `
    <article class="nx19-metric">
      <span class="nx19-metric-icon" aria-hidden="true">${icon}</span>
      <div><small>${esc(label)}</small><b>${esc(value)}</b><em>${esc(detail)}</em></div>
    </article>`;
  const meter = (label,used,total) => {
    const pct=percent(used,total);
    return `<div class="nx19-meter"><div><span>${esc(label)}</span><b>${pct===null?'—':pct+'%'}</b></div>
      <div class="nx19-track"><i style="width:${pct===null?0:pct}%"></i></div>
      <small>${total===null?'Not exposed':`${bytes(used)} used · ${bytes(total)} total`}</small></div>`;
  };

  modules.digitalTwin = () => {
    modal('NEXUS DIGITAL TWIN', `
      <div class="nx19-shell" id="nx19Twin">
        <section class="nx19-hero">
          <div class="nx19-hero-copy">
            <span class="nx19-kicker"><i></i> DEVICE INTELLIGENCE / LIVE SNAPSHOT</span>
            <h2>Your device.<br><em>One clear picture.</em></h2>
            <p>Read-only hardware and system overview from Android. Unavailable values stay clearly marked.</p>
            <div class="nx19-hero-meta"><span id="nx19Source">Checking data source…</span><span id="nx19Updated">Not refreshed yet</span></div>
          </div>
          <div class="nx19-phone-stage" aria-label="Decorative digital device model">
            <div class="nx19-phone-glow"></div>
            <div class="nx19-phone">
              <div class="nx19-phone-camera"></div>
              <div class="nx19-phone-screen">
                <div class="nx19-screen-top"><span>REVOX CORE</span><i></i></div>
                <div class="nx19-screen-orb"><b>RX</b></div>
                <div class="nx19-screen-lines"><i></i><i></i><i></i></div>
                <small>DEVICE TWIN</small>
              </div>
            </div>
            <span class="nx19-orbit nx19-orbit-a"></span><span class="nx19-orbit nx19-orbit-b"></span>
          </div>
        </section>
        <div class="nx19-section-label"><span>HARDWARE OVERVIEW</span><small>LIVE WHEN AVAILABLE</small></div>
        <div class="nx19-metrics" id="nx19Metrics"></div>
        <div class="nx19-lower-grid">
          <section class="nx19-panel">
            <div class="nx19-panel-head"><div><small>RESOURCE INTELLIGENCE</small><h3>System resources</h3></div><span class="nx19-live-dot">READ ONLY</span></div>
            <div id="nx19Resources"></div>
          </section>
          <section class="nx19-panel">
            <div class="nx19-panel-head"><div><small>DEVICE IDENTITY</small><h3>System profile</h3></div><span class="nx19-profile-mark">RX</span></div>
            <div class="nx19-profile" id="nx19Profile"></div>
          </section>
        </div>
        <div class="nx19-footer-actions">
          <p id="nx19TwinStatus" role="status" aria-live="polite">Information is read locally. Nothing is uploaded.</p>
          <button class="nx19-primary" id="nx19TwinRefresh" type="button"><span>↻</span> Refresh snapshot</button>
        </div>
        <p class="nx19-note">Battery, RAM and storage values are system readings when running in the Android app. Browser/PWA mode provides fewer hardware details. This module does not change device settings.</p>
      </div>
    `,'REVOX STUDIOS · DEVICE INTELLIGENCE');
    const root=document.getElementById('nx19Twin');
    if(!root)return;
    const draw=()=>{
      const d=getSnapshot();
      const battery=d.batteryPercent==null?'Not exposed':`${d.batteryPercent}%`;
      const batteryDetail=d.charging===true?'Charging':d.charging===false?'Not charging':'Status unavailable';
      const ramUsed=d.totalRam!=null&&d.availableRam!=null?Math.max(0,d.totalRam-d.availableRam):null;
      const storageUsed=d.totalStorage!=null&&d.availableStorage!=null?Math.max(0,d.totalStorage-d.availableStorage):null;
      const items=[
        metric('BATTERY',battery,batteryDetail,'ϟ'),
        metric('MEMORY',d.totalRam?bytes(d.totalRam):'Not exposed',d.availableRam!=null?`${bytes(d.availableRam)} available`:'Available RAM unavailable','▤'),
        metric('STORAGE',d.totalStorage?bytes(d.totalStorage):'Not exposed',d.availableStorage!=null?`${bytes(d.availableStorage)} free`:'Free space unavailable','▦'),
        metric('PROCESSORS',d.cpuCores?`${d.cpuCores} cores`:'Not exposed','Logical processor count','⌘')
      ];
      root.querySelector('#nx19Metrics').innerHTML=items.join('');
      root.querySelector('#nx19Resources').innerHTML=
        meter('Memory usage',ramUsed,d.totalRam)+meter('Storage usage',storageUsed,d.totalStorage)+
        `<div class="nx19-resource-foot"><span>Battery state</span><b>${esc(batteryDetail)}</b></div>`;
      const rows=[
        ['Manufacturer',d.manufacturer||'Not exposed'],
        ['Device model',d.model||'Not exposed'],
        ['Android version',d.androidVersion||'Not exposed'],
        ['Android SDK',d.sdkInt==null?'Not exposed':String(d.sdkInt)],
        ['Connectivity',d.online===true?'Online':d.online===false?'Offline':'Unknown']
      ];
      root.querySelector('#nx19Profile').innerHTML=rows.map(([k,v])=>`<div><span>${esc(k)}</span><b>${esc(v)}</b></div>`).join('');
      root.querySelector('#nx19Source').textContent=d.native?'ANDROID NATIVE BRIDGE':'LIMITED BROWSER DATA';
      root.querySelector('#nx19Updated').textContent=`Updated ${new Date().toLocaleTimeString()}`;
      root.querySelector('#nx19TwinStatus').textContent=d.native
        ?'Native Android snapshot received. Data stays on this device.'
        :'Browser mode detected. Some hardware details are restricted by the browser.';
    };
    root.querySelector('#nx19TwinRefresh').addEventListener('click',draw);
    draw();
  };

  modules.nexusWorld = () => {
    modal('NEXUS WORLD', `
      <div class="nx19-shell" id="nx19World">
        <section class="nx19-world-hero">
          <span class="nx19-kicker"><i></i> NETWORK TOPOLOGY / OBSERVABILITY</span>
          <h2>See your connection<br><em>as a living system.</em></h2>
          <p>A real-time view of this device's active network state. No device discovery, packet capture or network scanning.</p>
          <div class="nx19-world-status"><b id="nx19WorldState">CHECKING CONNECTION</b><span id="nx19WorldSource">Read-only status</span></div>
        </section>
        <section class="nx19-world-map-panel">
          <div class="nx19-panel-head"><div><small>CONNECTION MAP</small><h3>Network topology</h3></div><span class="nx19-live-dot">LOCAL VIEW</span></div>
          <div class="nx19-topology" id="nx19Topology">
            <div class="nx19-topology-line"></div>
            <button class="nx19-node active" data-world-node="device" type="button"><i>▣</i><b>YOUR DEVICE</b><small>Android / REVOX STUDIOS</small></button>
            <button class="nx19-node" data-world-node="network" type="button"><i>⌁</i><b>ACTIVE NETWORK</b><small id="nx19NetworkLabel">Reading…</small></button>
            <button class="nx19-node" data-world-node="internet" type="button"><i>◎</i><b>INTERNET</b><small id="nx19InternetLabel">Checking…</small></button>
            <button class="nx19-node nx19-vpn-node" data-world-node="vpn" type="button" hidden><i>◇</i><b>VPN LAYER</b><small>Transport detected</small></button>
          </div>
          <div class="nx19-node-detail" id="nx19NodeDetail" aria-live="polite"><b>YOUR DEVICE</b><p>This is the device running REVOX STUDIOS.</p></div>
        </section>
        <div class="nx19-world-metrics" id="nx19WorldMetrics"></div>
        <div class="nx19-footer-actions">
          <p id="nx19WorldStatus" role="status" aria-live="polite">Network status is read locally.</p>
          <button class="nx19-primary" id="nx19WorldRefresh" type="button"><span>↻</span> Refresh network</button>
        </div>
        <p class="nx19-note">NEXUS WORLD displays only connection information exposed by Android or the browser. It does not identify nearby devices, inspect traffic, reveal Wi-Fi passwords or prove that a network is safe.</p>
      </div>
    `,'REVOX STUDIOS · NETWORK INTELLIGENCE');
    const root=document.getElementById('nx19World');
    if(!root)return;
    let state=getNetwork();
    const details={
      device:['YOUR DEVICE','The phone or browser currently running REVOX STUDIOS.'],
      network:['ACTIVE NETWORK','The active transport reported by Android. Network names and nearby devices are not collected.'],
      internet:['INTERNET REACHABILITY','Android validated capability indicates whether the system currently considers internet access validated.'],
      vpn:['VPN TRANSPORT','Android reports a VPN transport on the active connection. This is informational, not a security verdict.']
    };
    const showNode=id=>{
      const d=details[id]||details.device;
      const box=root.querySelector('#nx19NodeDetail');
      box.innerHTML=`<b>${esc(d[0])}</b><p>${esc(d[1])}</p>`;
      root.querySelectorAll('[data-world-node]').forEach(n=>n.classList.toggle('active',n.dataset.worldNode===id));
    };
    const draw=()=>{
      state=getNetwork();
      const transports=Array.isArray(state.transports)?state.transports:[];
      const type=transports.length?transports.filter(x=>x!=='VPN').join(' + '):'Not exposed';
      const online=state.online===true;
      root.querySelector('#nx19WorldState').textContent=online?'CONNECTION AVAILABLE':'NO INTERNET DETECTED';
      root.querySelector('#nx19WorldSource').textContent=state.native?'ANDROID CONNECTIVITY MANAGER':'BROWSER NETWORK STATUS';
      root.querySelector('#nx19NetworkLabel').textContent=type;
      root.querySelector('#nx19InternetLabel').textContent=state.validated===true?'Validated':state.validated===false?'Not validated':online?'Online':'Offline';
      root.querySelector('[data-world-node="internet"]').classList.toggle('is-offline',!online);
      root.querySelector('[data-world-node="vpn"]').hidden=state.vpn!==true;
      root.querySelector('#nx19WorldMetrics').innerHTML=[
        metric('TRANSPORT',type,'Active network type','⌁'),
        metric('INTERNET',online?'AVAILABLE':'UNAVAILABLE',state.validated===true?'Android validated':state.validated===false?'Not validated':'Validation unknown','◎'),
        metric('VPN',state.vpn===true?'DETECTED':'NOT DETECTED','Transport indicator only','◇'),
        metric('METERED',state.metered===true?'YES':state.metered===false?'NO':'UNKNOWN','Data usage classification','◫')
      ].join('');
      root.querySelector('#nx19WorldStatus').textContent=state.native
        ?'Android network state refreshed. No traffic inspection or device scan performed.'
        :'Browser mode exposes only basic online/offline status.';
      showNode('device');
    };
    root.querySelector('#nx19WorldRefresh').addEventListener('click',draw);
    root.querySelectorAll('[data-world-node]').forEach(node=>node.addEventListener('click',()=>showNode(node.dataset.worldNode)));
    draw();
  };

  const cards=[
    ['digitalTwin','NEXUS DIGITAL TWIN','Interactive device model with real Android battery, memory, storage and system readings.','DEVICE INTELLIGENCE','◈','digital-twin'],
    ['nexusWorld','NEXUS WORLD','Interactive network topology showing the active connection, internet validation and VPN transport.','NETWORK INTELLIGENCE','◎','world']
  ];
  const host=document.querySelector('#modules .modules');
  if(host){
    cards.forEach(([id,title,desc,tag,icon,art])=>{
      if(host.querySelector(`[data-module="${id}"]`))return;
      const card=document.createElement('article');
      card.className='module nx19-module';card.dataset.module=id;
      card.innerHTML=`<img class="module-art" src="module-art/${art}.svg" alt="" loading="lazy"><div><h3>${title}</h3><p>${desc}</p><small>${tag}</small></div><button class="arrow" type="button" aria-label="Open ${title}">↗</button>`;
      card.addEventListener('click',event=>{
        if(event.target.closest('button')&&!event.target.closest('.arrow'))return;
        modules[id]?.();
      });
      card.querySelector('.arrow')?.addEventListener('click',event=>{event.stopPropagation();modules[id]?.();});
      host.append(card);
    });
    const count=host.querySelectorAll('[data-module]').length;
    const chip=document.querySelector('#modules .chip');if(chip)chip.textContent=`${count} modules`;
    const stat=document.querySelector('.stats div:nth-child(2) b');if(stat)stat.textContent=`${count} modules`;
  }
})();
