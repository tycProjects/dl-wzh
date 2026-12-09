/* REVOX STUDIOS V39 — local Arabic assistant (command bar) + full Arabic phrases for older tools. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const esc=s=>String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch(e){return false}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};
const tools=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];
const has=id=>typeof modules!=='undefined'&&typeof modules[id]==='function';

/* ---------- text normalisation ---------- */
const norm=s=>String(s||'').toLowerCase()
  .replace(/[\u064b-\u065f\u0640]/g,'').replace(/[أإآ]/g,'ا').replace(/ى/g,'ي').replace(/ة/g,'ه')
  .replace(/[٠-٩]/g,d=>'٠١٢٣٤٥٦٧٨٩'.indexOf(d)).replace(/[۰-۹]/g,d=>'۰۱۲۳۴۵۶۷۸۹'.indexOf(d))
  .replace(/٫/g,'.').replace(/،/g,',').replace(/\s+/g,' ').trim();

/* ---------- data helpers ---------- */
const dbGet=(k,d)=>typeof db!=='undefined'?db.get(k,d):d;
const dbSet=(k,v)=>{if(typeof db!=='undefined')db.set(k,v)};
const refresh=()=>{try{typeof dashboard==='function'&&dashboard()}catch(e){}try{window.NEXUS_V32&&window.NEXUS_V32.render&&window.NEXUS_V32.render()}catch(e){}};
const note=m=>{try{typeof log==='function'&&log(m)}catch(e){}};
const CATS=['طعام','مواصلات','فواتير','تسوق','ترفيه','صحة','أخرى'];
const CATKW=[['طعام','اكل غداء عشاء فطور قهوه مطعم شاي وجبه طعام بقاله'],['مواصلات','بنزين تاكسي اوبر مواصلات باص قطار وقود'],['فواتير','فاتوره فواتير كهرباء ماء انترنت ايجار اشتراك جوال'],
  ['تسوق','تسوق ملابس حذاء سوق هديه'],['ترفيه','ترفيه سينما لعبه العاب رحله'],['صحه','صحه دواء دكتور صيدليه مستشفى']];
const pickCat=t=>{const w=norm(t).split(' ');for(const [c,k] of CATKW){const ks=k.split(' ');if(w.some(x=>ks.includes(x)))return c==='صحه'?'صحة':c}return 'أخرى'};
const fmt=n=>(Math.round(n*100)/100).toLocaleString('ar-EG-u-nu-latn');
const isoDay=d=>d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');
const dueFrom=t=>{const n=' '+norm(t)+' ',d=new Date();if(/\sبعد غدا?\s/.test(n)){d.setDate(d.getDate()+2);return isoDay(d)}if(/\s(?:غدا|بكره)\s/.test(n)){d.setDate(d.getDate()+1);return isoDay(d)}if(/\sاليوم\s/.test(n))return isoDay(d);return ''};
const cleanDue=t=>(' '+t+' ').replace(/\s(?:بعد غداً|بعد غدا|بعد غد|غداً|غدًا|غدا|بكرة|بكره|اليوم)(?=\s)/g,' ').replace(/\s+/g,' ').trim();

/* ---------- find a tool by free text ---------- */
function findTools(q){
  const n=norm(q);if(!n)return [];
  const words=n.split(' ').filter(w=>w.length>1);
  return tools().filter(t=>has(t[0])).map(t=>{
    const title=norm(t[3]),all=norm(t[3]+' '+t[4]+' '+t[5]+' '+t[0]);
    let s=0;if(title===n)s=100;else if(title.includes(n))s=80;else if(n.includes(title))s=70;
    else{const hit=words.filter(w=>all.includes(w)).length;if(hit)s=hit*20+(words.every(w=>all.includes(w))?20:0)}
    return [s,t];
  }).filter(x=>x[0]>0).sort((a,b)=>b[0]-a[0]).map(x=>x[1]);
}
const openTool=id=>{
  try{const rc=[id].concat(rd('nx32_recent',[]).filter(x=>x!==id)).slice(0,6);wr('nx32_recent',rc);modules[id]()}catch(e){}
};

