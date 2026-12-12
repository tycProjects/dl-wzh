/* REVOX STUDIOS V38 — onboarding, backup/restore, level & achievements. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const esc=s=>String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch(e){return false}};
const tools=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];

/* ---------- backup ---------- */
function snapshot(){
  const data={};
  for(let i=0;i<localStorage.length;i++){const k=localStorage.key(i);data[k]=localStorage.getItem(k)}
  return {app:'REVOX STUDIOS',version:38,createdAt:new Date().toISOString(),data};
}
function applyBackup(obj){
  if(!obj||obj.app!=='REVOX STUDIOS'||!obj.data||typeof obj.data!=='object')throw new Error('bad');
  let n=0;Object.keys(obj.data).forEach(k=>{if(typeof obj.data[k]==='string'){localStorage.setItem(k,obj.data[k]);n++}});
  return n;
}
async function copyText(t){
  try{await navigator.clipboard.writeText(t);return true}catch(e){
    try{const a=document.createElement('textarea');a.value=t;a.style.cssText='position:fixed;opacity:0';document.body.appendChild(a);a.select();const ok=document.execCommand('copy');a.remove();return ok}catch(_){return false}
  }
}
function backupTool(){
  const snap=snapshot(),json=JSON.stringify(snap),kb=(new Blob([json]).size/1024).toFixed(1),n=Object.keys(snap.data).length;
  modal('النسخ الاحتياطي والاستعادة',
  '<div class="toolbox"><h3>بياناتك الحالية</h3><p class="hint">'+n+' عنصراً محفوظاً · حجمها نحو '+kb+' كيلوبايت. كل شيء يُحفظ على جهازك فقط.</p>'+
  '<div class="nx38-row"><button type="button" class="action" id="bkDl">تنزيل ملف النسخة</button><button type="button" class="action" id="bkCopy">نسخ النص</button></div><p class="hint" id="bkMsg" aria-live="polite"></p></div>'+
  '<div class="toolbox"><h3>استعادة نسخة</h3><p class="hint">اختر ملف النسخة أو الصق نصها. ستُستبدل بياناتك الحالية بالقيم الموجودة في النسخة.</p>'+
  '<input type="file" id="bkFile" accept=".json,application/json" class="field"><textarea id="bkText" class="field" rows="4" placeholder="أو الصق نص النسخة هنا…"></textarea>'+
  '<button type="button" class="action danger" id="bkRestore">استعادة</button><p class="hint" id="bkMsg2" aria-live="polite"></p></div>','حماية البيانات');
  const m1=$('#bkMsg'),m2=$('#bkMsg2');
  $('#bkDl').onclick=()=>{
    try{
      const a=document.createElement('a'),u=URL.createObjectURL(new Blob([JSON.stringify(snapshot(),null,1)],{type:'application/json'}));
      a.href=u;a.download='revox-backup-'+new Date().toISOString().slice(0,10)+'.json';document.body.appendChild(a);a.click();a.remove();
      setTimeout(()=>URL.revokeObjectURL(u),4000);m1.textContent='بدأ التنزيل. إن لم يظهر ملف فاستخدم «نسخ النص» واحفظه في ملاحظاتك.';
    }catch(e){m1.textContent='تعذّر التنزيل هنا. استخدم «نسخ النص».'}
  };
  $('#bkCopy').onclick=async()=>{m1.textContent=(await copyText(JSON.stringify(snapshot())))?'تم نسخ النسخة الاحتياطية ✓ احفظها في مكان آمن.':'تعذّر النسخ.'};
  $('#bkFile').onchange=e=>{const f=e.target.files&&e.target.files[0];if(!f)return;const r=new FileReader();r.onload=()=>{$('#bkText').value=String(r.result||'');m2.textContent='تم تحميل الملف. اضغط «استعادة» للمتابعة.'};r.readAsText(f)};
  let armed=false;
  $('#bkRestore').onclick=e=>{
    const b=e.currentTarget;let obj;
    try{obj=JSON.parse($('#bkText').value)}catch(x){m2.textContent='النص ليس نسخة صالحة.';return}
    if(!armed){armed=true;b.textContent='اضغط مرة أخرى للتأكيد';m2.textContent='سيتم استبدال البيانات الحالية.';setTimeout(()=>{armed=false;b.textContent='استعادة'},5000);return}
    try{const c=applyBackup(obj);m2.textContent='تمت استعادة '+c+' عنصراً ✓ سيُعاد تحميل التطبيق.';setTimeout(()=>location.reload(),1200)}catch(x){m2.textContent='النسخة غير صالحة لهذا التطبيق.'}
  };
}

