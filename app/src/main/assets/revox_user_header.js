/* REVOX STUDIOS — personalized top-bar name. Local-only; no account data is sent. */
(function(){
  'use strict';
  var NAME_KEY='revox_user_name';
  var ONBOARD_KEY='revox_onboarding_v1';
  function readName(){
    var name='';
    try {
      name=(localStorage.getItem(NAME_KEY)||'').trim();
      if(!name){
        var profile=JSON.parse(localStorage.getItem(ONBOARD_KEY)||'{}');
        name=String(profile.name||'').trim();
        if(name) localStorage.setItem(NAME_KEY,name);
      }
    } catch(e) {}
    return name;
  }
  function render(){
    var el=document.getElementById('revoxTopUserName');
    if(!el) return;
    var name=readName();
    el.textContent=name||'اسم المستخدم';
    el.title=name||'اسم المستخدم';
    el.setAttribute('aria-label',name?'المستخدم '+name:'اسم المستخدم');
  }
  if(document.readyState==='loading') document.addEventListener('DOMContentLoaded',render,{once:true}); else render();
  document.addEventListener('revox-profile-updated',render);
  window.addEventListener('storage',function(e){if(e.key===NAME_KEY||e.key===ONBOARD_KEY)render();});
  window.REVOX_USER_HEADER={refresh:render};
})();
