/* REVOX STUDIOS V46 — Aurora Glass: SVG icon system, per-tool identity, drawer, micro-interactions. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};
const tools=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];
const info=id=>tools().find(t=>t[0]===id);
const lite=()=>document.documentElement.classList.contains('nx-lite');

/* ---------- icon set (24x24, stroke) ---------- */
const I={
dot:'<circle cx="12" cy="12" r="4"/>',
home:'<path d="M3 11.5 12 4l9 7.5"/><path d="M5.5 10v9.5h13V10"/><path d="M10 19.5v-5h4v5"/>',
grid:'<rect x="4" y="4" width="6.5" height="6.5" rx="1.6"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.6"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.6"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.6"/>',
layers:'<path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="m3 13 9 5 9-5"/>',
activity:'<path d="M3 12h4l2.5-7 5 14 2.5-7h4"/>',
gear:'<circle cx="12" cy="12" r="3.2"/><path d="M12 3v2.4M12 18.6V21M3 12h2.4M18.6 12H21M5.6 5.6l1.7 1.7M16.7 16.7l1.7 1.7M5.6 18.4l1.7-1.7M16.7 7.3l1.7-1.7"/>',
note:'<path d="M6 3.5h8l4 4V20.5H6z"/><path d="M14 3.5v4h4"/><path d="M9 12h6M9 15.5h6"/>',
check:'<path d="m4 7 1.8 1.8L9 5.5"/><path d="m4 15 1.8 1.8L9 13.5"/><path d="M12.5 7H20M12.5 15H20"/>',
repeat:'<path d="M5 9a6 6 0 0 1 10-3.5L18 8"/><path d="M18 4v4h-4"/><path d="M19 15a6 6 0 0 1-10 3.5L6 16"/><path d="M6 20v-4h4"/>',
timer:'<circle cx="12" cy="13.5" r="7"/><path d="M12 10v3.8l2.4 1.4M9.5 3h5"/>',
target:'<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="4"/><circle cx="12" cy="12" r=".9"/>',
spark:'<path d="M12 3.5c.5 4.3 2.7 6.5 7 7-4.3.5-6.5 2.7-7 7-.5-4.3-2.7-6.5-7-7 4.3-.5 6.5-2.7 7-7Z"/><path d="M19 3v3M17.5 4.5h3"/>',
chart:'<path d="M5 20v-7M11 20V5M17 20v-10"/><path d="M3 20.5h18"/>',
key:'<circle cx="8" cy="15" r="4"/><path d="m11 12 8-8M16 7l3 3M14 9l2 2"/>',
hash:'<path d="M9 4 7 20M17 4l-2 16M4.5 9h16M3.5 15h16"/>',
calc:'<rect x="5" y="3" width="14" height="18" rx="2.5"/><path d="M8.5 7.5h7M9 12h.01M12 12h.01M15 12h.01M9 16h.01M12 16h.01M15 16h.01"/>',
text:'<path d="M5 6V4.5h14V6M12 4.5V20M9 20h6"/>',
coins:'<ellipse cx="12" cy="7" rx="7" ry="3"/><path d="M5 7v5c0 1.7 3.1 3 7 3s7-1.3 7-3V7M5 12v5c0 1.7 3.1 3 7 3s7-1.3 7-3v-5"/>',
stopwatch:'<circle cx="12" cy="13.5" r="7"/><path d="M12 13.5 15 10M9.5 3h5M12 3v3.5"/>',
calendar:'<rect x="4" y="5" width="16" height="15" rx="2.5"/><path d="M4 10h16M8.5 3v4M15.5 3v4"/>',
moon:'<path d="M20 14.5A8.5 8.5 0 1 1 9.5 4a6.8 6.8 0 0 0 10.5 10.5Z"/>',
dice:'<rect x="4" y="4" width="16" height="16" rx="3.5"/><path d="M8.5 8.5h.01M15.5 8.5h.01M12 12h.01M8.5 15.5h.01M15.5 15.5h.01"/>',
phone:'<rect x="7" y="2.8" width="10" height="18.4" rx="2.5"/><path d="M11 18h2"/>',
code:'<path d="m8.5 7-5 5 5 5M15.5 7l5 5-5 5M13.5 5l-3 14"/>',
braces:'<path d="M9 4C6.5 4 6.5 6 6.5 8s0 3-2 4c2 1 2 2 2 4s0 4 2.5 4M15 4c2.5 0 2.5 2 2.5 4s0 3 2 4c-2 1-2 2-2 4s0 4-2.5 4"/>',
terminal:'<rect x="3" y="4.5" width="18" height="15" rx="3"/><path d="m7.5 10 3 2.5-3 2.5M13 15.5h3.5"/>',
scan:'<path d="M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2"/><path d="M4 12h16"/>',
wand:'<path d="m4 20 11-11"/><path d="m13.5 4.5 1.2 2.3 2.3 1.2-2.3 1.2-1.2 2.3-1.2-2.3L10 8l2.3-1.2 1.2-2.3Z"/>',
box:'<path d="m12 3 8 4.2v9.6L12 21l-8-4.2V7.2L12 3Z"/><path d="m4.2 7.4 7.8 4.3 7.8-4.3M12 11.7V21"/>',
rocket:'<path d="M5 15c-1.2 1.2-1.5 3.5-1.5 5 1.5 0 3.8-.3 5-1.5M14 4c3-.5 5.5-.2 6 .4.6.5.9 3 .4 6l-6 6-5-5 6-6.4Z"/><circle cx="15.5" cy="8.5" r="1.3"/>',
puzzle:'<path d="M10 4.5a2 2 0 0 1 4 0V6h3.5V9.5H19a2 2 0 0 1 0 4h-1.5V17H14v1.5a2 2 0 0 1-4 0V17H6.5v-3.5H5a2 2 0 0 1 0-4h1.5V6H10V4.5Z"/>',
shield:'<path d="M12 3 4.5 6v5.5c0 4.4 3.1 8 7.5 9.5 4.4-1.5 7.5-5.1 7.5-9.5V6L12 3Z"/><path d="m9 12 2.2 2.2L15.5 10"/>',
wifi:'<path d="M3 9.5a14 14 0 0 1 18 0M6 13a9.5 9.5 0 0 1 12 0M9 16.3a5 5 0 0 1 6 0"/><circle cx="12" cy="19.4" r="1"/>',
eye:'<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z"/><circle cx="12" cy="12" r="2.8"/>',
cpu:'<rect x="6.5" y="6.5" width="11" height="11" rx="2"/><rect x="9.5" y="9.5" width="5" height="5" rx="1"/><path d="M9.5 3v3.5M14.5 3v3.5M9.5 17.5V21M14.5 17.5V21M3 9.5h3.5M3 14.5h3.5M17.5 9.5H21M17.5 14.5H21"/>',
cube:'<path d="m12 3 8 4.2v9.6L12 21l-8-4.2V7.2L12 3Z"/><path d="M12 12v9M4 7.2 12 12l8-4.8"/>',
globe:'<circle cx="12" cy="12" r="8.5"/><path d="M3.5 12h17M12 3.5c2.6 2.5 3.8 5.4 3.8 8.5s-1.2 6-3.8 8.5c-2.6-2.5-3.8-5.4-3.8-8.5S9.4 6 12 3.5Z"/>',
user:'<circle cx="12" cy="8.5" r="3.5"/><path d="M5 20c.6-3.8 3.4-6 7-6s6.4 2.2 7 6"/>',
folder:'<path d="M3.5 7.5a2 2 0 0 1 2-2h4l2 2.5h7a2 2 0 0 1 2 2v7.5a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2V7.5Z"/>',
gamepad:'<path d="M7.5 8h9a4.5 4.5 0 0 1 4.4 5.4l-.8 3.6a2.4 2.4 0 0 1-4 1.2L14 16h-4l-2.1 2.2a2.4 2.4 0 0 1-4-1.2l-.8-3.6A4.5 4.5 0 0 1 7.5 8Z"/><path d="M8 11v3M6.5 12.5h3M15.5 11.5h.01M17.5 13.5h.01"/>',
joystick:'<circle cx="12" cy="7" r="3"/><path d="M12 10v6M7 20h10M8 16h8"/>',
book:'<path d="M5 4.5h10.5A2.5 2.5 0 0 1 18 7v13H7.5A2.5 2.5 0 0 1 5 17.5v-13Z"/><path d="M5 17.5A2.5 2.5 0 0 1 7.5 15H18"/>',
vault:'<rect x="5" y="10.5" width="14" height="10" rx="2.5"/><path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5M12 14.5v2.5"/>',
palette:'<path d="M12 3.5a8.5 8.5 0 1 0 0 17c1.4 0 2-.9 2-1.8 0-1.4-1.2-1.6-1.2-2.8 0-.9.8-1.4 1.7-1.4H17a3.5 3.5 0 0 0 3.5-3.5C20.5 6.7 16.7 3.5 12 3.5Z"/><path d="M8 11h.01M11 7.8h.01M15 8.8h.01"/>',
sliders:'<path d="M4 7h9M17 7h3M4 17h3M11 17h9M15 4.5v5M9 14.5v5"/>',
badge:'<path d="M12 3.5 14.3 8l5 .7-3.6 3.5.9 5-4.6-2.4-4.6 2.4.9-5L4.7 8.7l5-.7L12 3.5Z"/>',
save:'<path d="M12 4v11M7.5 10.5 12 15l4.5-4.5"/><path d="M4.5 19.5h15"/>',
trophy:'<path d="M8 4.5h8v5a4 4 0 0 1-8 0v-5Z"/><path d="M8 6.5H5v1.5a3 3 0 0 0 3 3M16 6.5h3V8a3 3 0 0 1-3 3M12 13.5V17M8.5 20h7M10 17h4"/>',
bolt:'<path d="M13 3 5 13.5h6L10 21l8-10.5h-6L13 3Z"/>',
briefcase:'<rect x="3.5" y="7.5" width="17" height="12" rx="2.5"/><path d="M9 7.5V6a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2v1.5M3.5 12.5h17"/>',
menu:'<path d="M4 7h16M4 12h16M4 17h10"/>',
close:'<path d="m6 6 12 12M18 6 6 18"/>',
play:'<path d="M8 5.5v13l11-6.5-11-6.5Z"/>',
inbox:'<path d="M3.5 13.5 6 5.5h12l2.5 8"/><path d="M3.5 13.5V18a1.5 1.5 0 0 0 1.5 1.5h14a1.5 1.5 0 0 0 1.5-1.5v-4.5h-5.5a3 3 0 0 1-6 0H3.5Z"/>',
info:'<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5M12 8h.01"/>',
back:'<path d="M9 5l7 7-7 7"/>',
search:'<circle cx="11" cy="11" r="6.5"/><path d="m20 20-4.2-4.2"/>'
};
const MAP={assistant:'spark',notes:'note',tasks:'check',focus:'timer',missions:'target',dailypulse:'activity',stats:'chart',passgen:'key',cryptobox:'hash',calc:'calc',textkit:'text',stopwatch:'stopwatch',phoneBuild:'phone',codeWorkbench:'code',code:'braces',developerLab:'bolt',devworkbench:'layers',projectManager:'folder',projectScanner:'scan',autoFixer:'wand',appBuilder:'box',releaseCenter:'rocket',apk:'box',terminal:'terminal',addons:'puzzle',pluginStore:'puzzle',cyber:'shield',shizuku:'bolt',networkGuard:'wifi',jailbreak:'vault',privacy:'eye',diagnostics:'activity',runtime:'cpu',deviceToolkit:'phone',digitalTwin:'cube',nexusWorld:'globe',userIntelligence:'user',files:'folder',filesAccess:'folder',games:'gamepad',arcade:'joystick',academy:'book',vault:'vault',commandCenter:'cube',appearance:'palette',personalize:'sliders',qualityCenter:'badge',backup:'save',profile:'trophy'};
const SPACE_ICON={create:'palette',code:'code',security:'shield',ai:'spark',studio3d:'cube'};
const svg=(n)=>'<svg class="rx-i" viewBox="0 0 24 24" aria-hidden="true">'+(I[n]||I.dot)+'</svg>';
window.RX_ICON=(id)=>svg(MAP[id]||id);

