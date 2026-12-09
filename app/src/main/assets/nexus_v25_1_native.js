/* REVOX STUDIOS V25.1 — WebView-safe dialogs (alert/confirm/prompt) and file downloads. Loaded FIRST. */
(()=>{
  'use strict';
  if(window.__nxNative)return;window.__nxNative=true;
  const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e};
  let lastTarget=null,replaying=false,answers=[],idx=0,askedNew=false;
  document.addEventListener('click',e=>{if(replaying)return;if(e.target&&e.target.closest&&e.target.closest('.nx-dlg-host'))return;const t=e.target&&e.target.closest?e.target.closest('button,a,[role=button],label,.module,.quick,.worktile'):null;if(t)lastTarget=t},true);

  const AR={
    'Delete this note?':'هل تريد حذف هذه الملاحظة؟','Delete this habit and its history?':'هل تريد حذف هذه العادة وسجلها؟','Delete this add-on?':'هل تريد حذف هذه الإضافة؟','Delete project?':'هل تريد حذف المشروع؟','Delete all completed tasks?':'هل تريد حذف كل المهام المكتملة؟','Clear only the activity log?':'هل تريد مسح سجل النشاط فقط؟',
    'This will delete REVOX STUDIOS data stored in this browser. Do you want to continue?':'سيتم حذف بيانات REVOX STUDIOS المخزّنة على هذا الجهاز. هل تريد المتابعة؟','Confirm erasing local REVOX STUDIOS data?':'تأكيد حذف بيانات REVOX STUDIOS المحلية؟','Are you sure? This will erase local REVOX STUDIOS data.':'هل أنت متأكد؟ سيتم حذف بيانات REVOX STUDIOS المحلية.','All REVOX STUDIOS data in this browser will be deleted. Are you sure?':'سيتم حذف كل بيانات REVOX STUDIOS على هذا الجهاز. هل أنت متأكد؟',
    'Reset the safety checklist on this device?':'هل تريد إعادة ضبط قائمة السلامة؟','Add-on name:':'اسم الإضافة:','Add-on description:':'وصف الإضافة:','The backup file is invalid.':'ملف النسخة الاحتياطية غير صالح.',
    'Local project storage limit reached. Export or remove older files.':'تم بلوغ حد تخزين المشاريع. صدّر الملفات القديمة أو احذفها.','Storage full. Export or remove older projects.':'التخزين ممتلئ. صدّر المشاريع القديمة أو احذفها.','Storage full. Export or remove older files.':'التخزين ممتلئ. صدّر الملفات القديمة أو احذفها.',
    'Paste source first.':'الصق الشيفرة أولاً.','NEXUS preview works!':'المعاينة تعمل بنجاح!','Each file must be 1 MB or smaller.':'يجب ألا يتجاوز كل ملف 1 ميغابايت.','Could not read this text file.':'تعذّرت قراءة هذا الملف النصي.','Could not read one or more files.':'تعذّرت قراءة ملف أو أكثر.','Choose no more than 12 files.':'اختر 12 ملفاً كحد أقصى.','Choose a text file smaller than 1 MB.':'اختر ملفاً نصياً أصغر من 1 ميغابايت.','Add source content first.':'أضف محتوى المصدر أولاً.','A project with this name already exists.':'يوجد مشروع بهذا الاسم مسبقاً.',
    'Shizuku could not be opened.':'تعذّر فتح Shizuku.','Open https://shizuku.rikka.app/ in your browser.':'افتح https://shizuku.rikka.app/ في المتصفح.','Could not open Shizuku. Check that it is installed.':'تعذّر فتح Shizuku. تأكد من تثبيته.'
  };
  const tr=m=>{m=String(m??'');return AR[m]||m};
  function overlay(build){
    let host=document.getElementById('nxDlgHost');
    if(!host){host=el('div','nx-dlg-host');host.id='nxDlgHost';(document.body||document.documentElement).appendChild(host)}
    const back=el('div','nx-dlg-back'),box=el('div','nx-dlg');box.setAttribute('role','dialog');box.setAttribute('aria-modal','true');
    back.appendChild(box);host.appendChild(back);
    const close=()=>{back.remove()};
    build(box,close);
    requestAnimationFrame(()=>{const f=box.querySelector('input,textarea,button.nx-ok');f&&f.focus&&f.focus()});
    return close;
  }
  function replay(){
    if(!lastTarget||!lastTarget.isConnected){answers=[];return}
    idx=0;askedNew=false;replaying=true;
    try{lastTarget.click()}catch(e){console.error(e)}finally{replaying=false}
    if(!askedNew)answers=[];
  }
  function ask(kind,msg,def){
    if(replaying&&idx<answers.length)return answers[idx++];
    if(replaying)askedNew=true;
    const fallback=kind==='confirm'?false:null;
    if(!lastTarget){return fallback}
    overlay((box,close)=>{
      box.appendChild(el('p','nx-dlg-msg',tr(msg)));
      let input=null;
      if(kind==='prompt'){input=el('input','nx-dlg-input');input.type='text';input.value=def==null?'':String(def);box.appendChild(input)}
      const row=el('div','nx-dlg-row');
      const cancel=el('button','nx-cancel','إلغاء'),ok=el('button','nx-ok','موافق');cancel.type=ok.type='button';
      cancel.onclick=()=>{close();answers=[]};
      ok.onclick=()=>{const v=kind==='confirm'?true:input.value;close();answers.push(v);replay()};
      if(input)input.addEventListener('keydown',e=>{if(e.key==='Enter'){e.preventDefault();ok.click()}});
      row.append(cancel,ok);box.appendChild(row);
    });
    return fallback;
  }
  window.alert=msg=>{overlay((box,close)=>{box.appendChild(el('p','nx-dlg-msg',tr(msg)));const row=el('div','nx-dlg-row');const ok=el('button','nx-ok','حسناً');ok.type='button';ok.onclick=close;row.appendChild(ok);box.appendChild(row)})};
  window.confirm=msg=>ask('confirm',msg);
  window.prompt=(msg,def)=>ask('prompt',msg,def);

  // ---- Downloads ----
  const blobs=new Map();
  const _create=URL.createObjectURL.bind(URL);
  URL.createObjectURL=o=>{const u=_create(o);if(o instanceof Blob){blobs.set(u,o);if(blobs.size>30)blobs.delete(blobs.keys().next().value)}return u};
  const _click=HTMLAnchorElement.prototype.click;
  const toast=t=>{let x=document.getElementById('nxDlToast');if(!x){x=el('div','nx-dl-toast');x.id='nxDlToast';x.setAttribute('role','status');document.body.appendChild(x)}x.textContent=t;x.classList.add('show');clearTimeout(toast.t);toast.t=setTimeout(()=>x.classList.remove('show'),3600)};
  const sizeText=n=>n<1024?n+' B':n<1048576?(n/1024).toFixed(1)+' KB':(n/1048576).toFixed(2)+' MB';
  function saveNative(name,blob){
    return new Promise(res=>{
      if(!(window.NexusFiles&&typeof window.NexusFiles.saveBase64==='function'))return res(false);
      const r=new FileReader();
      r.onload=()=>{try{const b64=String(r.result).split(',')[1]||'';const out=String(window.NexusFiles.saveBase64(name,blob.type||'application/octet-stream',b64));res(out.startsWith('ok')?out:false)}catch(e){res(false)}};
      r.onerror=()=>res(false);r.readAsDataURL(blob);
    });
  }
  async function handleDownload(name,blob){
    name=(name||'nexus-file').replace(/[\\/:*?"<>|]/g,'_');
    const native=await saveNative(name,blob);
    if(native){toast('✓ تم حفظ الملف في «التنزيلات»: '+name);return}
    const isText=/^text\/|json|xml|javascript|csv/.test(blob.type||'')||/\.(json|txt|csv|md|html|css|js)$/i.test(name);
    overlay((box,close)=>{
      box.appendChild(el('h3','nx-dlg-title','الملف جاهز'));
      box.appendChild(el('p','nx-dlg-msg',name+' · '+sizeText(blob.size)));
      let ta=null;
      if(isText&&blob.size<400000){ta=el('textarea','nx-dlg-text');ta.readOnly=true;ta.value='…';box.appendChild(ta);blob.text().then(t=>{ta.value=t})}
      const row=el('div','nx-dlg-row nx-wrap');
      const mk=(t,fn,c)=>{const b=el('button',c||'',t);b.type='button';b.onclick=fn;row.appendChild(b);return b};
      mk('تنزيل',()=>{const a=document.createElement('a');a.href=_create(blob);a.download=name;a.style.display='none';document.body.appendChild(a);_click.call(a);setTimeout(()=>{a.remove()},1500);toast('بدأ التنزيل — إن لم يظهر فاستخدم «نسخ» أو «مشاركة»')},'nx-ok');
      if(navigator.share&&navigator.canShare&&window.File){try{const f=new File([blob],name,{type:blob.type||'application/octet-stream'});if(navigator.canShare({files:[f]}))mk('مشاركة',()=>{navigator.share({files:[f],title:name}).catch(()=>{})})}catch(_){}}
      if(ta)mk('نسخ النص',()=>{const t=ta.value;(navigator.clipboard&&navigator.clipboard.writeText?navigator.clipboard.writeText(t):Promise.reject()).then(()=>toast('تم النسخ'),()=>{ta.removeAttribute('readonly');ta.select();try{document.execCommand('copy');toast('تم النسخ')}catch(_){toast('حدّد النص وانسخه يدوياً')}ta.setAttribute('readonly','')})});
      mk('إغلاق',close,'nx-cancel');
      box.appendChild(row);
    });
  }
  const resolve=a=>{const href=a.href||'';if(blobs.has(href))return Promise.resolve(blobs.get(href));if(href.startsWith('data:')||href.startsWith('blob:'))return fetch(href).then(r=>r.blob()).catch(()=>null);return Promise.resolve(null)};
  HTMLAnchorElement.prototype.click=function(){
    if(this.hasAttribute('download')){const a=this;resolve(a).then(b=>{if(b)handleDownload(a.getAttribute('download'),b);else _click.call(a)});return}
    return _click.call(this);
  };
  document.addEventListener('click',e=>{const a=e.target&&e.target.closest?e.target.closest('a[download]'):null;if(!a||e.__nx)return;e.preventDefault();a.click()},true);
  window.NEXUS_NATIVE={version:'25.1',handleDownload};
})();
