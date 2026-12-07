/* REVOX STUDIOS V25.0 — Focus Flow: mode-aware focus sessions, streaks and weekly summary (100% local). */
(()=>{
  'use strict';
  const buzz=p=>{try{if(navigator.vibrate&&(!navigator.userActivation||navigator.userActivation.hasBeenActive))navigator.vibrate(p)}catch(_){}};
  const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
  const KEY_S='nx2_v25_focus_sessions',KEY_A='nx2_v25_focus_active',KEY_G='nx2_v25_focus_goal';
  const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const rd=(k,d)=>{try{return JSON.parse(localStorage.getItem(k))??d}catch{return d}};
  const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch{return false}};
  const arNum=n=>Number(n).toLocaleString('ar-u-nu-latn');
  const DAYS=['أحد','اثنين','ثلاثاء','أربعاء','خميس','جمعة','سبت'];
  const MODES={
    dev:{label:'التطوير',icon:'⌘',hint:'ركّز على مهمة برمجية واحدة',open:'codeWorkbench',openLabel:'افتح المحرر'},
    game:{label:'الألعاب',icon:'◈',hint:'جلسة قصيرة ثم استراحة للعينين',open:'games',openLabel:'مركز الألعاب'},
    files:{label:'الملفات',icon:'▤',hint:'رتّب وافحص ملفاتك بهدوء',open:'files',openLabel:'ذكاء الملفات'},
    creative:{label:'الإبداع',icon:'✧',hint:'اكتب أفكارك دون مقاطعة',open:'notes',openLabel:'افتح الملاحظات'}
  };
  const mode=()=>{try{const m=localStorage.getItem('nx2_v241_mode');return MODES[m]?m:'dev'}catch{return 'dev'}};
  const dayKey=t=>{const d=new Date(t);return d.getFullYear()+'-'+(d.getMonth()+1)+'-'+d.getDate()};
  const sessions=()=>rd(KEY_S,[]);
  const active=()=>rd(KEY_A,null);
  const goal=()=>Math.max(30,Number(rd(KEY_G,120))||120);
  const safeLog=m=>{try{if(typeof log==='function')log(m)}catch{}};
  const open=id=>{try{if(typeof modules==='object'&&typeof modules[id]==='function')modules[id]()}catch(e){console.error(e)}};
  let chosen=25,tick=null;

  function stats(){
    const all=sessions(),today=dayKey(Date.now());
    const byDay={};all.forEach(s=>{const k=dayKey(s.end);byDay[k]=(byDay[k]||0)+s.min});
    const week=[];for(let i=6;i>=0;i--){const d=new Date();d.setDate(d.getDate()-i);week.push({label:DAYS[d.getDay()],min:byDay[dayKey(d)]||0,today:i===0})}
    let streak=0;for(let i=0;i<365;i++){const d=new Date();d.setDate(d.getDate()-i);if(byDay[dayKey(d)])streak++;else if(i>0)break;else continue}
    const weekMin=week.reduce((a,b)=>a+b.min,0),weekCount=all.filter(s=>Date.now()-s.end<7*864e5).length;
    return{todayMin:byDay[today]||0,week,streak,weekMin,weekCount,total:all.length};
  }
  function suggestions(m){
    const tasks=(()=>{try{return db.get('tasks',[]).filter(t=>!t.done)}catch{return []}})();
    const notes=(()=>{try{return db.get('notes',[])}catch{return []}})();
    const projs=rd('nx2_nx16_projects',[]);
    const out=[];
    if(m==='dev'){tasks.slice(0,2).forEach(t=>out.push('☑ '+t.t));if(projs[0])out.push('▤ آخر ملف: '+projs[0].name)}
    else if(m==='creative'){if(notes[0])out.push('✎ تابع: '+notes[0].t);tasks.slice(0,1).forEach(t=>out.push('☑ '+t.t))}
    else if(m==='game')out.push('◷ خذ استراحة ٥ دقائق بعد كل جلسة');
    else out.push('▤ ابدأ بملف واحد وأنهِ فحصه');
    if(!out.length)out.push('＋ أضف مهمة من «المهام» لتظهر هنا');
    return out.slice(0,3);
  }
  const fmt=s=>{s=Math.max(0,Math.round(s));return String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0')};

  function cardHTML(){
    const m=mode(),M=MODES[m],a=active(),st=stats(),g=goal();
    const pct=Math.min(100,Math.round(st.todayMin/g*100));
    const max=Math.max(30,...st.week.map(w=>w.min));
    const left=a?Math.max(0,(a.end-Date.now())/1000):chosen*60;
    const total=a?a.min*60:chosen*60;
    const ring=a?Math.round((1-left/total)*100):0;
    return `<div class="ff-head"><div><small class="ff-eyebrow">وضع التركيز الذكي</small><h3>${M.icon} جلسة ${esc(M.label)}</h3><p>${esc(M.hint)}</p></div><div class="ff-streak" title="أيام متتالية"><b>${arNum(st.streak)}</b><small>🔥 يوم متتالٍ</small></div></div>
    <div class="ff-timer"><div class="ff-ring" style="--p:${ring}"><div class="ff-ring-in"><b class="ff-time">${fmt(left)}</b><small>${a?'جارية الآن':'جاهز للبدء'}</small></div></div>
      <div class="ff-controls">${a?`<button type="button" class="ff-btn ff-stop" data-ff="stop">إنهاء الجلسة</button>`:`<div class="ff-durs">${[15,25,45].map(n=>`<button type="button" class="ff-dur ${n===chosen?'on':''}" data-ff="dur" data-n="${n}">${arNum(n)} د</button>`).join('')}</div><button type="button" class="ff-btn ff-start" data-ff="start">▶ ابدأ التركيز</button>`}
      <button type="button" class="ff-btn ff-ghost" data-ff="open">${esc(M.openLabel)} ↗</button></div></div>
    <ul class="ff-sugg">${suggestions(m).map(s=>`<li>${esc(s)}</li>`).join('')}</ul>
    <div class="ff-goal"><div class="ff-goal-top"><span>هدف اليوم</span><b>${arNum(st.todayMin)} / ${arNum(g)} دقيقة</b></div><div class="ff-bar"><i style="width:${pct}%"></i></div></div>
    <div class="ff-week"><div class="ff-week-top"><span>ملخص الأسبوع</span><b>${arNum(st.weekMin)} دقيقة · ${arNum(st.weekCount)} جلسة</b></div><div class="ff-bars">${st.week.map(w=>`<div class="ff-col ${w.today?'today':''}"><i style="height:${Math.max(6,Math.round(w.min/max*100))}%" title="${arNum(w.min)} د"></i><small>${w.label}</small></div>`).join('')}</div>
    <div class="ff-actions"><button type="button" class="ff-link" data-ff="goal">تغيير الهدف</button><button type="button" class="ff-link" data-ff="share">نسخ الملخص</button></div></div>`;
  }
  const mounts=[];
  function render(){mounts.forEach(el=>{el.innerHTML=cardHTML()})}
  function lightUpdate(){
    const a=active();
    if(!a){if(tick){clearInterval(tick);tick=null}return}
    if(Date.now()>=a.end){finish(true);return}
    const left=(a.end-Date.now())/1000,p=Math.round((1-left/(a.min*60))*100);
    $$('.ff-time').forEach(e=>e.textContent=fmt(left));$$('.ff-ring').forEach(e=>e.style.setProperty('--p',p));
  }
  function start(){
    const a={start:Date.now(),end:Date.now()+chosen*60000,min:chosen,mode:mode()};
    wr(KEY_A,a);safeLog('بدأت جلسة تركيز '+chosen+' دقيقة');window.dispatchEvent(new CustomEvent('nx:focus',{detail:{state:'start'}}));
    if(!tick)tick=setInterval(lightUpdate,1000);render();
  }
  function finish(done){
    const a=active();if(!a)return;
    localStorage.removeItem(KEY_A);
    const elapsed=Math.min(a.min,Math.round((Date.now()-a.start)/60000));
    const min=done?a.min:elapsed;
    if(min>=1){const all=sessions();all.push({end:Date.now(),min,mode:a.mode,full:!!done});wr(KEY_S,all.slice(-400))}
    if(tick){clearInterval(tick);tick=null}
    safeLog((done?'اكتملت':'أُنهيت')+' جلسة تركيز: '+min+' دقيقة');window.dispatchEvent(new CustomEvent('nx:focus',{detail:{state:done?'done':'stop'}}));
    buzz(done?[200,100,200]:60)
    render();toast(done?'🎉 أحسنت! اكتملت الجلسة وسُجّلت في نشاطك':min>=1?'تم حفظ '+arNum(min)+' دقيقة من التركيز':'الجلسة قصيرة جداً فلم تُسجَّل');
    try{if(typeof renderLogs==='function')renderLogs()}catch{}
  }
  function toast(t){let el=$('#ffToast');if(!el){el=document.createElement('div');el.id='ffToast';el.setAttribute('role','status');document.body.appendChild(el)}el.textContent=t;el.classList.add('show');clearTimeout(toast.t);toast.t=setTimeout(()=>el.classList.remove('show'),3200)}
  function summaryText(){const s=stats();return `ملخص تركيزي الأسبوعي (REVOX STUDIOS)\n• إجمالي الدقائق: ${arNum(s.weekMin)}\n• عدد الجلسات: ${arNum(s.weekCount)}\n• أيام متتالية: ${arNum(s.streak)}\n• تركيز اليوم: ${arNum(s.todayMin)} دقيقة`}
  document.addEventListener('click',e=>{
    const b=e.target.closest&&e.target.closest('[data-ff]');if(!b||!b.closest('.ff-card'))return;
    e.preventDefault();e.stopPropagation();
    const k=b.dataset.ff;
    if(k==='dur'){chosen=Number(b.dataset.n)||25;render()}
    else if(k==='start')start();
    else if(k==='stop')finish(false)
    else if(k==='open')open(MODES[mode()].open);
    else if(k==='goal'){const P=[60,90,120,180,240],i=P.indexOf(goal());const n=P[(i+1)%P.length];wr(KEY_G,n);render();toast('هدف اليوم: '+arNum(n)+' دقيقة')}
    else if(k==='share'){const t=summaryText();(navigator.clipboard&&navigator.clipboard.writeText?navigator.clipboard.writeText(t).then(()=>toast('تم نسخ الملخص'),()=>toast(t)):Promise.reject()).catch(()=>toast(t))}
  },true);
  // Mount into Overview and Workspace.
  function mount(host,before){
    if(!host)return;const el=document.createElement('section');el.className='ff-card';el.setAttribute('aria-label','وضع التركيز الذكي');
    before?host.insertBefore(el,before):host.appendChild(el);mounts.push(el);
  }
  const ov=$('.nx17-view[data-view="overview"]'),ws=$('.nx17-view[data-view="workspace"]');
  if(ov)mount(ov,$('.nx17-metric-grid',ov));
  if(ws)mount(ws,$('#nx17WorkspaceMount',ws));
  document.addEventListener('click',e=>{if(e.target.closest&&e.target.closest('.worktile'))setTimeout(render,60)});
  window.addEventListener('storage',render);
  document.addEventListener('visibilitychange',()=>{if(!document.hidden){const a=active();if(a&&Date.now()>=a.end)finish(true);else{render();if(a&&!tick)tick=setInterval(lightUpdate,1000)}}});
  render();
  const a0=active();if(a0){if(Date.now()>=a0.end)finish(true);else tick=setInterval(lightUpdate,1000)}
  document.addEventListener('visibilitychange',()=>document.body.classList.toggle('nx-hidden',document.hidden));
  window.NEXUS_FOCUS={version:'25.0',stats,render};
  document.documentElement.dataset.nexusFocus='25';
})();
