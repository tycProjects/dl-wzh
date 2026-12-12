/* REVOX STUDIOS V27 — full-screen tool screens: per-tool header, history/back-button support, scroll reset. */
(()=>{
  'use strict';
  const $=(s,r=document)=>r.querySelector(s);
  const modalEl=$('#modal'),box=modalEl&&$('.modal',modalEl),head=box&&$('.modal-head',box);
  if(!modalEl||!box||!head)return;
  const ACC=['#ff9d5c','#5eead4','#a78bfa','#ff7eb6','#ffd479','#7cc4ff','#6ee7b7','#f59e7b'];
  const ICON={settings:'⚙',appearance:'🎨',filesAccess:'🗂',filesAccess:'🗂',notes:'✎',tasks:'☑',stats:'◷',vault:'✦',games:'◈',files:'▤',code:'⌘',terminal:'›_',academy:'✧',apk:'▣',focus:'◎',habits:'↻',privacy:'🛡',networkGuard:'⌁',commandCenter:'◆',codeWorkbench:'⌘',devworkbench:'⌘',projectManager:'▤',releaseCenter:'⇪',missions:'★',arcade:'▶',cyber:'⚑',diagnostics:'✚',addons:'＋',pluginStore:'⊞',personalize:'◐',developerLab:'⚗',dailypulse:'♥',digitalTwin:'▦',nexusWorld:'◍',appBuilder:'⚒',projectScanner:'⌕',userIntelligence:'◉',autoFixer:'✔',deviceToolkit:'▥',runtime:'⏱',shizuku:'⛭',jailbreak:'⛓'};
  const hash=s=>{let h=0;for(const c of String(s))h=(h*31+c.charCodeAt(0))>>>0;return h};
  let current=null,pushed=false;
  // identify which tool is opening
  const wrapModules=()=>{
    if(typeof modules!=='object')return;
    Object.keys(modules).forEach(k=>{const f=modules[k];if(typeof f!=='function'||f.__nx27)return;
      const w=function(){current=k;return f.apply(this,arguments)};w.__nx27=true;modules[k]=w});
  };
  wrapModules();setTimeout(wrapModules,500);setTimeout(wrapModules,2000);
  // header: back button + icon badge
  const back=document.createElement('button');back.type='button';back.className='nx27-back';back.setAttribute('aria-label','رجوع');back.textContent='→';
  const badge=document.createElement('span');badge.className='nx27-badge';badge.setAttribute('aria-hidden','true');
  head.insertBefore(badge,head.firstChild);head.insertBefore(back,head.firstChild);
  const closeBtn=$('#closeModal');
  const doClose=()=>{ // prefer history so Android back and the button stay in sync
    if(pushed){history.back()}else if(closeBtn){closeBtn.click()}else modalEl.classList.remove('show');
  };
  back.onclick=doClose;
  const dress=()=>{
    const id=current||'tool';const acc=ACC[hash(id)%ACC.length];
    box.style.setProperty('--nx-accent',acc);
    const t=($('#modalTitle')||{}).textContent||'';
    badge.textContent=ICON[id]||(t.trim()[0]||'◆');
  };
  const onOpen=()=>{
    dress();box.scrollTop=0;document.body.classList.add('nx27-open');
    if(!pushed){try{history.pushState({nx27:1},'');pushed=true}catch(_){}}
  };
  const onClosed=()=>{document.body.classList.remove('nx27-open');current=null};
  let was=modalEl.classList.contains('show');
  new MutationObserver(()=>{const now=modalEl.classList.contains('show');
    if(now&&!was)onOpen();else if(!now&&was){onClosed();if(pushed){pushed=false;try{history.back()}catch(_){}}}
    was=now}).observe(modalEl,{attributes:true,attributeFilter:['class']});
  // content replaced while open (module switches) → refresh header identity and scroll to top
  new MutationObserver(()=>{if(modalEl.classList.contains('show')){dress();box.scrollTop=0}}).observe($('#modalTitle'),{childList:true,characterData:true,subtree:true});
  window.addEventListener('popstate',()=>{ // system back / swipe-back
    if(modalEl.classList.contains('show')){pushed=false;if(closeBtn)closeBtn.click();else modalEl.classList.remove('show')}
  });
  // tapping outside no longer applies; Escape closes
  document.addEventListener('keydown',e=>{if(e.key==='Escape'&&modalEl.classList.contains('show'))doClose()});
  window.NEXUS_FULLSCREEN={version:'27.0'};
})();
