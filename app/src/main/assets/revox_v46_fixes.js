/* REVOX STUDIOS V46 — navigation sync, Arabic messages, feedback for empty actions. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s);

/* ---- 1) Android back / history keeps the visible page in sync with the URL hash ---- */
const PAGES=['overview','workspace','projects','build','modules','activity','extensions'];
function syncPage(){
  const h=(location.hash||'').replace('#','')||'overview';
  if(PAGES.indexOf(h)<0)return;
  const a=$('.nx17-view.active');if(a&&a.dataset.view===h)return;
  const b=$('#nx17Shell [data-page="'+h+'"]');if(b){b.click();window.scrollTo(0,0)}
}
window.addEventListener('hashchange',()=>setTimeout(syncPage,0));

/* ---- 2) Arabic text for dialogs and toasts (existing dialogs come from nexus_v25_1_native.js) ---- */
const AR={
'Remove this saved project from REVOX STUDIOS?':'حذف هذا المشروع المحفوظ من REVOX STUDIOS؟','Are you sure? This will erase local REVOX STUDIOS data.':'هل أنت متأكد؟ سيؤدي هذا إلى مسح بيانات REVOX STUDIOS المحلية.',
'Supported data was imported.':'تم استيراد البيانات المدعومة.','The backup file is invalid.':'ملف النسخة الاحتياطية غير صالح.','Confirm erasing local REVOX STUDIOS data?':'تأكيد مسح بيانات REVOX STUDIOS المحلية؟',
'Add-on name:':'اسم الإضافة:','Add-on description:':'وصف الإضافة:','Delete this add-on?':'حذف هذه الإضافة؟','This will delete REVOX STUDIOS data stored in this browser. Do you want to continue?':'سيحذف هذا بيانات REVOX STUDIOS المحفوظة على هذا الجهاز. هل تريد المتابعة؟',
'Clear only the activity log?':'مسح سجل النشاط فقط؟','Delete all completed tasks?':'حذف كل المهام المكتملة؟','Delete this note?':'حذف هذه الملاحظة؟','Delete project?':'حذف المشروع؟','All REVOX STUDIOS data in this browser will be deleted. Are you sure?':'ستُحذف كل بيانات REVOX STUDIOS على هذا الجهاز. هل أنت متأكد؟',
'Delete this habit and its history?':'حذف هذه العادة وسجلها؟','A project with this name already exists.':'يوجد مشروع بهذا الاسم مسبقاً.','Reset the safety checklist on this device?':'إعادة ضبط قائمة السلامة على هذا الجهاز؟','Add source content first.':'أضف محتوى المصدر أولاً.',
'Local project storage limit reached. Export or remove older files.':'بلغ تخزين المشاريع المحلي حدّه. صدّر الملفات القديمة أو احذفها.','Storage full. Export or remove older projects.':'التخزين ممتلئ. صدّر المشاريع القديمة أو احذفها.','Choose a text file smaller than 1 MB.':'اختر ملفاً نصياً أصغر من 1 ميغابايت.',
'Storage full. Export or remove older files.':'التخزين ممتلئ. صدّر الملفات القديمة أو احذفها.','Could not read this text file.':'تعذّرت قراءة هذا الملف النصي.','Paste source first.':'الصق المصدر أولاً.','Choose no more than 12 files.':'اختر 12 ملفاً كحدّ أقصى.',
'Each file must be 1 MB or smaller.':'يجب ألا يتجاوز كل ملف 1 ميغابايت.','Could not read one or more files.':'تعذّرت قراءة ملف أو أكثر.','Could not open Shizuku. Check that it is installed.':'تعذّر فتح Shizuku. تأكد من تثبيته.','Shizuku could not be opened.':'تعذّر فتح Shizuku.',
'Save failed. Storage may be full or unavailable.':'فشل الحفظ. قد تكون المساحة ممتلئة أو غير متاحة.','An unexpected error occurred. Details were logged to the console.':'حدث خطأ غير متوقع. سُجّلت التفاصيل في سجل التشغيل.','Could not complete the operation. Check the file or try again.':'تعذّر إكمال العملية. تحقق من الملف أو حاول مجدداً.',
'Appearance saved':'تم حفظ المظهر','Enter a project name first':'اكتب اسم المشروع أولاً','This add-on already exists':'هذه الإضافة موجودة مسبقاً','Enter Add-on name':'اكتب اسم الإضافة','That add-on name is already in use':'اسم الإضافة مستخدم مسبقاً','Settings saved':'تم حفظ الإعدادات',
'Color palette applied':'تم تطبيق لوحة الألوان','Backup exceeds the 5 MB limit':'النسخة الاحتياطية تتجاوز حد 5 ميغابايت','The log is already empty':'السجل فارغ مسبقاً','Activity log cleared':'تم مسح سجل النشاط','Enter Add-on name first':'اكتب اسم الإضافة أولاً',
'Unable to Save: Not enough storage space.':'تعذّر الحفظ: لا توجد مساحة تخزين كافية.','Backup exceeds 5MB':'النسخة تتجاوز 5 ميغابايت','Backup exceeds 10MB':'النسخة تتجاوز 10 ميغابايت','Import failed: The file is damaged or incompatible. New data was not applied.':'فشل الاستيراد: الملف تالف أو غير متوافق. لم تُطبَّق بيانات جديدة.',
'Enter a task before adding it':'اكتب مهمة قبل إضافتها','There are no completed tasks':'لا توجد مهام مكتملة','Enter a title or content':'اكتب عنواناً أو محتوى','Enter Game name':'اكتب اسم اللعبة','This game already exists':'هذه اللعبة موجودة مسبقاً','Enter a duration between 1 and 1440 minutes':'أدخل مدة بين 1 و1440 دقيقة',
'Enter Project name':'اكتب اسم المشروع','The editor is empty':'المحرر فارغ','Could not calculate the hash in this runtime':'تعذّر حساب البصمة في هذه البيئة','Session complete! Well done.':'اكتملت الجلسة! أحسنت.','Appearance changed':'تم تغيير المظهر','Animation settings updated':'تم تحديث إعدادات الحركة',
'Interface size changed':'تم تغيير حجم الواجهة','Backup created':'تم إنشاء النسخة الاحتياطية','Data cleared':'تم مسح البيانات','Session complete!':'اكتملت الجلسة!','Pause the timer before changing modes':'أوقف المؤقت قبل تغيير الوضع','Enter a habit name':'اكتب اسم العادة','This habit already exists':'هذه العادة موجودة مسبقاً',
'Completed Reset workspace data reset':'تمت إعادة ضبط بيانات مساحة العمل','Completed Add shortcut':'تمت إضافة الاختصار'};
const tr=m=>{
  if(typeof m!=='string')return m;const t=m.trim();if(AR[t])return AR[t];
  let x=t.match(/^Imported (\d+) items successfully$/);if(x)return 'تم استيراد '+x[1]+' عنصراً بنجاح';
  x=t.match(/^Import failed:\s*(.*)$/);if(x)return 'فشل الاستيراد'+(x[1]?': '+(AR[x[1].trim()]||x[1]):'');
  return m;
};
const TOAST=new Set(['Appearance saved','Enter a project name first','This add-on already exists','Enter Add-on name','That add-on name is already in use','Settings saved','Color palette applied','The log is already empty','Activity log cleared','Enter Add-on name first','Enter a task before adding it','There are no completed tasks','Enter a title or content','Enter Game name','This game already exists','Enter a duration between 1 and 1440 minutes','Enter Project name','The editor is empty','Session complete! Well done.','Appearance changed','Animation settings updated','Interface size changed','Backup created','Data cleared','Session complete!','Pause the timer before changing modes','Enter a habit name','This habit already exists','Completed Reset workspace data reset','Completed Add shortcut','Supported data was imported.']);
function toast(msg,type){
  if(typeof window.notify==='function'){window.notify(tr(String(msg)),type);return}
  let n=$('#nxToast');if(!n){n=document.createElement('div');n.id='nxToast';n.className='nx-toast';document.body.appendChild(n)}
  n.textContent=tr(String(msg));n.classList.add('show');clearTimeout(toast.t);toast.t=setTimeout(()=>n.classList.remove('show'),2800);
}
function hookToast(){
  const n=$('#nxToast');if(!n||n.__rx46)return;n.__rx46=true;
  new MutationObserver(()=>{const t=n.textContent.trim(),a=tr(t);if(a!==t)n.textContent=a}).observe(n,{childList:true,characterData:true,subtree:true});
}
hookToast();new MutationObserver(hookToast).observe(document.body,{childList:true});
const oAlert=window.alert,oConfirm=window.confirm,oPrompt=window.prompt;
window.alert=function(m){const k=String(m).trim();if(TOAST.has(k)){toast(m);return}return oAlert.call(window,tr(String(m)))};
window.confirm=function(m){return oConfirm.call(window,tr(String(m)))};
window.prompt=function(m,d){return oPrompt.call(window,tr(String(m)),d)};

