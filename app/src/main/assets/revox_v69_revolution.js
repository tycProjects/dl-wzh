/* REVOX STUDIOS V69 — TOTAL REVOLUTION
 * Additive command surface, real shortcuts to existing modules, lightweight diagnostics.
 * Keeps legacy module handlers and storage keys untouched.
 */
(function(){
 'use strict';
 if(window.__REVOX_V69__) return; window.__REVOX_V69__=true;
 const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
 const esc=s=>String(s==null?'':s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 const labels={projectHub:['المشاريع','▤','violet'],designLab:['التصميم','✧','pink'],glbStudio:['استوديو 3D','◇','amber'],videoStudio:['الفيديو','▶','purple'],codeWorkbench:['البرمجة','⌘','cyan'],performanceCenter:['الأداء','⌬','green'],nativeCenter:['ذكاء الجهاز','⌬','green'],ai:['REVOX AI','✦','violet'],files:['الملفات','▧','cyan'],apk:['تحليل APK','⬡','amber'],games:['الألعاب','◈','pink'],diagnostics:['التشخيص','⌁','green'],cyberLab:['المختبر','⌘','cyan']};
 function notify(msg){let n=$('#rx69Toast');if(!n){n=document.createElement('div');n.id='rx69Toast';n.className='rx69-toast';n.setAttribute('role','status');document.body.appendChild(n)}n.textContent=msg;n.classList.add('show');clearTimeout(notify.t);notify.t=setTimeout(()=>n.classList.remove('show'),2300)}
 function moduleCards(){return $$('.module[data-module]').filter(c=>c.dataset.module&&!c.dataset.rx69Shortcut)}
 function launch(id){let card=$('.module[data-module="'+CSS.escape(id)+'"]');if(card){card.click();return true}if(window.modules&&typeof window.modules[id]==='function'){window.modules[id]();return true}notify('هذه الأداة غير متاحة في هذه النسخة');return false}
 function addSurface(){
  if($('#rx69Surface'))return;
  const hero=$('.hero'),mods=$('#modules');if(!hero||!mods)return;
  const section=document.createElement('section');section.id='rx69Surface';section.className='rx69-surface';
  section.innerHTML=`<div class="rx69-topline"><span><i></i> REVOX OS / WORKSPACE 69</span><span class="rx69-live">SYSTEM READY</span></div>
   <div class="rx69-heading"><div><small>YOUR CREATIVE OPERATING SPACE</small><h2>كل أدواتك.<br><em>بسرعة أكبر.</em></h2><p>مركز موحّد للمشاريع والذكاء الاصطناعي والتصميم والبرمجة والإبداع.</p></div><div class="rx69-reactor" aria-hidden="true"><div class="rx69-reactor-core">RX</div><i></i><b></b><span></span></div></div>
   <div class="rx69-command"><span>⌕</span><input id="rx69Search" type="search" autocomplete="off" placeholder="ابحث عن أداة أو مساحة عمل…" aria-label="ابحث عن أداة"><kbd>بحث مباشر</kbd></div>
   <div class="rx69-metrics" id="rx69Metrics"><div><small>وقت بدء الواجهة</small><b id="rx69Boot">—</b><em>قياس المتصفح</em></div><div><small>معمارية الجهاز</small><b id="rx69Cores">—</b><em>أنوية من المتصفح</em></div><div><small>ذاكرة المتصفح</small><b id="rx69Memory">—</b><em>عند توفر القياس</em></div><div><small>وضع الأداء</small><b id="rx69Mode">متوازن</b><em>يمكن تفعيل الوضع الخفيف</em></div></div>
   <div class="rx69-tools-head"><div><small>LAUNCHPAD / REAL MODULES</small><h3>انطلق إلى أدواتك</h3></div><button type="button" id="rx69AllTools">عرض كل الأدوات <b>←</b></button></div>
   <div class="rx69-launch-grid" id="rx69LaunchGrid"></div>
   <div class="rx69-foot"><span>V69 · TOTAL REVOLUTION</span><button type="button" id="rx69Lite"><span>◌</span> تفعيل الوضع الخفيف</button></div>`;
  hero.insertAdjacentElement('afterend',section);
  const grid=$('#rx69LaunchGrid');
  const preferred=['ai','projectHub','videoStudio','designLab','codeWorkbench','glbStudio','files','nativeCenter','performanceCenter','games','apk','diagnostics'];
  const all=moduleCards();const ordered=preferred.map(id=>all.find(c=>c.dataset.module===id)).filter(Boolean).concat(all.filter(c=>!preferred.includes(c.dataset.module)));
  ordered.slice(0,12).forEach(card=>{
   const id=card.dataset.module,meta=labels[id]||[card.querySelector('h3')?.textContent||id,'✦','blue'];
   const title=card.querySelector('h3')?.textContent||meta[0],desc=card.querySelector('p')?.textContent||'افتح الأداة';
   const b=document.createElement('button');b.type='button';b.className='rx69-launch '+meta[2];b.dataset.search=(id+' '+title+' '+desc+' '+meta[0]).toLowerCase();
   b.innerHTML=`<span class="rx69-launch-icon">${esc(meta[1])}</span><span class="rx69-launch-copy"><small>${esc(meta[0])}</small><b>${esc(title)}</b><em>${esc(desc)}</em></span><i>↗</i>`;
   b.addEventListener('click',()=>launch(id));grid.appendChild(b);
  });
  $('#rx69Search').addEventListener('input',e=>{
   const q=e.target.value.trim().toLowerCase();let count=0;
   $$('.rx69-launch',grid).forEach(b=>{const show=!q||b.dataset.search.includes(q);b.hidden=!show;if(show)count++});
   section.classList.toggle('rx69-no-results',count===0);
  });
  $('#rx69AllTools').addEventListener('click',()=>{mods.scrollIntoView({behavior:reduced()?'auto':'smooth',block:'start'});const first=$('#modules .modules .module');if(first)first.focus({preventScroll:true})});
  const lite=$('#rx69Lite');const setLite=(on,quiet)=>{document.documentElement.classList.toggle('rx69-lite',on);try{localStorage.setItem('revox_v69_lite',on?'1':'0')}catch(e){}lite.innerHTML=on?'<span>◉</span> إيقاف الوضع الخفيف':'<span>◌</span> تفعيل الوضع الخفيف';$('#rx69Mode').textContent=on?'خفيف':'متوازن';if(!quiet)notify(on?'تم تفعيل الوضع الخفيف':'تم إيقاف الوضع الخفيف')};
  let saved=false;try{saved=localStorage.getItem('revox_v69_lite')==='1'}catch(e){};lite.addEventListener('click',()=>setLite(!document.documentElement.classList.contains('rx69-lite')));setLite(saved,true);
  const nav=$$('.bottomnav button');nav.forEach(b=>b.addEventListener('click',()=>{if(b.dataset.nxNav==='modules')mods.scrollIntoView({behavior:reduced()?'auto':'smooth'})}));
 }
 function reduced(){return !!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches)}
 function metrics(){
  const boot=$('#rx69Boot'),cores=$('#rx69Cores'),memory=$('#rx69Memory');if(!boot)return;
  const t=performance.timing&&performance.timing.domContentLoadedEventEnd?performance.timing.domContentLoadedEventEnd-performance.timing.navigationStart:Math.round(performance.now());
  boot.textContent=(Math.max(0,t)/1000).toFixed(2)+' ث';
  cores.textContent=navigator.hardwareConcurrency?String(navigator.hardwareConcurrency):'غير متاح';
  const mem=navigator.deviceMemory;memory.textContent=mem?mem+' GB':'غير متاح';
  if(navigator.connection&&navigator.connection.saveData){document.documentElement.classList.add('rx69-lite');$('#rx69Mode').textContent='توفير البيانات'}
  if(window.PerformanceObserver){try{const obs=new PerformanceObserver(list=>{const total=list.getEntries().reduce((n,x)=>n+x.duration,0);const target=$('#rx69Boot');if(target&&total>120)target.title='تم رصد مهام طويلة بإجمالي '+Math.round(total)+'ms'});obs.observe({type:'longtask',buffered:true});}catch(e){}}
 }
 function version(){document.title=document.title.replace(/V\d+(?:\.\d+)?/i,'V69.0');const v=$('.hero .version');if(v)v.textContent='الإصدار 69.0';const f=$('footer');if(f){const s=f.querySelector('span:last-child');if(s)s.textContent='V69.0'} }
 function init(){addSurface();metrics();version();}
 if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',()=>setTimeout(init,80),{once:true});else setTimeout(init,80);
 window.addEventListener('load',()=>setTimeout(init,180),{once:true});
})();
