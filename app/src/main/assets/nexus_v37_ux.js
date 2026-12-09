/* REVOX STUDIOS V37 — banner actions, related tools strip, smart home greeting. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}};
const tools=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];
const info=id=>tools().find(t=>t[0]===id);
function openTool(id){
  const r=[id].concat(rd('nx32_recent',[]).filter(x=>x!==id)).slice(0,6);wr('nx32_recent',r);
  const o=rd('nx32_opened',[]);if(!o.includes(id)){o.push(id);wr('nx32_opened',o)}
  try{modules[id]()}catch(e){}
}
/* ---- modal: favourite star + fullscreen + related ---- */
function enhanceModal(){
  const m=$('#modal'),b=$('#modalBody');if(!m||!b||!m.dataset.tool)return;
  const id=m.dataset.tool,t=info(id);if(!t)return;
  const bd=$('#modal .nx27-badge');if(bd&&bd.textContent!==t[1])bd.textContent=t[1];
  const ban=$('.nx33-banner',b);
  if(ban&&!$('.nx37-act',ban)){
    const fav=rd('nx32_fav',[]).includes(id),box=document.createElement('div');box.className='nx37-act';
    box.innerHTML='<button type="button" data-a="fav" aria-pressed="'+fav+'" aria-label="المفضلة">'+(fav?'★':'☆')+'</button><button type="button" data-a="full" aria-label="ملء الشاشة">⤢</button>';
    box.onclick=e=>{const a=e.target.closest('button');if(!a)return;
      if(a.dataset.a==='fav'){const f=rd('nx32_fav',[]),i=f.indexOf(id);i<0?f.push(id):f.splice(i,1);wr('nx32_fav',f);const on=f.includes(id);a.textContent=on?'★':'☆';a.setAttribute('aria-pressed',on);window.NEXUS_V32&&window.NEXUS_V32.render&&window.NEXUS_V32.render()}
      else m.classList.toggle('nx37-full')};
    ban.appendChild(box);
  }
  if(!$('.nx37-related',b)){
    const rel=tools().filter(x=>x[2]===t[2]&&x[0]!==id&&typeof modules[x[0]]==='function').slice(0,6);
    if(rel.length){
      const d=document.createElement('div');d.className='nx37-related';
      d.innerHTML='<b>أدوات ذات صلة</b><div>'+rel.map(x=>'<button type="button" data-id="'+x[0]+'" data-cat="'+x[2]+'"><i aria-hidden="true">'+x[1]+'</i>'+x[3]+'</button>').join('')+'</div>';
      d.onclick=e=>{const k=e.target.closest('[data-id]');if(k){m.classList.remove('nx37-full');openTool(k.dataset.id);const mb=$('#modalBody');if(mb&&mb.scrollTo)mb.scrollTo(0,0)}};
      b.appendChild(d);
    }
  }
}
/* ---- home greeting ---- */
const TIPS=['ابدأ بأصعب مهمة في يومك وأنت في أوج تركيزك.','خذ استراحة قصيرة كل 25 دقيقة عمل لتحافظ على صفاء ذهنك.','سجّل مصروفاتك يومياً: العادة الصغيرة تصنع وعياً كبيراً بالمال.','كلمة المرور الطويلة أقوى من القصيرة المعقدة.','اكتب فكرتك قبل أن تنساها؛ الملاحظة السريعة تنقذ ساعات.','قسّم المشروع الكبير إلى مهام صغيرة تُنجز في جلسة واحدة.','انسخ مشاريعك احتياطياً بين وقت وآخر.'];
const QUICK=['passgen','calc','expenses','stopwatch','tasbih','hijri'];
function greet(){
  const ov=$('.nx17-view[data-view="overview"]'),anchor=$('#nx33Home')||(ov&&$('.nx17-metric-grid',ov));if(!anchor||$('#nx37Greet'))return;
  const h=new Date().getHours(),g=h<5?'ليلة هادئة':h<12?'صباح الخير':h<17?'طاب يومك':h<21?'مساء الخير':'مساء النور';
  let hj='';try{hj=new Intl.DateTimeFormat('ar-SA-u-ca-islamic-umalqura-nu-latn',{dateStyle:'long'}).format(new Date())}catch(e){}
  const day=new Date().toLocaleDateString('ar',{weekday:'long',day:'numeric',month:'long'});
  const tip=TIPS[Math.floor(Date.now()/864e5)%TIPS.length];
  const sec=document.createElement('section');sec.id='nx37Greet';sec.className='nx37-greet';
  sec.innerHTML='<div class="nx37-g-top"><div><small>'+day+(hj?' · '+hj:'')+'</small><b>'+g+' 👋</b></div></div><p class="nx37-tip">💡 '+tip+'</p><div class="nx37-quick" id="nx37Quick"></div>';
  anchor.before(sec);
  sec.onclick=e=>{const k=e.target.closest('[data-id]');if(k)openTool(k.dataset.id)};
  drawQuick();
}
function drawQuick(){
  const q=$('#nx37Quick');if(!q||typeof modules==='undefined')return;
  const ids=QUICK.filter(id=>info(id)&&typeof modules[id]==='function');
  q.innerHTML=ids.map(id=>{const t=info(id);return '<button type="button" data-id="'+id+'" data-cat="'+t[2]+'"><i aria-hidden="true">'+t[1]+'</i><span>'+t[3]+'</span></button>'}).join('');
}
function boot(){
  const mb=$('#modalBody');if(!mb)return;
  new MutationObserver(()=>enhanceModal()).observe(mb,{childList:true});
  window.addEventListener('nx-modal-close',()=>{const m=$('#modal');if(m)m.classList.remove('nx37-full')});
  greet();setTimeout(()=>{greet();drawQuick()},1800);
}
if(document.readyState==='complete')setTimeout(boot,1300);else window.addEventListener('load',()=>setTimeout(boot,1300));
})();
