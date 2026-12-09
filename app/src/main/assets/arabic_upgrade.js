/* REVOX STUDIOS V21.0 — Arabic localization layer. Runs fully offline. */
(()=>{
'use strict';
const P={
'Smart Workspace':'مساحة عمل ذكية','Search':'بحث','Help Center':'مركز المساعدة','Settings':'الإعدادات',
'REVOX CORE READY · LOCAL':'نواة ريفوكس جاهزة · محلي','Command':'مركز','Center':'القيادة',
'Command Center':'مركز القيادة','Your digital workspace — tools, projects, games, files, and ideas in one place.':'مساحتك الرقمية — أدوات ومشاريع وألعاب وملفات وأفكار في مكان واحد.',
'Open Workspace':'فتح مساحة العمل','All Tools':'كل الأدوات','NEXUS LOCAL CORE':'النواة المحلية لريفوكس',
'Private Workspace':'مساحة عمل خاصة','OFFLINE MODE':'وضع عدم الاتصال','Cloud services':'الخدمات السحابية',
'Disabled':'معطّلة','Google SDKs':'مكتبات Google','Removed':'تمت الإزالة','Storage':'التخزين',
'Local only':'محلي فقط','Network calls':'اتصالات الشبكة','None':'لا يوجد',
'REVOX STUDIOS works without cloud accounts, remote AI gateways, analytics, or Google service connections. Your workspace data stays on this device.':'يعمل REVOX STUDIOS دون حسابات سحابية أو بوابات ذكاء اصطناعي بعيدة أو تحليلات أو اتصالات بخدمات Google. تبقى بيانات مساحة العمل على هذا الجهاز.',
'Back up your workspace from Data Vault before changing or reinstalling the app. Local data is not synced between devices.':'أنشئ نسخة احتياطية من خزنة البيانات قبل تغيير التطبيق أو إعادة تثبيته. لا تتم مزامنة البيانات المحلية بين الأجهزة.',
'LIVING AURORA':'الشفق التفاعلي','Visual Theme Studio':'استوديو المظهر','Aurora active':'الشفق نشط',
'Shape the atmosphere of your workspace. Your choice is saved on this device.':'خصّص أجواء مساحة العمل. يتم حفظ اختيارك على هذا الجهاز.',
'Cosmic Violet':'بنفسجي كوني','Deep Ocean':'أعماق المحيط','Neon Sunset':'غروب نيون','Emerald Pulse':'نبض زمردي',
'Neon Matrix':'مصفوفة نيون','Crimson Drive':'اندفاع قرمزي','Arctic Ice':'جليد قطبي','Solar Gold':'ذهب شمسي',
'Violet · Cyan':'بنفسجي · سماوي','Blue · Aqua':'أزرق · مائي','Rose · Amber':'وردي · كهرماني',
'Green · Teal':'أخضر · فيروزي','Lime · Electric Blue':'ليموني · أزرق كهربائي','Red · Magenta':'أحمر · أرجواني',
'Ice Blue · Silver':'أزرق جليدي · فضي','Gold · Orange':'ذهبي · برتقالي','Ambient motion':'حركة الخلفية',
'Floating particles':'جزيئات عائمة','Reset appearance':'إعادة ضبط المظهر','System Status':'حالة النظام',
'Stable':'مستقر','Modules':'الوحدات','Saved Locally':'محفوظ محلياً','LIVING WORKSPACE':'مساحة العمل التفاعلية',
'Live Workspace':'مساحة العمل المباشرة','Adapts to You':'تتكيف معك','Development':'التطوير','Code & Projects':'البرمجة والمشاريع',
'Gaming':'الألعاب','Sessions & Performance':'الجلسات والأداء','Files':'الملفات','Organize & Inspect':'تنظيم وفحص',
'Creative':'الإبداع','Notes & Ideas':'الملاحظات والأفكار','Developer mode active: project shortcuts and Code Lab are ready.':'وضع المطور نشط: اختصارات المشاريع ومختبر البرمجة جاهزان.',
'Notes':'ملاحظات','Secret Room':'الغرفة السرية','Tasks':'المهام','Your Stats':'إحصاءاتك',
'ADVANCED MODULES':'الوحدات المتقدمة','Tool Studio':'استوديو الأدوات','NEXUS CYBER LAB':'مختبر ريفوكس للأمن السيبراني',
'Offline XSS output-encoding, SQL parameterization, and API security lessons.':'دروس محلية حول ترميز مخرجات XSS ومعلمات SQL وأمان واجهات API.',
'Defensive Security Training':'تدريب الأمن الدفاعي','APK Studio':'استوديو APK',
'Basic APK file checks, pre-install compatibility checklist, and project tracking.':'فحوصات أساسية لملفات APK وقائمة توافق قبل التثبيت ومتابعة المشاريع.',
'App Studio':'استوديو التطبيقات','Shizuku Bridge':'جسر Shizuku','Check Shizuku installation, service status, and NEXUS permission state.':'تحقق من تثبيت Shizuku وحالة الخدمة والأذونات داخل NEXUS.',
'Android Integration':'تكامل أندرويد','Jailbreak & Root Lab':'مختبر Root وJailbreak',
'Read-only device overview, Root vs Jailbreak guide, and safety checklist.':'نظرة عامة للقراءة فقط على الجهاز ودليل Root مقابل Jailbreak وقائمة أمان.',
'Device Security':'أمان الجهاز','Terminal X':'المحطة X','Educational terminal with safe local information commands.':'طرفية تعليمية بأوامر معلومات محلية وآمنة.',
'Command Lab':'مختبر الأوامر','Core Scanner':'فاحص النواة',
'Check local storage, browser capabilities, backup support, and workspace data structure.':'افحص التخزين المحلي وإمكانات المتصفح ودعم النسخ الاحتياطي وبنية بيانات مساحة العمل.',
'Read-only Workspace Diagnostics':'تشخيص مساحة العمل للقراءة فقط','Game Center':'مركز الألعاب',
'Game library, session history, goals, and performance notes.':'مكتبة الألعاب وسجل الجلسات والأهداف وملاحظات الأداء.',
'File Intelligence':'ذكاء الملفات','File explorer, details, classification, and checklist.':'مستكشف الملفات والتفاصيل والتصنيف وقائمة التحقق.',
'Code Lab':'مختبر البرمجة','Experimental HTML/CSS/JS editor with preview and saved snippets.':'محرر HTML وCSS وJavaScript مع معاينة ومقاطع محفوظة.',
'Addon Forge':'مصنع الإضافات','Manage add-ons and personal shortcuts in your workspace.':'إدارة الإضافات والاختصارات الشخصية في مساحة العمل.',
'Arcade Lab':'مختبر الألعاب المصغّرة','Lightweight memory and speed challenges with points and achievements.':'تحديات خفيفة للذاكرة والسرعة مع نقاط وإنجازات.',
'Challenge Lab':'مختبر التحديات','Mission Control':'مركز المهام','Daily missions, experience points, and locally saved progress.':'مهام يومية ونقاط خبرة وتقدم محفوظ محلياً.',
'ACTIVITY TIMELINE':'الخط الزمني للنشاط','Activity Log':'سجل النشاط','Clear Log':'مسح السجل',
'EXPANSION BAY':'منطقة التوسعة','Add-on System':'نظام الإضافات','Customizable':'قابل للتخصيص',
'Create internal shortcuts for your tools and projects. Add-ons are organizational and do not install external programs.':'أنشئ اختصارات داخلية لأدواتك ومشاريعك. الإضافات للتنظيم ولا تثبّت برامج خارجية.',
'Add-on or shortcut name':'اسم الإضافة أو الاختصار','Short description':'وصف مختصر',
'PERSONAL DASHBOARD':'لوحة التحكم الشخصية','Personal Dashboard':'لوحة التحكم الشخصية',
'Completed Tasks':'المهام المكتملة','Projects':'المشاريع','Gaming Sessions':'جلسات اللعب',
'Privacy Policy':'سياسة الخصوصية','Home':'الرئيسية','Tools':'الأدوات','Workspace':'مساحة العمل','Activity':'النشاط',
'NEXUS MODULE':'وحدة ريفوكس','No activity recorded yet.':'لا توجد أنشطة مسجلة بعد.',
'Project name':'اسم المشروع','In development':'قيد التطوير','Ready for testing':'جاهز للاختبار','On hold':'مؤجل',
'＋ Add Project':'＋ إضافة مشروع','Your Projects':'مشاريعك','Build Checklist':'قائمة التحقق للبناء',
'Set the package name':'تحديد اسم الحزمة','Review permissions and avoid unnecessary requests':'مراجعة الأذونات وتجنب الطلبات غير الضرورية',
'Test the interface on different screen sizes':'اختبار الواجهة على أحجام شاشات مختلفة',
'Test offline mode, if available':'اختبار وضع عدم الاتصال إن توفر','Save a backup':'حفظ نسخة احتياطية',
'Try installing on a test device':'جرّب التثبيت على جهاز اختبار','Terminal X v2.0':'المحطة X v2.0',
'Local educational simulation — it does not run system commands or connect externally.':'محاكاة تعليمية محلية — لا تنفذ أوامر النظام ولا تتصل بخدمات خارجية.',
'Type help to see available commands.':'اكتب help لعرض الأوامر المتاحة.','Run':'تنفيذ','Unknown command. Type help.':'أمر غير معروف. اكتب help.',
'Game Library':'مكتبة الألعاب','Game name':'اسم اللعبة','Genre / notes':'النوع / ملاحظات','Add to Library':'إضافة إلى المكتبة',
'Log a Gaming Session':'تسجيل جلسة لعب','Duration (e.g. 45 minutes)':'المدة (مثلاً 45 دقيقة)',
'FPS notes, settings, or what you want to improve':'ملاحظات FPS أو الإعدادات أو ما تريد تحسينه',
'File Type Guide':'دليل أنواع الملفات','Choose multiple files':'اختر عدة ملفات',
'HTML/CSS/JS Editor':'محرر HTML وCSS وJavaScript','Preview':'معاينة','Save as Snippet':'حفظ كمقطع برمجي',
'Saved Snippets':'المقاطع البرمجية المحفوظة','Local-only privacy':'الخصوصية المحلية',
'Data and backups':'البيانات والنسخ الاحتياطية','Network behavior':'سلوك الشبكة',
'Export JSON report':'تصدير تقرير JSON','Clear local events':'مسح الأحداث المحلية',
'Refresh status':'تحديث الحالة','Online':'متصل','Offline':'غير متصل',
'Checking device network':'جارٍ فحص شبكة الجهاز','Waiting for a local status read':'بانتظار قراءة الحالة المحلية',
'Connection observations':'ملاحظات الاتصال','Recent network events':'أحداث الشبكة الأخيرة',
'Security guidance':'إرشادات الأمان','No observations recorded yet.':'لا توجد ملاحظات مسجلة بعد.',
'No local events yet.':'لا توجد أحداث محلية بعد.','Pending':'قيد الانتظار','Ready':'جاهز','Limited':'محدود',
'Platform':'المنصة','Transport':'وسيلة الاتصال','Validated internet':'اتصال إنترنت موثّق','Metered':'محدود البيانات',
'VPN':'الشبكة الخاصة VPN','Browser connection':'اتصال المتصفح','Estimated downlink':'سرعة التنزيل التقديرية',
'Estimated latency':'زمن الاستجابة التقديري','Not exposed':'غير متاح للعرض','Active':'نشط',
'Not detected':'لم يتم رصده','Yes':'نعم','No':'لا',
'Privacy Center':'مركز الخصوصية','Local-only privacy':'الخصوصية المحلية',
'Welcome to your workspace':'مرحباً بك في مساحة العمل','Quick guides':'أدلة سريعة',
'Personalize:':'التخصيص:','Protect your data:':'حماية بياناتك:','Stay organized:':'حافظ على تنظيمك:',
'Learn safely:':'تعلّم بأمان:','Understand limitations:':'اعرف الحدود:',
'Open a useful tool':'افتح أداة مفيدة','Settings & Backup':'الإعدادات والنسخ الاحتياطي',
'Focus Timer':'مؤقت التركيز','Task Matrix':'مصفوفة المهام','Search for a tool or feature...':'ابحث عن أداة أو ميزة...',
'No results found.':'لم يتم العثور على نتائج.','Focus Reactor':'مفاعل التركيز',
'Memory Studio':'استوديو الذاكرة','Habit Matrix':'مصفوفة العادات','Network Guard':'حارس الشبكة',
'Connection Monitor':'مراقبة الاتصال','Live connection status':'حالة الاتصال المباشرة',
'Enable local change monitoring':'تفعيل مراقبة التغييرات محلياً',
'No notable connection conditions detected by the available indicators.':'لم تُكتشف ظروف اتصال ملحوظة وفق المؤشرات المتاحة.',
'Device reports no active internet connection.':'يفيد الجهاز بعدم وجود اتصال إنترنت نشط.',
'Android does not currently validate internet access on the active network.':'لا يؤكد أندرويد حالياً توفر الإنترنت على الشبكة النشطة.',
'The active connection may be metered; watch data usage.':'قد يكون الاتصال الحالي محدود البيانات؛ راقب الاستهلاك.',
'A VPN transport is active. This is informational, not a threat verdict.':'اتصال VPN نشط. هذه معلومة وليست حكماً بوجود تهديد.',
'Native Android details are unavailable; showing browser-level information only.':'تفاصيل أندرويد الأصلية غير متاحة؛ يتم عرض معلومات المتصفح فقط.',
'Read-only diagnostics. This module does not scan devices, intercept traffic, collect passwords, or reveal Wi-Fi names/IP addresses.':'تشخيص للقراءة فقط. لا تفحص هذه الوحدة الأجهزة ولا تعترض حركة المرور ولا تجمع كلمات المرور أو تكشف أسماء شبكات Wi-Fi وعناوين IP.',
'Use HTTPS websites and keep Android updated.':'استخدم مواقع HTTPS وحافظ على تحديث أندرويد.',
'A VPN indicator only means a VPN transport is active; it is not proof of danger.':'مؤشر VPN يعني أن اتصال VPN نشط فقط، ولا يثبت وجود خطر.',
'Metered networks may have data limits; avoid unknown captive portals.':'قد تفرض الشبكات المحدودة سقفاً للبيانات؛ تجنب بوابات الدخول المجهولة.',
'This tool cannot determine whether a Wi-Fi network is trustworthy or detect attackers on the network.':'لا تستطيع هذه الأداة تحديد مدى موثوقية شبكة Wi-Fi أو اكتشاف المهاجمين عليها.',
'Network state changed: ':'تغيرت حالة الشبكة: ','Browser reports internet restored':'يفيد المتصفح بعودة الإنترنت',
'Browser reports connection lost':'يفيد المتصفح بانقطاع الاتصال','Browser connection characteristics changed':'تغيرت خصائص اتصال المتصفح',
'Android network status read locally':'تمت قراءة حالة شبكة أندرويد محلياً','Browser network status':'حالة شبكة المتصفح',
'Internet appears available':'يبدو أن الإنترنت متاح','No internet connection':'لا يوجد اتصال بالإنترنت',
'Clear local events':'مسح الأحداث المحلية','Refresh status':'تحديث الحالة',
'Added APK project: ':'تمت إضافة مشروع APK: ','Added game: ':'تمت إضافة لعبة: ',
'Exported Network Guard report':'تم تصدير تقرير حارس الشبكة','Refreshed Network Guard diagnostics':'تم تحديث تشخيص حارس الشبكة',
'Cleared Network Guard event history':'تم مسح سجل أحداث الشبكة',
};
const W={
'Open':'فتح','Close':'إغلاق','Save':'حفظ','Delete':'حذف','Edit':'تعديل','Add':'إضافة','Create':'إنشاء',
'Cancel':'إلغاء','Back':'رجوع','Next':'التالي','Done':'تم','Complete':'إكمال','Completed':'مكتمل',
'Search':'بحث','Settings':'الإعدادات','Help':'مساعدة','Status':'الحالة','Name':'الاسم','Title':'العنوان',
'Description':'الوصف','Date':'التاريخ','Time':'الوقت','Type':'النوع','Size':'الحجم','Files':'الملفات',
'Project':'مشروع','Projects':'المشاريع','Task':'مهمة','Tasks':'المهام','Note':'ملاحظة','Notes':'ملاحظات',
'History':'السجل','Progress':'التقدم','Export':'تصدير','Import':'استيراد','Backup':'نسخة احتياطية',
'Restore':'استعادة','Clear':'مسح','Reset':'إعادة ضبط','Refresh':'تحديث','Start':'بدء','Stop':'إيقاف',
'Pause':'إيقاف مؤقت','Resume':'استئناف','Run':'تشغيل','Scan':'فحص','Ready':'جاهز','Loading':'جارٍ التحميل',
'Error':'خطأ','Success':'نجاح','Warning':'تحذير','Information':'معلومات','Local':'محلي','Offline':'غير متصل',
'Online':'متصل','Active':'نشط','Inactive':'غير نشط','Available':'متاح','Unavailable':'غير متاح',
'Unknown':'غير معروف','Found':'تم العثور عليه','Not found':'غير موجود','Enabled':'مفعّل','Disabled':'معطّل',
'Yes':'نعم','No':'لا','Today':'اليوم','Yesterday':'أمس','Daily':'يومي','Weekly':'أسبوعي',
'minutes':'دقائق','minute':'دقيقة','hours':'ساعات','hour':'ساعة','days':'أيام','day':'يوم',
'Completed Tasks':'المهام المكتملة','Projects':'المشاريع','modules':'وحدات','Module':'وحدة',
'modules':'وحدات','Workspace':'مساحة العمل','Dashboard':'لوحة التحكم','Privacy':'الخصوصية',
'Security':'الأمان','Network':'الشبكة','Device':'الجهاز','Storage':'التخزين','Battery':'البطارية',
'Memory':'الذاكرة','Performance':'الأداء','Developer':'المطور','Development':'التطوير',
'Learning':'التعلم','Course':'دورة','Lesson':'درس','Quiz':'اختبار','Score':'النتيجة',
'Continue':'متابعة','Check answer':'تحقق من الإجابة','Correct':'صحيح','Try again':'حاول مجدداً'
};
const skip=n=>!!(n&&n.closest('input,textarea,select,option,code,pre,.terminal,.codearea,iframe,[contenteditable="true"],script,style'));
function translate(s){
 if(P[s]) return P[s];
 let out=s;
 const keys=Object.keys(P).sort((a,b)=>b.length-a.length);
 for(const k of keys){if(k.length>3&&out.includes(k))out=out.split(k).join(P[k]);}
 if(window.RX_PHRASES&&window.RX_PHRASES.map[s])return window.RX_PHRASES.map[s];
 if(/^[A-Za-z]+(?:-[A-Za-z]+)+:?$/.test(s))return s;
 const words=Object.keys(W).sort((a,b)=>b.length-a.length);
 let cand=out;
 for(const k of words){cand=cand.replace(new RegExp('(^|[^A-Za-z])'+k.replace(/[.*+?^${}()|[\\]\\\\]/g,'\\$&')+'(?=$|[^A-Za-z])','g'),(m,p)=>p+W[k]);}
 // Accept word-by-word translation only when nothing English is left over; otherwise keep the text clean instead of mixed.
 const TECH=/HTML|CSS|JSON|XML|APK|ZIP|SDK|API|URL|HTTPS?|VPN|GPS|USB|RAM|CPU|SHA|HEX|REVOX|STUDIOS|JavaScript|Kotlin|Gradle|Android|Google|Play|Shizuku|Root|Jailbreak|WebView|Wi-?Fi|Chrome|Linux|Base64|Mbps|GB|MB|KB|AMOLED/g;
 return /[A-Za-z]{3,}/.test(cand.replace(TECH,''))?out:cand;
}
function walk(node){
 if(node.nodeType===Node.TEXT_NODE){
  if(skip(node.parentElement))return;
  const old=node.nodeValue;if(!old||!/[A-Za-z]{2}/.test(old))return;
  const trimmed=old.trim();if(!trimmed)return;
  const next=translate(trimmed);
  if(next!==trimmed)node.nodeValue=old.replace(trimmed,next);
 } else if(node.nodeType===Node.ELEMENT_NODE){
  if(skip(node))return;
  for(const a of ['placeholder','title','aria-label','alt']){
   const v=node.getAttribute(a);if(v){const t=translate(v);if(t!==v)node.setAttribute(a,t);}
  }
  for(const child of [...node.childNodes])walk(child);
 }
}
document.documentElement.lang='ar';document.documentElement.dir='rtl';
walk(document.body);
let _q=[],_s=false;
const observer=new MutationObserver(records=>{
 for(const r of records){if(r.type==='childList')r.addedNodes.forEach(n=>_q.push(n));else if(r.type==='characterData')_q.push(r.target);}
 if(_s)return;_s=true;
 requestAnimationFrame(()=>{_s=false;const q=_q;_q=[];for(const n of q){if(n.isConnected)walk(n);}});
});
observer.observe(document.body,{subtree:true,childList:true,characterData:true});
window.NEXUS_ARABIC={version:'21.0',language:'ar',direction:'rtl'};
})();