/* ---------- per-tool accent: section colour + a personal shift ---------- */
const CAT={prod:'#ffb86b',dev:'#76e8ff',sec:'#4dffb8',files:'#a99bff',play:'#ff7fb0',look:'#ffd36e',util:'#7cc4ff'};
function toHsl(h){const r=parseInt(h.slice(1,3),16)/255,g=parseInt(h.slice(3,5),16)/255,b=parseInt(h.slice(5,7),16)/255,M=Math.max(r,g,b),m=Math.min(r,g,b);let H=0,S=0,L=(M+m)/2;if(M!==m){const d=M-m;S=L>.5?d/(2-M-m):d/(M+m);H=M===r?(g-b)/d+(g<b?6:0):M===g?(b-r)/d+2:(r-g)/d+4;H*=60}return[H,S*100,L*100]}
const cache={};
function accent(id){
  if(cache[id])return cache[id];
  const t=info(id),base=CAT[t?t[2]:'util']||'#76e8ff',idx=Math.max(0,tools().findIndex(x=>x[0]===id));
  const [h,s,l]=toHsl(base),hh=(h+((idx%5)-2)*14+360)%360;
  return cache[id]='hsl('+hh.toFixed(0)+' '+Math.min(100,s+4).toFixed(0)+'% '+Math.min(72,Math.max(58,l)).toFixed(0)+'%)';
}
window.RX_ACCENT=accent;