/* ---- 3) actions that silently did nothing now explain why ---- */
document.addEventListener('click',e=>{
  const b=e.target.closest&&e.target.closest('button');if(!b)return;
  const id=b.id,empty=sel=>{const el=$(sel);return el&&!String(el.value||el.textContent||'').trim()};
  if(id==='nxPulseAdd'&&empty('#nxPulseInput'))toast('اكتب هدفاً صغيراً أولاً');
  else if(id==='wbProjectAdd'&&empty('#wbProjectName'))toast('اكتب اسم المشروع أولاً');
  else if(id==='nx16FixDownload'&&empty('#nx16FixOutput'))toast('لا توجد نتيجة للتنزيل. حلّل مصدراً وطبّق الإصلاحات أولاً');
  else if(id==='cbSwap'&&(!$('#cbOut')||/^(النتيجة تظهر هنا|اكتب نصاً أولاً|تعذّر)/.test($('#cbOut').textContent.trim())))toast('لا توجد نتيجة لاستخدامها كمُدخل');
  else if(b.classList.contains('primary')&&b.textContent.trim()==='تنفيذ'&&empty('#nxTerminalInput'))toast('اكتب أمراً أولاً. جرّب help لعرض الأوامر');
  else if(b.textContent.trim()==='زر رئيسي'&&b.closest('#modalBody'))toast('هذا زر تجريبي لمعاينة اللون المختار');
},true);

/* ---- 4) title stays clean ---- */
const fixTitle=()=>{if(document.title!=='REVOX STUDIOS')document.title='REVOX STUDIOS'};
fixTitle();setTimeout(fixTitle,1500);setTimeout(fixTitle,4000);
window.RX_FIX={syncPage,tr,toast};
})();
