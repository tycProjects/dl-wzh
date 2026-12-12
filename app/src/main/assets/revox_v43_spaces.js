/* REVOX STUDIOS V43 — Spaces: the app adapts to what you are doing now. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const esc=s=>String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch(e){return false}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};
const cat=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];
const has=id=>typeof modules!=='undefined'&&typeof modules[id]==='function';
const info=id=>cat().find(t=>t[0]===id);

const SPACES=[
 {id:'create',name:'الإبداع',icon:'🎨',a:'#ff8ad8',b:'#9b8cff',tag:'أنشئ التصاميم والمشاهد والمحتوى داخل REVOX.',tools:['assistant','projectManager','appBuilder','appearance','personalize','files','backup','digitalTwin']},
 {id:'code',name:'التطوير',icon:'⌘',a:'#76e8ff',b:'#4d9bff',tag:'طوّر التطبيقات وافحص المشاريع من هاتفك.',tools:['codeWorkbench','code','developerLab','devworkbench','projectManager','projectScanner','autoFixer','appBuilder','phoneBuild','apk','terminal','textkit','calc']},
 {id:'security',name:'الأمان',icon:'🛡️',a:'#4dffb8',b:'#2bd1a0',tag:'أدوات الأمان والتشخيص وحماية الجهاز.',tools:['passgen','cryptobox','cyber','networkGuard','privacy','diagnostics','runtime','deviceToolkit','shizuku','jailbreak']},
 {id:'ai',name:'الذكاء الاصطناعي',icon:'✦',a:'#c29bff',b:'#76e8ff',tag:'المساعد الذكي والأدوات المرتبطة بالذكاء الاصطناعي.',tools:['assistant','academy','nexusWorld','userIntelligence','digitalTwin','files','addons','backup']},
 {id:'studio3d',name:'استوديو 3D',icon:'◇',a:'#ffb86b',b:'#ff7f6b',tag:'استكشف النماذج والمشاهد ثلاثية الأبعاد.',tools:['digitalTwin','commandCenter','files','projectManager','diagnostics']}
]
const bucket=()=>{const h=new Date().getHours();return h<5?'night':h<12?'morning':h<17?'afternoon':h<22?'evening':'night'};
const DEFAULT_BY={morning:'create',afternoon:'code',evening:'ai',night:'security'};
function record(space){const u=rd('rx_space_use',{}),b=bucket();u[b]=u[b]||{};u[b][space]=(u[b][space]||0)+1;wr('rx_space_use',u)}
function suggest(){
  const u=(rd('rx_space_use',{})[bucket()])||{};let best=null,n=0;
  Object.keys(u).forEach(k=>{if(u[k]>n){n=u[k];best=k}});
  return n>=2?best:DEFAULT_BY[bucket()];
}
const cur=()=>{const s=localStorage.getItem('rx_space');return SPACES.some(x=>x.id===s)?s:'create'};
const sp=id=>SPACES.find(s=>s.id===id)||SPACES[0];
const custom=()=>rd('rx_space_custom',{});
const toolsOf=id=>{const c=custom()[id];return (Array.isArray(c)?c:sp(id).tools).filter(t=>has(t)&&info(t))};

function applyTheme(id){
  const s=sp(id),r=document.documentElement;
  r.style.setProperty('--rx-acc',s.a);r.style.setProperty('--rx-acc2',s.b);r.dataset.space=id;
  const m=$('meta[name="theme-color"]');if(m)m.setAttribute('content',s.a==='#76e8ff'?'#080b16':'#0a0c18');
}
function openTool(id){
  try{const rc=[id].concat(rd('nx32_recent',[]).filter(x=>x!==id)).slice(0,6);wr('nx32_recent',rc);record(cur());buzz(10);modules[id]()}catch(e){}
}
function render(){
  const bar=$('#rxSpBar'),panel=$('#rxSpPanel');if(!bar||!panel)return;
  const id=cur(),s=sp(id),sg=suggest();
  bar.innerHTML=SPACES.map(x=>'<button type="button" role="tab" class="rx-sp-chip" data-sp="'+x.id+'" aria-selected="'+(x.id===id)+'" style="--a:'+x.a+';--b:'+x.b+'"><i aria-hidden="true">'+x.icon+'</i><span>'+x.name+'</span>'+(x.id===sg&&x.id!==id?'<em title="مقترحة الآن">●</em>':'')+'</button>').join('');
  const list=toolsOf(id);
  panel.style.setProperty('--a',s.a);panel.style.setProperty('--b',s.b);
  panel.innerHTML='<div class="rx-sp-banner"><span class="rx-sp-big" aria-hidden="true">'+s.icon+'</span><div><b>مساحة '+s.name+'</b><small>'+s.tag+'</small></div><button type="button" class="rx-sp-edit" id="rxSpEdit" aria-label="تعديل أدوات المساحة">⚙</button></div>'+
   (sg!==id?'<button type="button" class="rx-sp-suggest" data-sp="'+sg+'">✨ الآن يناسبك: مساحة '+sp(sg).name+' — انتقل إليها</button>':'')+
   '<div class="rx-sp-grid">'+list.map((t,i)=>{const x=info(t);return '<button type="button" class="rx-tile" data-open="'+t+'" style="--c:'+s.a+';animation-delay:'+(i*30)+'ms"><i aria-hidden="true">'+x[1]+'</i><b>'+x[3]+'</b></button>'}).join('')+'</div>';
}
function selectSpace(id){
  localStorage.setItem('rx_space',id);record(id);buzz(12);applyTheme(id);render();
}
function editModal(){
  const id=cur(),s=sp(id),chosen=new Set(toolsOf(id));
  const rows=cat().filter(t=>has(t[0])).map(t=>'<label class="rx-ck"><input type="checkbox" data-t="'+t[0]+'"'+(chosen.has(t[0])?' checked':'')+'><i>'+t[1]+'</i><span>'+esc(t[3])+'</span></label>').join('');
  modal('أدوات مساحة '+s.name,'<p class="hint">اختر الأدوات التي تظهر في هذه المساحة. لا تُحذف أي أداة من التطبيق.</p><div class="rx-ck-list">'+rows+'</div><div class="rx-ck-row"><button type="button" class="action" id="rxCkSave">حفظ</button><button type="button" class="action" id="rxCkReset">استعادة الافتراضي</button></div>','تخصيص المساحة');
  $('#rxCkSave').onclick=()=>{const c=custom();c[id]=$$('.rx-ck input:checked').map(i=>i.dataset.t);wr('rx_space_custom',c);const x=$('#closeModal');x&&x.click();render()};
  $('#rxCkReset').onclick=()=>{const c=custom();delete c[id];wr('rx_space_custom',c);const x=$('#closeModal');x&&x.click();render()};
}
function build(){
  const ov=$('.nx17-view[data-view="overview"]');if(!ov||$('#rxSpaces'))return;
  const sec=document.createElement('section');sec.id='rxSpaces';sec.className='rx-spaces rx-keep';
  sec.innerHTML='<div class="rx-sp-bar" id="rxSpBar" role="tablist" aria-label="المساحات"></div><div class="rx-sp-panel" id="rxSpPanel"></div>'+
   '<button type="button" class="rx-more" id="rxMore"></button>';
  const anchor=$('#rxToday')||$('#rxHomeBar');anchor?anchor.after(sec):ov.prepend(sec);
  const q=$('#nx33Home');if(q)q.classList.add('rx-keep');
  sec.addEventListener('click',e=>{
    const c=e.target.closest('[data-sp]');if(c){selectSpace(c.dataset.sp);return}
    const o=e.target.closest('[data-open]');if(o){openTool(o.dataset.open);return}
    if(e.target.closest('#rxSpEdit')){editModal();return}
    if(e.target.closest('#rxMore')){const on=ov.classList.toggle('rx-compact');wr('rx_compact',on);moreLabel()}
  });
  let comp=rd('rx_compact',null);if(comp===null)comp=true;
  ov.classList.toggle('rx-compact',!!comp);moreLabel();
  ['rxHomeBar','rxToday'].forEach(i=>{const e=document.getElementById(i);e&&e.classList.add('rx-keep')});
  render();
}
function moreLabel(){const ov=$('.nx17-view[data-view="overview"]'),b=$('#rxMore');if(b&&ov)b.textContent=ov.classList.contains('rx-compact')?'عرض كل الرئيسية ⌄':'إخفاء التفاصيل ⌃'}
function haptics(){
  document.addEventListener('click',e=>{if(e.target.closest('.bottomnav button,.nx32-chip,.nx32-card,.rx-sp-chip'))buzz(8)},true);
}
function boot(){
  if(typeof modules==='undefined')return;
  applyTheme(cur());build();haptics();
  if(!$('#rxSpaces'))setTimeout(()=>{build()},1500);
  setInterval(()=>{if(!document.hidden&&$('#rxSpaces'))render()},60000);
  window.RX_SPACES={select:selectSpace,suggest,list:SPACES};
}
if(document.readyState==='complete')setTimeout(boot,2300);else window.addEventListener('load',()=>setTimeout(boot,2300));
})();
