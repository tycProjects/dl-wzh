/* REVOX STUDIOS V12.1 compatible module. */
/* Included in REVOX STUDIOS V12.0 release bundle. */
/* REVOX STUDIOS V11.3 — Shizuku status-only integration.
 * This module never executes shell commands or changes device settings.
 * Elevated actions are deliberately not exposed by this bridge.
 */
(function(){
  const $ = s => document.querySelector(s);
  function escText(v){return String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
  function status(){
    try {
      if(!window.NexusShizuku || typeof window.NexusShizuku.getStatus!=='function')
        return {native:false,installed:false,running:false,permission:false,privilege:'Unavailable'};
      return JSON.parse(window.NexusShizuku.getStatus());
    } catch(e){return {native:true,error:String(e),installed:false,running:false,permission:false,privilege:'Unknown'};}
  }
  modules.shizuku=function(){
    const draw=()=>{
      const st=status();
      const state=(v,yes,no)=>v?yes:no;
      modal('Shizuku Bridge — Status & Help', `
        <div class="toolbox">
          <h3>Connection status</h3>
          <div class="scanner-row"><span class="scanner-mark ${st.native?'ok':'warn'}">${st.native?'✓':'!'}</span><div><b>Android bridge</b><small>${st.native?'Native Android bridge detected':'Open the installed Android APK to use this integration'}</small></div><strong>${st.native?'Ready':'Web only'}</strong></div>
          <div class="scanner-row"><span class="scanner-mark ${st.installed?'ok':'warn'}">${st.installed?'✓':'!'}</span><div><b>Shizuku app</b><small>${st.installed?'Installed':'Not detected on this device'}</small></div><strong>${st.installed?'Found':'Missing'}</strong></div>
          <div class="scanner-row"><span class="scanner-mark ${st.running?'ok':'warn'}">${st.running?'✓':'!'}</span><div><b>Shizuku service</b><small>${st.running?'Service is responding':'Service is not running or unavailable'}</small></div><strong>${st.running?'Online':'Offline'}</strong></div>
          <div class="scanner-row"><span class="scanner-mark ${st.permission?'ok':'warn'}">${st.permission?'✓':'!'}</span><div><b>REVOX STUDIOS permission</b><small>${st.permission?'Permission has already been granted':'No permission granted to REVOX STUDIOS'}</small></div><strong>${st.permission?'Granted':'Not granted'}</strong></div>
          <div class="scanner-row"><span class="scanner-mark ${st.privilege==='ADB'||st.privilege==='Root'?'ok':'warn'}">◎</span><div><b>Service identity</b><small>Reported by Shizuku, if available</small></div><strong>${escText(st.privilege||'Unknown')}</strong></div>
        </div>
        <div class="toolbox"><h3>Actions</h3>
          <button class="action" id="nxShizukuRefresh">↻ Refresh status</button>
          <button class="action" id="nxShizukuOpen" ${st.installed?'':'disabled'}>Open Shizuku app</button>
          <button class="action" id="nxShizukuDownload">Official Shizuku information</button>
          <p class="hint">REVOX STUDIOS only reads connection and permission status. It does not run commands, change protected settings, request elevated permission, or grant itself access. Any permission decision stays inside Shizuku and must be made by the device owner.</p>
        </div>
        <div class="toolbox"><h3>Important limits</h3><p>Shizuku is not root. Its ADB-based permissions are limited and vary by Android version. On non-rooted devices, its service may need to be started again after a reboot. See the official developer guide for details.</p></div>
      `,'ANDROID INTEGRATION');
      const refresh=$('#nxShizukuRefresh'); if(refresh)refresh.onclick=draw;
      const open=$('#nxShizukuOpen'); if(open)open.onclick=()=>{try{const ok=window.NexusShizuku?.openManager?.();if(!ok)alert('Could not open Shizuku. Check that it is installed.');}catch(_){alert('Shizuku could not be opened.');}};
      const dl=$('#nxShizukuDownload'); if(dl)dl.onclick=()=>{try{window.NexusShizuku?.openOfficialDownload?.();}catch(_){alert('Open https://shizuku.rikka.app/ in your browser.');}};
    };
    draw();
  };
  const grid=$('.modules');
  if(grid && !grid.querySelector('[data-module="shizuku"]')){
    const card=document.createElement('article');card.className='module';card.dataset.module='shizuku';
    card.innerHTML='<div class="module-icon cyan">⌘</div><div><h3>Shizuku Bridge</h3><p>Check Shizuku installation, service status, and NEXUS permission state.</p><small>Android Integration</small></div><button class="arrow" type="button">←</button>';
    card.onclick=()=>modules.shizuku();grid.append(card);
  }
  const stat=document.querySelector('.stats div:nth-child(2) b');if(stat)stat.textContent=grid.querySelectorAll('[data-module]').length+' modules';
  const chip=document.querySelector('#modules .chip');if(chip)chip.textContent=grid.querySelectorAll('[data-module]').length+' modules';
})();
