/* REVOX STUDIOS V26.0 — wires the Nexus Crystal into Command Center, Home hero, Focus Flow and the launch splash. */
(()=>{
  'use strict';
  const $=(s,r=document)=>r.querySelector(s);
  const ok=()=>window.NX3D&&NX3D.supported;
  const focusActive=()=>{try{return !!JSON.parse(localStorage.getItem('nx2_v25_focus_active'))}catch{return false}};
  const heroInst=[];
  // ----- Home hero crystal (reacts to Focus Flow) -----
  function mountHero(){
    if(!ok())return;
    const host=$('.nx17-reactor');if(!host||host.dataset.nx3d)return;
    const cv=document.createElement('canvas');cv.className='nx3d-hero-canvas';cv.setAttribute('aria-label','بلورة NEXUS التفاعلية — المسها لنبضة');
    host.dataset.nx3d='1';host.classList.add('nx3d');host.appendChild(cv);
    const inst=NX3D.create(cv,{mini:true,energy:focusActive()?1:0,intro:false});
    if(!inst){host.classList.remove('nx3d');cv.remove();return}
    host.classList.add('nx3d-live');heroInst.push(inst);
    cv.addEventListener('nx3d-lost',()=>{host.classList.remove('nx3d-live');cv.remove()});
  }
  window.addEventListener('nx:focus',e=>{
    const s=e.detail&&e.detail.state;
    heroInst.forEach(i=>{if(s==='start'){i.setEnergy(1);i.pulse()}else if(s==='done'){i.burstNow();setTimeout(()=>i.setEnergy(0),2600)}else if(s==='stop'){i.setEnergy(0)}});
  });
  // ----- Command Center -----
  let wrapped=false;
  const wrap=()=>{
    if(wrapped||typeof modules!=='object'||typeof modules.commandCenter!=='function')return;
    wrapped=true;
    const orig=modules.commandCenter;
    const fn=function(){
      orig.apply(this,arguments);
      try{
        const root=document.getElementById('v23CommandRoot');if(!root||!ok())return;
        const stage=root.querySelector('#v23ModelStage');if(!stage)return;
        const cv=document.createElement('canvas');cv.className='nx3d-stage-canvas';cv.setAttribute('aria-hidden','true');stage.appendChild(cv);
        const inst=NX3D.create(cv,{energy:focusActive()?1:0,intro:true});
        if(!inst){cv.remove();return}
        stage.classList.add('nx3d-live');
        const $r=id=>root.querySelector(id);
        const autoBtn=$r('#v23AutoRotate');const lab=()=>{if(autoBtn)autoBtn.textContent=inst.isAuto()?'إيقاف الحركة':'تشغيل الحركة'};lab();
        $r('#v23RotateLeft').onclick=()=>inst.impulse(-2.6,0);
        $r('#v23RotateRight').onclick=()=>inst.impulse(2.6,0);
        if(autoBtn)autoBtn.onclick=()=>{inst.setAuto(!inst.isAuto());lab()};
        $r('#v23ResetModel').onclick=()=>inst.reset();
        const row=$r('.v23-control-row');
        if(row){
          const mk=(t,f)=>{const b=document.createElement('button');b.type='button';b.textContent=t;b.onclick=f;row.appendChild(b);return b};
          mk('✦ نبضة',()=>inst.pulse());
          const eb=mk(inst.getEnergy()>.5?'◐ الوضع البارد':'⚡ وضع الطاقة',()=>{const on=inst.getEnergy()<.5;inst.setEnergy(on?1:0);eb.textContent=on?'◐ الوضع البارد':'⚡ وضع الطاقة';if(on)inst.pulse()});
        }
        // palette swatches + quality + hint
        if(row&&NX3D.palettes){
          const tools=document.createElement('div');tools.className='nx28-tools';
          const hint=document.createElement('p');hint.className='nx28-hint';hint.textContent='اسحب للتدوير · إصبعان للتقريب · اضغط لنبضة · ضغطتان لإعادة الضبط';
          const sw=document.createElement('div');sw.className='nx28-swatches';sw.setAttribute('role','group');sw.setAttribute('aria-label','ألوان المجسم');
          const paint=()=>[...sw.children].forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.p===NX3D.getPalette())));
          Object.entries(NX3D.palettes).forEach(([k,v])=>{const b=document.createElement('button');b.type='button';b.dataset.p=k;b.title=v.n;b.setAttribute('aria-label',v.n);
            const c=a=>'rgb('+a.map(x=>Math.round(x*255)).join(',')+')';b.style.background='linear-gradient(135deg,'+c(v.a)+','+c(v.b)+')';
            b.onclick=()=>{NX3D.setPalette(k);paint();inst.pulse()};sw.appendChild(b)});paint();
          const qn={auto:'الجودة: تلقائية',high:'الجودة: عالية',low:'الجودة: موفّرة'};
          const qb=document.createElement('button');qb.type='button';qb.className='nx28-q';const ql=()=>{qb.textContent=qn[NX3D.getQuality()]};ql();
          qb.onclick=()=>{const o=['auto','high','low'];NX3D.setQuality(o[(o.indexOf(NX3D.getQuality())+1)%3]);ql()};
          tools.append(sw,qb,hint);row.insertAdjacentElement('afterend',tools);
        }
        stage.addEventListener('nx3d-lost',()=>{stage.classList.remove('nx3d-live')});cv.addEventListener('nx3d-lost',()=>{stage.classList.remove('nx3d-live');cv.remove()});
      }catch(e){console.error('NX3D command center',e)}
    };
    fn.__nx3d=true;modules.commandCenter=fn;
  };
  // ----- Launch splash -----
  function splash(){
    return; /* V30: replaced by REVOX intro */
    try{if(sessionStorage.getItem('nx_splash_v26'))return;sessionStorage.setItem('nx_splash_v26','1')}catch{}
    const box=document.createElement('div');box.className='nx-splash';box.setAttribute('aria-hidden','true');
    box.innerHTML='<canvas class="nx-splash-canvas"></canvas><div class="nx-splash-title">REVOX&nbsp;STUDIOS</div><div class="nx-splash-sub">نظام التطوير المستقبلي</div>';
    document.body.appendChild(box);
    const inst=NX3D.create(box.querySelector('canvas'),{energy:0,intro:true});
    if(!inst){box.remove();return}
    setTimeout(()=>inst.burstNow(),950);
    setTimeout(()=>box.classList.add('out'),2150);
    setTimeout(()=>box.remove(),2800);
  }
  const boot=()=>{wrap();mountHero();splash()};
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',()=>setTimeout(boot,0));else setTimeout(boot,0);
  // modules may be defined later by other scripts
  let tries=0;const iv=setInterval(()=>{wrap();mountHero();if(++tries>20)clearInterval(iv)},250);
})();
