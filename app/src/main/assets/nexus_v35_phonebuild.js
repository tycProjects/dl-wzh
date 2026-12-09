/* REVOX STUDIOS V39 — native Android project handoff for phone-only APK builds. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s);
const copy=async(txt,btn)=>{
  let ok=false;
  try{await navigator.clipboard.writeText(txt);ok=true}catch(e){try{const t=document.createElement('textarea');t.value=txt;t.style.cssText='position:fixed;opacity:0';document.body.appendChild(t);t.select();ok=document.execCommand('copy');t.remove()}catch(_){}}
  const old=btn.textContent;btn.textContent=ok?'تم النسخ ✓':'تعذّر النسخ';setTimeout(()=>btn.textContent=old,1600);
};
function open(){
  modal('مصنع APK من الهاتف',
  '<div class="toolbox"><h3>مشروع أندرويد حقيقي جاهز</h3><p>أُضيف إلى حزمة V39 مجلد <b>android-phone</b>، وهو مشروع Android Gradle يحتوي على تطبيق WebView محلي ونسخة كاملة من واجهة REVOX داخل assets. هذا هو المشروع الذي تفتحه في بيئة تطوير أندرويد على هاتفك.</p><div class="nx38-row"><span class="chip good">بدون كمبيوتر</span><span class="chip">واجهة محلية</span><span class="chip">APK Debug</span></div></div>'+
  '<div class="toolbox"><h3>خطوات البناء على هاتفك</h3><ol class="hint" style="line-height:2.1;padding-inline-start:22px"><li>فك ضغط حزمة REVOX V39.</li><li>افتح CodeAssist أو Android IDE واختر Import Existing Gradle Project.</li><li>حدد مجلد <b>android-phone</b> الذي يحتوي settings.gradle.</li><li>اسمح بتنزيل Gradle وAndroid SDK عند الطلب؛ هذا مطلوب أول مرة فقط.</li><li>نفّذ <b>:app:assembleDebug</b> أو اختر Build APK.</li><li>ستجد الناتج في <b>app/build/outputs/apk/debug/app-debug.apk</b>.</li></ol></div>'+
  '<div class="toolbox"><h3>مواصفات المشروع</h3><div class="nx38-stats"><div><b>35</b><small>Android SDK</small></div><div><b>17</b><small>JDK</small></div><div><b>39</b><small>Version</small></div></div><p class="hint">لا توجد صلاحية إنترنت في التطبيق نفسه. JavaScript وDOM Storage ومنتقي الملفات مفعّلة لتشغيل الواجهة وأدوات الاستيراد. تنزيل أدوات البناء من الإنترنت في أول إعداد لا يعني أن التطبيق النهائي يحتاج اتصالاً.</p></div>'+
  '<div class="toolbox"><h3>مسار ملف APK</h3><p class="rx-out" dir="ltr">app/build/outputs/apk/debug/app-debug.apk</p><button type="button" class="action" id="pbCopyPath">نسخ مسار APK</button><p class="hint" id="pbNote">هذه حزمة مصدر وليست APK جاهزاً. لم أزعم أن البناء نجح قبل تنفيذه فعلياً على جهاز Android.</p></div>','بناء محلي على الهاتف');
  const m=$('#modal');if(m){m.dataset.tool='phoneBuild';m.dataset.skin='file'}
  const b=$('#pbCopyPath');if(b)b.onclick=()=>copy('app/build/outputs/apk/debug/app-debug.apk',b);
}
function boot(){
  if(typeof modules==='undefined')return;
  modules.phoneBuild=open;
  const v=window.NEXUS_V32;
  if(v&&v.tools){
    const old=v.tools.findIndex(t=>t[0]==='phoneBuild');
    const item=['phoneBuild','📱','dev','مصنع APK من الهاتف','مشروع Android Gradle جاهز للبناء من هاتفك دون كمبيوتر.','بناء محلي'];
    if(old>=0)v.tools[old]=item;else v.tools.splice(16,0,item);
    if(v.render)v.render();
  }
}
if(document.readyState==='complete')setTimeout(boot,1100);else window.addEventListener('load',()=>setTimeout(boot,1100));
})();