/* ---------- apply icons + accents to freshly rendered UI ---------- */
const SEL='.nx37-related,.nx32-card,.nx32-mini,.rx-tile,.nx33-banner,.nx27-badge,.nx31-nav,.rx-sp-chip,.rx-sp-panel,.rx-empty-c';
function iconize(root){
  $$('.nx32-card[data-id],.nx32-mini[data-id],.rx-tile[data-open]',root).forEach(c=>{
    if(c.dataset.rx)return;const id=c.dataset.id||c.dataset.open;c.dataset.rx='1';
    const a=accent(id);c.style.setProperty('--c',a);c.style.setProperty('--tc',a);
    const i=c.querySelector('.nx32-ico')||c.querySelector('i');if(i)i.innerHTML=svg(MAP[id]);
  });
  $$('.nx37-related button[data-id]',root).forEach(c=>{if(c.dataset.rx)return;c.dataset.rx='1';const id=c.dataset.id,a=accent(id);c.style.setProperty('--c',a);const i=c.querySelector('i');if(i)i.innerHTML=svg(MAP[id])});
  const m=$('#modal');
  if(m&&m.dataset.tool){
    const id=m.dataset.tool;m.style.setProperty('--tc',accent(id));
    const b=$('.nx33-b-ico',m);if(b&&!b.querySelector('svg'))b.innerHTML=svg(MAP[id]);
    const g=$('.nx27-badge',m);if(g&&!g.querySelector('svg'))g.innerHTML=svg(MAP[id]);
  }
  $$('.nx31-nav button[data-nx32-page]',root).forEach(b=>{
    const ic=b.querySelector('.nx31-nav-icon');if(ic&&!ic.dataset.rx){ic.dataset.rx='1';ic.innerHTML=svg({overview:'home',modules:'grid',workspace:'layers',activity:'activity',settings:'gear'}[b.dataset.nx32Page])}
  });
  $$('.rx-sp-chip[data-sp]',root).forEach(b=>{const i=b.querySelector('i');if(i&&!i.dataset.rx){i.dataset.rx='1';i.innerHTML=svg(SPACE_ICON[b.dataset.sp])}});
  const sb=$('.rx-sp-big',root);
  if(sb){const cur=localStorage.getItem('rx_space')||'create';sb.innerHTML=svg(SPACE_ICON[cur]||'briefcase')}
  $$('.nx17-search span,.nx32-search span',root).forEach(s=>{if(!s.dataset.rx){s.dataset.rx='1';s.innerHTML=svg('search')}});
  const fb=$('#rxFab span');if(fb&&!fb.dataset.rx){fb.dataset.rx='1';fb.innerHTML=svg('spark')}
  const hb=$('.rx-homebar>span');if(hb&&!hb.dataset.rx){hb.dataset.rx='1';hb.innerHTML=svg('spark')}
  markEmpty(root);
}
function markEmpty(root){
  $$('#modalBody .hint,.nx17-view .hint,.rx-t-empty,.nx33-empty',root.nodeType===1?root:document).forEach(e=>{
    if(e.dataset.rxe)return;e.dataset.rxe='1';
    const t=(e.textContent||'').trim();
    if(t.length<110&&/^(لا |لم |ابدأ بإضافة|افتح أي أداة|اضغط على النجمة|Waiting|بانتظار)|فارغة|فارغ\.?$|لا توجد|لا يوجد/.test(t)&&!e.querySelector('button,input'))e.classList.add('rx-empty-c');
  });
}
let q=new Set(),sched=false;
function flush(){sched=false;const items=Array.from(q);q.clear();items.forEach(n=>{if(n.isConnected)iconize(n)})}
new MutationObserver(ms=>{
  for(const m of ms){m.addedNodes.forEach(n=>{if(n.nodeType===1&&(n.matches(SEL)||n.querySelector(SEL)||n.id==='modalBody'||n.classList.contains('modal'))){q.add(n)}})}
  if(q.size&&!sched){sched=true;requestAnimationFrame(flush)}
}).observe(document.body,{childList:true,subtree:true});

