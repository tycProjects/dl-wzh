/* REVOX STUDIOS V26.0 — wires the 3D core into: launch intro, home hero, Command Center (old CSS cube kept as fallback). */
(()=>{
  'use strict';
  const C3=window.NEXUS_CORE3D;if(!C3)return;
  const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
  const reduce=!!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches);
  const modalOpen=()=>{const m=document.getElementById('modal');return !!(m&&m.classList.contains('show'))};
  const mk=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e};

  // ---------- 1) Launch intro (once per session, skippable) ----------
  (function intro(){
    let seen=false;try{seen=sessionStorage.getItem('nx26_intro')==='1';sessionStorage.setItem('nx26_intro','1')}catch{}
    return; /* V30: replaced by REVOX intro */
    const wrap=mk('div','nx26-intro');wrap.setAttribute('aria-hidden','true');
    const cv=mk('canvas','nx26-intro-cv');const t1=mk('div','nx26-intro-t','REVOX STUDIOS'),t2=mk('div','nx26-intro-s','نواة مساحة عملك تعمل الآن');
    wrap.append(cv,t1,t2);document.body.appendChild(wrap);
    const core=C3.create(cv,{intro:true,introDur:1.25,particles:380,dprMax:1.6,auto:true,noInput:true,onfail:()=>wrap.remove()});
    if(!core){wrap.remove();return}
    core.start();
    let done=false;
    const end=()=>{if(done)return;done=true;wrap.classList.add('out');setTimeout(()=>{core.dispose();wrap.remove()},520)};
    wrap.addEventListener('pointerdown',end);setTimeout(end,1900);
  })();

  // ---------- 2) Live core in the home hero ----------
  (function hero(){
    const hero=$('.nx17-welcome');if(!hero)return;
    const react=$('.nx17-reactor',hero);
    const box=mk('div','nx26-hero-core');const cv=mk('canvas');cv.setAttribute('aria-label','نواة ريفوكس ثلاثية الأبعاد — اسحب لتدويرها واضغط لنبضة');cv.setAttribute('role','img');
    const lab=mk('b','nx26-label','RX');box.append(cv,lab);
    react?react.parentNode.insertBefore(box,react):hero.appendChild(box);
    const core=C3.create(cv,{intro:true,introDur:1.4,particles:150,dprMax:1.25,antialias:false,hero:true,onfail:()=>hero.classList.remove('nx26-live')});
    if(!core){box.remove();return}
    hero.classList.add('nx26-live');
    let visible=true;
    if('IntersectionObserver'in window)new IntersectionObserver(es=>{visible=es[0].isIntersecting;sync()},{threshold:.05}).observe(box);
    const sync=()=>{(visible&&!document.hidden&&!modalOpen())?core.start():core.stop()};
    document.addEventListener('visibilitychange',sync);
    new MutationObserver(sync).observe(document.getElementById('modal')||document.body,{attributes:true,attributeFilter:['class']});
    window.addEventListener('hashchange',()=>setTimeout(sync,50));
    sync();
    window.NEXUS_HERO_CORE=core;
  })();

  // ---------- 3) Command Center upgrade ----------
  function upgradeCommandCenter(){
    const root=document.getElementById('v23CommandRoot');if(!root||root.dataset.nx26)return;
    const stage=$('#v23ModelStage',root);if(!stage)return;
    root.dataset.nx26='1';
    const cv=mk('canvas','nx26-stage-cv');cv.setAttribute('aria-hidden','true');
    const hint=mk('div','nx26-hint','اسحب للتدوير · إصبعان للتقريب · اضغط لنبضة · ضغطتان لإعادة الضبط');
    const label=mk('b','nx26-label nx26-label-lg','RX');
    stage.classList.add('nx26');stage.append(cv,label,hint);
    const core=C3.create(cv,{intro:true,introDur:1.3,particles:220,dprMax:1.4,antialias:false,onfail:()=>stage.classList.remove('nx26-on')});
    if(!core){cv.remove();label.remove();hint.remove();stage.classList.remove('nx26');return}
    stage.classList.add('nx26-on');core.start();
    // rewire the existing controls to the new model (old handlers stay for the hidden fallback cube)
    const rl=$('#v23RotateLeft',root),rr=$('#v23RotateRight',root),au=$('#v23AutoRotate',root),rs=$('#v23ResetModel',root);
    let auto=true;
    if(rl)rl.onclick=()=>core.nudge(-1.4);
    if(rr)rr.onclick=()=>core.nudge(1.4);
    if(au){au.textContent='إيقاف الدوران التلقائي';au.onclick=()=>{auto=!auto;core.setAuto(auto);au.textContent=auto?'إيقاف الدوران التلقائي':'تشغيل الدوران التلقائي'}}
    if(rs)rs.onclick=()=>core.reset();
    // extra tools row: palettes, pulse, zoom
    const row=mk('div','nx26-tools');
    const pal=[['ember','عنبر'],['aurora','أورورا'],['rose','وردي']];
    pal.forEach(([k,n],i)=>{const b=mk('button','nx26-sw nx26-sw-'+k+(i===0?' on':''),n);b.type='button';b.onclick=()=>{core.setPalette(k);$$('.nx26-sw',row).forEach(x=>x.classList.toggle('on',x===b));core.pulse()};row.appendChild(b)});
    const pu=mk('button','nx26-act','✦ نبضة');pu.type='button';pu.onclick=()=>core.pulse();
    const zi=mk('button','nx26-act','＋');zi.type='button';zi.setAttribute('aria-label','تقريب');zi.onclick=()=>core.zoomBy(1.2);
    const zo=mk('button','nx26-act','－');zo.type='button';zo.setAttribute('aria-label','تبعيد');zo.onclick=()=>core.zoomBy(1/1.2);
    row.append(pu,zo,zi);
    const ctrl=$('.v23-control-row',root);ctrl?ctrl.parentNode.insertBefore(row,ctrl.nextSibling):stage.parentNode.appendChild(row);
    const kill=()=>{core.dispose()};
    window.addEventListener('nx-modal-close',kill,{once:true});
    // if the modal content is replaced (opening another module) the canvas disconnects -> free the GL context
    const chk=setInterval(()=>{if(!cv.isConnected){clearInterval(chk);kill()}},800);
  }
  const wrap=()=>{
    if(typeof modules!=='object'||typeof modules.commandCenter!=='function'||modules.commandCenter.__nx26)return;
    const orig=modules.commandCenter;
    const fn=function(){const r=orig.apply(this,arguments);try{upgradeCommandCenter()}catch(e){console.error('NX26',e)}return r};
    fn.__nx26=true;modules.commandCenter=fn;
  };
  wrap();
  document.documentElement.dataset.nexusCore3d='26';
})();