/* ---------- command parser ---------- */
function parse(raw){
  const text=String(raw||'').trim();if(!text)return null;
  const n=norm(text);let m;

  // calculator
  if(/^[\d+\-*/().,%\s×÷xX^]+$/.test(n)&&/\d/.test(n)&&/[+\-*/×÷xX^%]/.test(n)){
    const ex=n.replace(/,/g,'').replace(/×|x/gi,'*').replace(/÷/g,'/').replace(/\^/g,'**').replace(/(\d+(?:\.\d+)?)%/g,'($1/100)');
    if(/^[\d+\-*/().\s*]+$/.test(ex)){
      let v;try{v=Function('"use strict";return ('+ex+')')()}catch(e){v=NaN}
      if(Number.isFinite(v))return {label:'حساب: '+text+' = '+fmt(v),run:()=>({msg:'النتيجة: <b>'+fmt(v)+'</b>',ok:true})};
    }
  }
  // expense
  if((m=n.match(/^(?:مصروف|مصاريف|صرفت|دفعت|سجل مصروف)\s*(?::|-)?\s*(\d+(?:\.\d+)?)\s*(?:ريال|ر\.س|درهم|دينار|جنيه|دولار|ليره)?\s*(.*)$/))){
    const amt=parseFloat(m[1]),rest=m[2].replace(/^(?:على|في|ل|لل)\s+/,'').trim(),cat=pickCat(rest||'');
    if(amt>0)return {label:'تسجيل مصروف '+fmt(amt)+' — '+cat+(rest?' ('+rest+')':''),run:()=>{
      const a=rd('rx_expenses',[]);a.push({id:Date.now(),amt,cat,note:rest.slice(0,60),ts:Date.now()});wr('rx_expenses',a.slice(-500));note('مصروف: '+amt+' '+cat);
      return {msg:'تم تسجيل مصروف <b>'+fmt(amt)+'</b> في «'+cat+'».',ok:true,acts:[['فتح دفتر المصروفات',()=>openTool('expenses')]]}}};
  }
  // task
  if(!/^(?:مهامي|المهام)/.test(n)&&(m=text.match(/^(?:اضف\s+)?(?:مهمة|مهمه|ذكرني|task|مهام(?=\s|:))\s*(?::|-)?\s*(.+)$/i))&&norm(m[1]).length>0){
    const due=dueFrom(m[1]),title=cleanDue(m[1]).replace(/^(?:عاجلة|عاجله|عاجل|مهم|مهمة)\s*[:\-]?\s*/,'').replace(/^[:\-\s]+/,'').slice(0,120)||m[1].slice(0,120),pr=/مهم|عاجل|ضروري|urgent/.test(norm(m[1]))?'high':'normal';
    return {label:'إضافة مهمة: '+title+(due?' · '+due:''),run:()=>{
      const a=dbGet('tasks',[]);a.push({t:title,done:false,due,priority:pr,createdAt:new Date().toISOString()});dbSet('tasks',a);refresh();note('Add Task: '+title);
      return {msg:'أُضيفت المهمة «'+esc(title)+'»'+(due?' بموعد '+due:'')+'.',ok:true,acts:[['فتح المهام',()=>openTool('tasks')]]}}};
  }
  // note
  if((m=text.match(/^(?:ملاحظة|ملاحظه|دون|سجل ملاحظة|note)\s*(?::|-)?\s*(.+)$/i))){
    const body=m[1].trim();
    return {label:'حفظ ملاحظة: '+body.slice(0,40),run:()=>{
      const a=dbGet('notes',[]);a.unshift({t:body.split(/\s+/).slice(0,5).join(' '),b:body,date:new Date().toLocaleDateString('en-US')});dbSet('notes',a);refresh();note('Saved note');
      return {msg:'تم حفظ الملاحظة.',ok:true,acts:[['فتح الملاحظات',()=>openTool('notes')]]}}};
  }
  // queries
  if(/^كم (?:صرفت|مصروفي|مصاريفي)|^مصروفي|^مصاريفي/.test(n)){
    const a=rd('rx_expenses',[]),now=new Date(),d0=new Date(now.getFullYear(),now.getMonth(),now.getDate()).getTime(),m0=new Date(now.getFullYear(),now.getMonth(),1).getTime();
    const today=/اليوم/.test(n),from=today?d0:m0,tot=a.filter(x=>x.ts>=from).reduce((s,x)=>s+x.amt,0);
    return {label:'عرض مصروف '+(today?'اليوم':'هذا الشهر'),run:()=>({msg:(today?'صرفت اليوم':'صرفت هذا الشهر')+' <b>'+fmt(tot)+'</b> ('+a.filter(x=>x.ts>=from).length+' عملية).',ok:true,acts:[['فتح دفتر المصروفات',()=>openTool('expenses')]]})};
  }
  if(/^(?:مهامي|المهام المتبقيه|كم مهمه|ايش مهامي|ماذا علي)/.test(n)){
    const a=dbGet('tasks',[]).filter(x=>!x.done);
    return {label:'عرض مهامك المتبقية',run:()=>({msg:a.length?'لديك <b>'+a.length+'</b> مهمة متبقية:<br>'+a.slice(0,4).map(x=>'• '+esc(x.t)).join('<br>'):'لا توجد مهام متبقية 🎉',ok:true,acts:[['فتح المهام',()=>openTool('tasks')]]})};
  }
  if(/^(?:ملاحظاتي|كم ملاحظه)/.test(n)){
    const a=dbGet('notes',[]);return {label:'عرض ملاحظاتك',run:()=>({msg:'لديك <b>'+a.length+'</b> ملاحظة.'+(a[0]?'<br>آخرها: «'+esc(a[0].t||'')+'»':''),ok:true,acts:[['فتح الملاحظات',()=>openTool('notes')]]})};
  }
  if(/^(?:الوقت|كم الساعه|الساعه كم)$/.test(n))return {label:'عرض الوقت',run:()=>({msg:'الساعة الآن <b>'+new Date().toLocaleTimeString('ar-EG-u-nu-latn',{hour:'2-digit',minute:'2-digit'})+'</b>',ok:true})};
  if(/^(?:التاريخ|اي يوم اليوم|ما تاريخ اليوم|اليوم كم)$/.test(n))return {label:'عرض التاريخ',run:()=>({msg:'اليوم <b>'+new Date().toLocaleDateString('ar-SA',{weekday:'long',day:'numeric',month:'long',year:'numeric'})+'</b>',ok:true,acts:[['فتح محوّل التاريخ',()=>openTool('hijri')]]})};
  if(/^(?:مستواي|رتبتي|نقاطي|انجازاتي)/.test(n))return {label:'فتح ملفي ومستواي',run:()=>{openTool('profile');return {msg:'فتحت ملفك.',ok:true,close:true}}};
  if(/^(?:نسخه احتياطيه|احتياطي|خذ نسخه)/.test(n))return {label:'فتح النسخ الاحتياطي',run:()=>{openTool('backup');return {msg:'فتحت النسخ الاحتياطي.',ok:true,close:true}}};
  if(/^(?:اسرار|سر|الغرفه السريه)/.test(n))return {label:'فتح الغرفة السرية',run:()=>{openTool('vault');return {msg:'فتحت الغرفة السرية.',ok:true,close:true}}};
  // open a tool
  if((m=n.match(/^(?:افتح|فتح|شغل|ابدا|ابدأ|اذهب الي|روح الي|open)\s+(.+)$/))){
    const q=m[1].replace(/^(?:ال)?(?:اداه|اداة)\s+/,'').replace(/^(?:تركيز|مؤقت التركيز)\s*\d*$/,'تركيز');
    const f=findTools(q);
    if(f.length)return {label:'فتح «'+f[0][3]+'»',run:()=>{openTool(f[0][0]);return {msg:'فتحت «'+f[0][3]+'».',ok:true,close:true}}};
  }
  // fallback: tool search
  const f=findTools(text);
  if(f.length)return {label:'أدوات مطابقة: '+f.slice(0,3).map(t=>t[3]).join('، '),run:()=>({msg:'وجدت أدوات مطابقة:',ok:true,tools:f.slice(0,6)})};
  return {label:'',run:()=>({msg:'لم أفهم الأمر. جرّب أحد الأمثلة أدناه.',ok:false})};
}