/* ---------- level & achievements ---------- */
const RANKS=['مبتدئ','متعلّم','محترف','خبير','أستاذ','أسطورة'];
function stats(){
  const opened=rd('nx32_opened',[]).length,fav=rd('nx32_fav',[]).length,sec=(rd('nx2_secrets',[])||[]).length;
  const xp=opened*20+fav*5+sec*60,level=Math.floor(Math.sqrt(xp/40))+1;
  return {opened,fav,sec,xp,level,floor:Math.pow(level-1,2)*40,next:Math.pow(level,2)*40};
}
function profileTool(){
  const s=stats(),total=tools().filter(t=>typeof modules[t[0]]==='function').length,pct=Math.round(100*(s.xp-s.floor)/(s.next-s.floor));
  const B=[['🚀','أول أداة',s.opened>=1],['🧭','10 أدوات',s.opened>=10],['🗺️','25 أداة',s.opened>=25],['⭐','5 مفضلات',s.fav>=5],['🔑','3 أسرار',s.sec>=3],['🏆','كل الأسرار',s.sec>=6]];
  const name=localStorage.getItem('rx_name')||'مستخدم REVOX';
  modal('ملفي ومستواي',
  '<div class="nx38-prof"><div class="nx38-lvl"><b>'+s.level+'</b><small>المستوى</small></div><div><h3>'+esc(name)+'</h3><span>'+RANKS[Math.min(RANKS.length-1,Math.floor((s.level-1)/2))]+' · '+s.xp+' نقطة</span><div class="nx38-bar"><i style="width:'+pct+'%"></i></div><small>المستوى التالي عند '+s.next+' نقطة</small></div></div>'+
  '<div class="nx38-stats"><div><b>'+s.opened+'/'+total+'</b><small>أدوات جرّبتها</small></div><div><b>'+s.fav+'</b><small>مفضلة</small></div><div><b>'+s.sec+'/6</b><small>أسرار</small></div></div>'+
  '<div class="toolbox"><h3>الشارات</h3><div class="nx38-badges">'+B.map(b=>'<div class="'+(b[2]?'on':'')+'"><i>'+(b[2]?b[0]:'🔒')+'</i><small>'+b[1]+'</small></div>').join('')+'</div></div>'+
  '<p class="hint">النقاط: 20 لكل أداة جديدة، 5 لكل مفضلة، 60 لكل سر.</p>','إنجازاتك');
}

  /* Legacy onboarding removed in V53. The new REVOX onboarding is handled by revox_onboarding.js after the video intro. */

function boot(){
  if(typeof modules==='undefined')return;
  modules.backup=backupTool;modules.profile=profileTool;
  const v=window.NEXUS_V32;
  if(v&&v.tools){
    if(!v.tools.some(t=>t[0]==='backup'))v.tools.push(['backup','💾','files','النسخ الاحتياطي والاستعادة','احفظ كل بياناتك في ملف واحد واستعدها في أي وقت.','حماية']);
    if(!v.tools.some(t=>t[0]==='profile'))v.tools.push(['profile','🏆','play','ملفي ومستواي','مستواك ونقاط خبرتك وشاراتك وإنجازاتك.','إنجازات']);
    v.render&&v.render();
  }
  // Do not launch the legacy welcome modal; the new onboarding flow owns first-run setup.
}
if(document.readyState==='complete')setTimeout(boot,1400);else window.addEventListener('load',()=>setTimeout(boot,1400));
})();
