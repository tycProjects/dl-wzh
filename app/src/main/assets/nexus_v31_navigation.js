/* REVOX STUDIOS V31 — reliable section navigation and active-state tracking.
   Kept separate from the existing REVOX intro and application modules. */
(function(){
  'use strict';
  function boot(){
    const nav=document.querySelector('.nx31-nav');
    if(!nav||nav.dataset.nx31Ready==='1')return;
    nav.dataset.nx31Ready='1';
    const buttons=[...nav.querySelectorAll('[data-nx-nav]')];
    const sections=buttons.map(b=>document.getElementById(b.dataset.nxNav)).filter(Boolean);
    let manualLock=0;
    const setActive=(key)=>{
      buttons.forEach(b=>{
        const active=b.dataset.nxNav===key;
        b.classList.toggle('active',active);
        if(active)b.setAttribute('aria-current','page');
        else b.removeAttribute('aria-current');
      });
    };
    const scrollTo=(id)=>{
      const target=document.getElementById(id);
      if(!target)return;
      manualLock=Date.now()+850;
      setActive(id);
      target.scrollIntoView({behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth',block:'start'});
    };
    nav.addEventListener('click',function(event){
      const button=event.target.closest('button');
      if(!button||!nav.contains(button))return;
      if(button.dataset.nxNav){event.preventDefault();scrollTo(button.dataset.nxNav);return;}
      if(button.dataset.nxNavAction==='settings'){
        event.preventDefault();
        if(window.modules&&typeof window.modules.settings==='function')window.modules.settings();
      }
    });
    if('IntersectionObserver' in window){
      const observer=new IntersectionObserver(entries=>{
        if(Date.now()<manualLock)return;
        const visible=entries.filter(e=>e.isIntersecting).sort((a,b)=>b.intersectionRatio-a.intersectionRatio);
        if(visible[0])setActive(visible[0].target.id);
      },{root:null,rootMargin:'-18% 0px -58% 0px',threshold:[0,.15,.35,.6]});
      sections.forEach(s=>observer.observe(s));
    }else{
      let ticking=false;
      window.addEventListener('scroll',()=>{
        if(ticking)return;ticking=true;
        requestAnimationFrame(()=>{
          ticking=false;
          if(Date.now()<manualLock)return;
          let current='top',best=Infinity;
          sections.forEach(s=>{const d=Math.abs(s.getBoundingClientRect().top-90);if(d<best){best=d;current=s.id;}});
          setActive(current);
        });
      },{passive:true});
    }
    window.addEventListener('nx-modal-close',()=>{
      if(Date.now()<manualLock)return;
      const near=sections.map(s=>({id:s.id,d:Math.abs(s.getBoundingClientRect().top-90)})).sort((a,b)=>a.d-b.d)[0];
      if(near)setActive(near.id);
    });
    setActive('top');
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',boot,{once:true});
  else boot();
})();