/* ---------- command sheet UI ---------- */
const EXAMPLES=['مصروف 50 طعام','مهمة: مراجعة التقرير غداً','ملاحظة: فكرة مشروع جديد','افتح الحاسبة','كم صرفت هذا الشهر؟','25*4+10','مهامي'];
let sheet,inp,out,prev,hist;
function build(){
  if($('#rxCmd'))return;
  const fab=document.createElement('button');fab.id='rxFab';fab.type='button';fab.setAttribute('aria-label','المساعد المحلي');fab.innerHTML='<span aria-hidden="true">✦</span>';
  fab.onclick=()=>show();document.body.appendChild(fab);
  sheet=document.createElement('div');sheet.id='rxCmd';sheet.hidden=true;sheet.setAttribute('role','dialog');sheet.setAttribute('aria-label','المساعد المحلي');
  sheet.innerHTML='<div class="rx-c-back"></div><div class="rx-c-box"><div class="rx-c-grip"></div><div class="rx-c-head"><b>✦ المساعد المحلي</b><button type="button" id="rxClose" aria-label="إغلاق">✕</button></div>'+
   '<div class="rx-c-input"><input id="rxIn" type="text" dir="auto" autocomplete="off" enterkeyhint="send" placeholder="اكتب أمراً… مثال: مصروف 50 طعام"><button type="button" id="rxGo" aria-label="تنفيذ">↵</button></div>'+
   '<div class="rx-c-prev" id="rxPrev" aria-live="polite"></div><div class="rx-c-out" id="rxOut"></div>'+
   '<div class="rx-c-sec"><small>جرّب</small><div class="rx-c-chips" id="rxEx"></div></div><div class="rx-c-sec" id="rxHistBox"><small>أوامرك الأخيرة</small><div class="rx-c-chips" id="rxHist"></div></div></div>';
  document.body.appendChild(sheet);
  inp=$('#rxIn');out=$('#rxOut');prev=$('#rxPrev');hist=$('#rxHist');
  $('#rxEx').innerHTML=EXAMPLES.map(e=>'<button type="button">'+esc(e)+'</button>').join('');
  $('.rx-c-back',sheet).onclick=hide;$('#rxClose').onclick=hide;
  inp.addEventListener('input',()=>{const p=parse(inp.value);prev.textContent=p&&p.label?'↵  '+p.label:'';out.innerHTML=''});
  inp.addEventListener('keydown',e=>{if(e.key==='Enter')run(inp.value);if(e.key==='Escape')hide()});
  $('#rxGo').onclick=()=>run(inp.value);
  const chipClick=e=>{const b=e.target.closest('button');if(!b)return;inp.value=b.textContent;inp.dispatchEvent(new Event('input'));if(!/:\s*$/.test(b.textContent))run(b.textContent)};
  $('#rxEx').onclick=chipClick;hist.onclick=chipClick;
  document.addEventListener('keydown',e=>{if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k'){e.preventDefault();sheet.hidden?show():hide()}});
}
function drawHist(){const h=rd('rx_cmd_hist',[]);$('#rxHistBox').hidden=!h.length;hist.innerHTML=h.map(x=>'<button type="button">'+esc(x)+'</button>').join('')}
function show(pref){build();drawHist();sheet.hidden=false;requestAnimationFrame(()=>sheet.classList.add('on'));if(pref){inp.value=pref;inp.dispatchEvent(new Event('input'))}setTimeout(()=>inp.focus(),120)}
function hide(){if(!sheet)return;sheet.classList.remove('on');setTimeout(()=>{sheet.hidden=true;drawToday()},180)}
function run(raw){
  const text=String(raw||'').trim();if(!text)return;
  const p=parse(text);let r;
  try{r=p.run()}catch(e){r={msg:'تعذّر تنفيذ الأمر.',ok:false}}
  if(r.ok){buzz(18);const h=[text].concat(rd('nx32_hist_dummy',[])).slice(0,1);const all=[text].concat(rd('rx_cmd_hist',[]).filter(x=>x!==text)).slice(0,8);wr('rx_cmd_hist',all);drawHist()}else buzz([40,50,40]);
  out.className='rx-c-out '+(r.ok?'ok':'bad');
  out.innerHTML='<div>'+r.msg+'</div>';
  if(r.tools){const w=document.createElement('div');w.className='rx-c-chips';r.tools.forEach(t=>{const b=document.createElement('button');b.type='button';b.textContent=t[1]+' '+t[3];b.onclick=()=>{hide();openTool(t[0])};w.appendChild(b)});out.appendChild(w)}
  if(r.acts){const w=document.createElement('div');w.className='rx-c-acts';r.acts.forEach(a=>{const b=document.createElement('button');b.type='button';b.textContent=a[0];b.onclick=()=>{hide();a[1]()};w.appendChild(b)});out.appendChild(w)}
  if(r.ok&&!r.acts&&!r.tools&&r.close)setTimeout(hide,350);
  if(r.ok&&!r.close)inp.value='';
  prev.textContent='';
}

/* ---------- Arabic phrases (older tools) ---------- */
function mergePhrases(){
  const P=window.RX_PHRASES,v=window.NEXUS_V32;if(!P||!v||!v.dict)return;
  Object.keys(P.map).forEach(k=>{if(!(k in v.dict))v.dict[k]=P.map[k]});
}
function rulePass(root){
  const P=window.RX_PHRASES;if(!P||!root)return;
  const w=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);let n;
  while((n=w.nextNode())){
    const p=n.parentNode;if(!p||/^(SCRIPT|STYLE|TEXTAREA|CODE|PRE)$/.test(p.nodeName))continue;
    const t=n.nodeValue.trim();if(!t||!/[A-Za-z]{3}/.test(t))continue;
    for(const [re,rep] of P.rules){if(re.test(t)){n.nodeValue=n.nodeValue.replace(t,t.replace(re,rep));break}}
  }
}
let q=false;const sched=()=>{if(q)return;q=true;requestAnimationFrame(()=>{q=false;mergePhrases();rulePass($('#modal'));rulePass($('#nx17Shell'))})};

function addHomeBar(){
  const ov=$('.nx17-view[data-view="overview"]');if(!ov||$('#rxHomeBar'))return;
  const b=document.createElement('button');b.type='button';b.id='rxHomeBar';b.className='rx-homebar';
  b.innerHTML='<span aria-hidden="true">✦</span><div><b>اكتب أمراً…</b><small>مثال: مصروف 50 طعام · مهمة: اتصل بالمصلحة غداً</small></div><i aria-hidden="true">↵</i>';
  b.onclick=()=>show();ov.prepend(b);
}

/* ---------- Today digest on the home page ---------- */
function todayData(){
  const tasks=dbGet('tasks',[]),open_=tasks.map((x,i)=>({x,i})).filter(o=>!o.x.done);
  const now=new Date(),d0=new Date(now.getFullYear(),now.getMonth(),now.getDate()).getTime();
  const spent=rd('rx_expenses',[]).filter(e=>e.ts>=d0).reduce((a,e)=>a+e.amt,0);
  const today=isoDay(now);
  const due=open_.filter(o=>o.x.due&&o.x.due<=today).length;
  return {open:open_,spent,notes:dbGet('notes',[]).length,due};
}
function drawToday(){
  const box=$('#rxToday');if(!box)return;
  const d=todayData(),h=new Date().getHours(),greet=h<5?'سهرة موفقة':h<12?'صباح الخير':h<17?'مساء النور':'مساء الخير';
  const name=localStorage.getItem('rx_name');
  box.innerHTML='<div class="rx-t-head"><div><small>'+new Date().toLocaleDateString('ar-SA',{weekday:'long',day:'numeric',month:'long'})+'</small><b>'+greet+(name?' يا '+esc(name):'')+' 👋</b></div></div>'+
  '<div class="rx-t-tiles"><div><b>'+d.open.length+'</b><small>مهمة متبقية</small></div><div class="'+(d.due?'warn':'')+'"><b>'+d.due+'</b><small>مستحقة اليوم</small></div><div><b>'+fmt(d.spent)+'</b><small>مصروف اليوم</small></div></div>'+
  (d.open.length?'<ul class="rx-t-list">'+d.open.slice(0,4).map(o=>'<li data-i="'+o.i+'"><button type="button" aria-label="إنجاز المهمة">○</button><span>'+esc(o.x.t)+'</span>'+(o.x.due?'<em>'+esc(o.x.due)+'</em>':'')+'</li>').join('')+'</ul>':'<p class="rx-t-empty">لا توجد مهام متبقية. اكتب «مهمة: …» في المساعد لإضافة واحدة.</p>');
}
function addToday(){
  const ov=$('.nx17-view[data-view="overview"]');if(!ov||$('#rxToday'))return;
  const sec=document.createElement('section');sec.id='rxToday';sec.className='rx-today';
  const bar=$('#rxHomeBar');bar?bar.after(sec):ov.prepend(sec);
  sec.addEventListener('click',e=>{
    const b=e.target.closest('li button');if(!b)return;
    const li=b.closest('li'),i=+li.dataset.i,a=dbGet('tasks',[]);
    if(a[i]){a[i].done=true;dbSet('tasks',a);buzz(15);note('Task done: '+a[i].t);refresh();li.classList.add('done');setTimeout(drawToday,250)}
  });
  drawToday();
}
function boot(){
  if(typeof modules==='undefined')return;
  build();addHomeBar();addToday();setInterval(()=>{if(!document.hidden&&!$('#modal.show')&&!$('#rxCmd:not([hidden])'))drawToday()},4000);window.addEventListener('nx-modal-close',()=>setTimeout(drawToday,120));mergePhrases();
  const v=window.NEXUS_V32;
  if(v&&v.tools&&!v.tools.some(t=>t[0]==='assistant')){
    v.tools.unshift(['assistant','✦','util','المساعد المحلي','اكتب أمراً بالعربية: مصروف، مهمة، ملاحظة، حساب أو فتح أداة.','ذكاء محلي']);
    modules.assistant=()=>show();v.render&&v.render();
  }
  new MutationObserver(sched).observe(document.body,{childList:true,subtree:true,characterData:true});
  sched();setTimeout(sched,1200);
  window.RX_ASSISTANT={parse,run:t=>{show();run(t)}};
}
if(document.readyState==='complete')setTimeout(boot,1600);else window.addEventListener('load',()=>setTimeout(boot,1600));
})();
