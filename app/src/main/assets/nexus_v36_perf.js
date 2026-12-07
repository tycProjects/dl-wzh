/* REVOX STUDIOS V36 — automatic lite mode and animation pause. */
(function(){
'use strict';
const root=document.documentElement;
const low=(navigator.hardwareConcurrency||8)<=4||(navigator.deviceMemory||8)<=3;
let pref=null;try{pref=localStorage.getItem('rx_lite')}catch(e){}
const lite=pref==='1'||(pref!=='0'&&(low||matchMedia('(prefers-reduced-motion: reduce)').matches));
root.classList.toggle('nx-lite',lite);
document.addEventListener('visibilitychange',()=>root.classList.toggle('nx-paused',document.hidden));
window.RX_PERF={lite:()=>root.classList.contains('nx-lite'),set:v=>{try{localStorage.setItem('rx_lite',v?'1':'0')}catch(e){}root.classList.toggle('nx-lite',!!v)}};
})();