/* modal identity + progress bar */
let barT=0;
function bar(){const b=$('#rxBar');if(!b)return;b.classList.remove('run');void b.offsetWidth;b.classList.add('run');clearTimeout(barT);barT=setTimeout(()=>b.classList.remove('run'),900)}
function watchModal(){
  const m=$('#modal');if(!m||m.__rx)return;m.__rx=1;
  new MutationObserver(()=>{if(m.dataset.tool){m.style.setProperty('--tc',accent(m.dataset.tool));iconize(document.body);setTimeout(()=>iconize(document.body),160);setTimeout(()=>iconize(document.body),500)}if(m.classList.contains('show'))bar()}).observe(m,{attributes:true,attributeFilter:['class','data-tool']});
}
window.addEventListener('hashchange',bar);

/* ---------- micro-interactions: press ripple, pointer spotlight, soft tilt ---------- */
const RIP='.nx32-card,.rx-tile,.rx-sp-chip,.action,.primary,.nx17-primary,.nx17-secondary,.bottomnav button,.rx-drawer-link,.nx33-secret-card,.rx-homebar,.nx32-mini';
document.addEventListener('pointerdown',e=>{
  if(lite())return;const t=e.target.closest&&e.target.closest(RIP);if(!t)return;
  const r=t.getBoundingClientRect(),s=document.createElement('span');s.className='rx-rip';
  const d=Math.max(r.width,r.height)*1.6;s.style.cssText='width:'+d+'px;height:'+d+'px;left:'+(e.clientX-r.left-d/2)+'px;top:'+(e.clientY-r.top-d/2)+'px';
  t.classList.add('rx-rel');t.appendChild(s);s.addEventListener('animationend',()=>s.remove());setTimeout(()=>s.remove(),900);
},{passive:true});
if(matchMedia('(hover:hover)').matches){
  let raf=0;
  document.addEventListener('pointermove',e=>{
    if(lite()||raf)return;const c=e.target.closest&&e.target.closest('.nx32-card,.rx-tile');if(!c)return;
    raf=requestAnimationFrame(()=>{raf=0;const r=c.getBoundingClientRect(),x=(e.clientX-r.left)/r.width,y=(e.clientY-r.top)/r.height;
      c.style.setProperty('--mx',(x*100).toFixed(1)+'%');c.style.setProperty('--my',(y*100).toFixed(1)+'%');
      if(c.classList.contains('nx32-card')){c.style.setProperty('--rx',((x-.5)*6).toFixed(2)+'deg');c.style.setProperty('--ry',((.5-y)*6).toFixed(2)+'deg')}});
  },{passive:true});
  document.addEventListener('pointerout',e=>{const c=e.target.closest&&e.target.closest('.nx32-card');if(c){c.style.removeProperty('--rx');c.style.removeProperty('--ry')}},{passive:true});
}

