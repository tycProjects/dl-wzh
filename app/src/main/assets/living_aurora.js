/* REVOX STUDIOS V12.1 compatible module. */
/* Included in REVOX STUDIOS V12.0 release bundle. */
/* REVOX STUDIOS V11.3 — efficient Living Aurora with reduced-motion support. */
(()=>{
 'use strict';
 const KEY='nx2_living_aurora_v1';
 const defaults={theme:'violet',motion:true,particles:true};
 let state={...defaults};
 try{const saved=JSON.parse(localStorage.getItem(KEY)||'{}');if(saved&&typeof saved==='object'&&!Array.isArray(saved))state={...defaults,...saved};}catch{}
 const root=document.documentElement;
 const motionQuery=window.matchMedia?.('(prefers-reduced-motion: reduce)');
 const systemReduced=()=>!!motionQuery?.matches;
 let clockTimer=null;
 const validTheme=()=>['violet','ocean','sunset','emerald','neon','crimson','ice','gold'].includes(state.theme)?state.theme:'violet';
 const tick=()=>{const now=new Date(),t=document.getElementById('auroraClock'),d=document.getElementById('auroraDate');if(t)t.textContent=now.toLocaleTimeString([],{hour:'2-digit',minute:'2-digit',second:'2-digit'});if(d)d.textContent=now.toLocaleDateString([],{day:'2-digit',month:'short'});};
 const stopClock=()=>{if(clockTimer!==null){clearInterval(clockTimer);clockTimer=null;}};
 const syncClock=()=>{stopClock();if(document.hidden)return;tick();clockTimer=setInterval(tick,1000);};
 const apply=()=>{
  root.dataset.aurora=validTheme();
  const motionEnabled=!!state.motion&&!systemReduced();
  const particlesEnabled=!!state.particles&&!systemReduced();
  document.body.classList.toggle('aurora-static',!motionEnabled);
  document.body.classList.toggle('no-aurora-particles',!particlesEnabled);
  document.querySelectorAll('[data-aurora]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.aurora===validTheme())));
  const m=document.getElementById('auroraMotion'),p=document.getElementById('auroraParticles');
  if(m){m.checked=!!state.motion;m.disabled=systemReduced();m.title=systemReduced()?'Disabled by your device reduced-motion setting':'';}
  if(p){p.checked=!!state.particles;p.disabled=systemReduced();p.title=systemReduced()?'Disabled by your device reduced-motion setting':'';}
  const status=document.getElementById('auroraStatus');if(status)status.textContent=validTheme().replace(/^./,x=>x.toUpperCase())+' · Saved';
 };
 const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(state));}catch{}apply();};
 const ambient=document.createElement('div');ambient.className='ambient a3';ambient.setAttribute('aria-hidden','true');document.body.prepend(ambient);
 // Fewer particles reduce paint/compositing work on lower-powered phones.
 if(!systemReduced())for(let i=0;i<8;i++){const dot=document.createElement('i');dot.className='aurora-particle';dot.setAttribute('aria-hidden','true');dot.style.setProperty('--x',(4+Math.random()*92)+'%');dot.style.setProperty('--dur',(16+Math.random()*18)+'s');dot.style.setProperty('--drift',(-28+Math.random()*56)+'px');dot.style.animationDelay=(-Math.random()*24)+'s';document.body.append(dot);}
 const hero=document.querySelector('.hero');if(hero){const clock=document.createElement('div');clock.className='aurora-clock';clock.innerHTML='<span aria-hidden="true">◷</span><span id="auroraClock">--:--:--</span><span id="auroraDate"></span>';hero.append(clock);syncClock();}
 document.addEventListener('visibilitychange',syncClock);
 if(motionQuery?.addEventListener)motionQuery.addEventListener('change',apply);
 document.querySelectorAll('[data-aurora]').forEach(b=>b.addEventListener('click',()=>{state.theme=b.dataset.aurora;save();}));
 const motion=document.getElementById('auroraMotion'),particles=document.getElementById('auroraParticles');
 if(motion)motion.addEventListener('change',()=>{state.motion=motion.checked;save();});
 if(particles)particles.addEventListener('change',()=>{state.particles=particles.checked;save();});
 const reset=document.getElementById('auroraReset');if(reset)reset.addEventListener('click',()=>{state={...defaults};save();});
 apply();
})();
