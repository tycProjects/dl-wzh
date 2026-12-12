/* REVOX STUDIOS V47 — adaptive performance and visibility governor. */
(function(){
  'use strict';
  const root=document.documentElement;
  const KEY='revox_v47_performance';
  const cores=Number(navigator.hardwareConcurrency||0);
  const memory=Number(navigator.deviceMemory||0);
  const constrained=(cores>0&&cores<=4)||(memory>0&&memory<=3);
  let preference='auto';
  try { preference=localStorage.getItem(KEY)||'auto'; } catch(_) {}
  const reduced=!!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches);
  function apply(){
    const lite=preference==='lite'||(preference==='auto'&&(constrained||reduced));
    root.classList.toggle('rx-perf-lite',lite);
    root.classList.toggle('rx-page-hidden',document.hidden);
    window.REVOX_PERFORMANCE={mode:preference,lite,cores:cores||null,memory:memory||null};
  }
  document.addEventListener('visibilitychange',apply,{passive:true});
  window.addEventListener('pageshow',apply,{passive:true});
  window.addEventListener('pagehide',()=>root.classList.add('rx-page-hidden'),{passive:true});
  window.REVOX_PERFORMANCE_CONTROL={setMode(mode){if(!['auto','lite','full'].includes(mode))return false;preference=mode;try{localStorage.setItem(KEY,mode)}catch(_){}apply();return true;},getMode(){return preference;}};
  apply();
})();