/* hide the floating assistant button while scrolling down so it never covers content */
let lastY=window.scrollY,fabT=0;
window.addEventListener('scroll',()=>{
  const y=window.scrollY,f=$('#rxFab');if(!f)return;
  if(y>lastY+8&&y>120)f.classList.add('rx-away');else if(y<lastY-8)f.classList.remove('rx-away');
  lastY=y;
},{passive:true});

/* ---------- side drawer (menu) ---------- */
let drawer,pushed=false;
const PAGELIST=[['overview','home','الرئيسية'],['modules','grid','استوديو الأدوات'],['workspace','layers','مساحة العمل'],['projects','folder','مركز المشاريع'],['build','rocket','البناء والنشر'],['activity','activity','سجل النشاط'],['extensions','puzzle','الإضافات والبيانات']];
function buildDrawer(){
  if($('#rxDrawer'))return;
  const spaces=(window.RX_SPACES&&window.RX_SPACES.list)||[];
  drawer=document.createElement('aside');drawer.id='rxDrawer';drawer.hidden=true;drawer.setAttribute('role','dialog');drawer.setAttribute('aria-label','القائمة');
  drawer.innerHTML='<div class="rx-dr-back"></div><nav class="rx-dr-panel"><div class="rx-dr-head"><span class="rx-dr-logo">R<i>X</i></span><div><b>REVOX STUDIOS</b><small id="rxDrSub">مساحتك الذكية للأدوات</small></div><button type="button" class="rx-dr-x" aria-label="إغلاق">'+svg('close')+'</button></div>'+
   '<div class="rx-dr-sec"><small>الصفحات</small>'+PAGELIST.map(p=>'<button type="button" class="rx-drawer-link" data-go="'+p[0]+'"><span>'+svg(p[1])+'</span>'+p[2]+'</button>').join('')+'</div>'+
   (spaces.length?'<div class="rx-dr-sec"><small>المساحات</small><div class="rx-dr-spaces">'+spaces.map(s=>'<button type="button" class="rx-drawer-link sm" data-space="'+s.id+'" style="--c:'+s.a+'"><span>'+svg(SPACE_ICON[s.id])+'</span>'+s.name+'</button>').join('')+'</div></div>':'')+
   '<div class="rx-dr-sec"><small>اختصارات</small>'+
   '<button type="button" class="rx-drawer-link" data-tool="assistant"><span>'+svg('spark')+'</span>المساعد المحلي</button>'+
   '<button type="button" class="rx-drawer-link" data-tool="profile"><span>'+svg('trophy')+'</span>ملفي ومستواي</button>'+
   '<button type="button" class="rx-drawer-link" data-tool="backup"><span>'+svg('save')+'</span>النسخ الاحتياطي</button>'+
   '<button type="button" class="rx-drawer-link" data-act="settings"><span>'+svg('gear')+'</span>الإعدادات</button>'+
   '<button type="button" class="rx-drawer-link" data-act="intro"><span>'+svg('play')+'</span>مشاهدة المقدمة</button></div>'+
   '<div class="rx-dr-foot">يعمل دون اتصال · بياناتك على جهازك فقط</div></nav>';
  document.body.appendChild(drawer);
  drawer.addEventListener('click',e=>{
    if(e.target.closest('.rx-dr-back,.rx-dr-x')){closeDrawer();return}
    const b=e.target.closest('button[data-go],button[data-space],button[data-tool],button[data-act]');if(!b)return;
    const run=()=>{
      if(b.dataset.go){const x=$('#nx17Shell [data-page="'+b.dataset.go+'"]');x&&x.click();window.scrollTo(0,0)}
      else if(b.dataset.space){window.RX_SPACES&&window.RX_SPACES.select(b.dataset.space);const x=$('#nx17Shell [data-page="overview"]');x&&x.click();window.scrollTo(0,0)}
      else if(b.dataset.tool){const id=b.dataset.tool;try{modules[id]()}catch(err){}}
      else if(b.dataset.act==='settings'){const s=$('#nx17Settings');s&&s.click()}
      else if(b.dataset.act==='intro'&&window.RX_INTRO)window.RX_INTRO.replay();
    };
    closeDrawer(run);
  });
  window.addEventListener('popstate',()=>{if(drawer&&!drawer.hidden){pushed=false;closeDrawer(null,true)}});
}
function openDrawer(){
  buildDrawer();if(!pushed){try{history.pushState({rxdrawer:1},'');pushed=true}catch(e){}}
  const sp=window.RX_SPACES,cur=localStorage.getItem('rx_space');const sub=$('#rxDrSub');
  if(sub&&sp){const s=sp.list.find(x=>x.id===cur);if(s)sub.textContent='مساحة '+s.name}
  drawer.hidden=false;requestAnimationFrame(()=>drawer.classList.add('on'));buzz(10);
}
function closeDrawer(after,fromPop){
  if(!drawer||drawer.hidden){after&&after();return}
  drawer.classList.remove('on');
  const done=()=>{drawer.hidden=true;after&&after()};
  setTimeout(done,lite()?0:200);
  if(pushed){pushed=false;if(fromPop!==true){try{history.back()}catch(e){}}}
}
function addMenuButton(){
  const tb=$('.nx17-topbar');if(!tb||$('#rxMenu'))return;
  const b=document.createElement('button');b.type='button';b.id='rxMenu';b.className='rx-menu';b.setAttribute('aria-label','فتح القائمة');b.innerHTML=svg('menu');
  b.addEventListener('click',openDrawer);tb.insertBefore(b,tb.firstChild);
}

/* ---------- boot ---------- */
function boot(){
  if(!$('#nx17Shell'))return;
  if(!$('#rxBar')){const b=document.createElement('div');b.id='rxBar';document.body.appendChild(b)}
  addMenuButton();watchModal();iconize(document.body);
  setTimeout(()=>{iconize(document.body);watchModal()},1500);setTimeout(()=>{iconize(document.body)},4000);
  window.RX_AURORA={openDrawer,closeDrawer,iconize};
}
if(document.readyState==='complete')setTimeout(boot,2700);else window.addEventListener('load',()=>setTimeout(boot,2700));
})();
