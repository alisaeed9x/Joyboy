import re,json
P='app/src/main/java/com/tttt/subtitler/'
M=open(P+'Main.kt',encoding='utf8').read().split('\n'); S=open(P+'Settings.kt',encoding='utf8').read()
nm=lambda t:t.replace('${EngineRegistry.nm}','جيميناي').replace('\\n',' ').replace('\\"','"').strip()
Q=r'"((?:[^"\\]|\\.)*)"'
H=lambda t:['h',t]; B=lambda *a:[['b',x] for x in a]; C=lambda *a:['c',list(a)]; T=lambda *a:[['t',x,0] for x in a]; I=lambda x:['i',x]; N=lambda x:['n',x]
R=lambda x,lo,hi,v,u:['r',x,lo,hi,v,u]
V={'langs':['مصري','فصحى'],'styles':['تلقائي','حرفي','عائلي'],'toneDegrees':['خفيفة','متوسطة','شديدة'],'ytQ':['أعلى جودة','2160p','1440p','1080p','720p','480p','360p','240p','144p']}
def parse(a,b):
    out=[]
    for l in M[a:b]:
        l=re.split(r'\s+//\s',l)[0]
        for m in re.finditer(r'ui\.(section|switchRow|button|slider|text|chips)\(\s*(listOf\([^()]*(?:\$\{[^}]*\}[^()]*)*\)|\w+|)',l):
            k=m[1]; rest=l[m.start():]
            if k=='chips':
                a0=m[2]; o=[nm(x) for x in re.findall(Q,a0)] if a0.startswith('listOf') else V.get(a0)
                if o:
                    c=C(*o); p=re.search(r'Cfg\.put\("(\w+)",\s*it\)',rest.split('ui.',2)[1])
                    if p: c.append(p[1])
                    out.append(c)
                continue
            s=re.match(r'ui\.\w+\(\s*'+Q,rest)
            if not s: continue
            t=nm(s[1]); tail=rest[s.end():]
            if k=='section': out.append(H(t))
            elif k=='switchRow':
                x=['t',t,int(bool(re.match(r'[^{]*(,\s*true\)|!= "0"|, "1"\))',tail)))]; p=re.search(r'\{\s*(?:\w+\s*->\s*)?Cfg\.put\("(\w+)",\s*if \(\w+\) "([01])" else "[01]"\)',tail.split('ui.')[0])
                if p: x+=[p[1],int(p[2]=='0')]
                out.append(x)
            elif k=='button': out+=B(t.rstrip(': '))
            elif k=='text' and len(t)>25 and not t.endswith((':',' ')): out.append(N(t))
            elif k=='text' and t.endswith(':'): out.append(N(t))
            elif k=='slider':
                d=re.search(r'Cfg\.int\("\w+",\s*(\d+)\).*?,\s*(\d+),\s*(\d+),\s*"([^"]*)"',tail)
                if d:
                    x=R(t,int(d[2]),int(d[3]),int(d[1]),d[4]); p=re.search(r'Cfg\.put\("(\w+)",\s*it\.toString\(\)\)',tail.split('ui.')[0])
                    if p: x.append(p[1])
                    out.append(x)
    return out
idx={m[1]:i for i,l in enumerate(M) for m in [re.match(r'\s*tab\("(\w+)"',l)] if m}
idx["music"]=next(i for i in range(487,493) if "ui.section" in M[i] or "music" in M[i]); order=sorted(idx,key=idx.get); tabs={k:parse(idx[k],idx[order[n+1]] if n+1<len(order) else 632+1) for n,k in enumerate(order)}
tabs['youtube']=parse(253,289)
g=tabs['general']
g+= [H('⏱ التقطيع والتنقيح'),I('عدد المقاطع اللي بتترجم قدّام مكان التشغيل')]
tabs['player']+=[N('جودة الصوت المُرسَل للـ AI'),C('⚡ سريع','🎚 نورمال','📉 توفير داتا')]
tabs['players']=[H('المشغّل الافتراضي (يوتيوب · المتصفح · الملفات · التحميلات)'),C('Joyboy','يوتيوب'),*B('🔤 شكل الترجمة وأنيميشنها — مشترك لكل المشغّلات','↩ رجّع الأماكن الافتراضية')]
tabs['keys']=[H('🔑 كل المفاتيح'),I('مفاتيح Gemini (مفتاح في كل سطر)'),I('مفاتيح احتياطية (مفتاح في كل سطر)'),I('مفاتيح إضافية (بتتضاف للأساسية)'),*B('❓ إزاي أجيب مفتاح Gemini؟ (وألصقه)','🏎 اختبر سرعة رد الـ AI (كل مفتاح × كل موديل)','📊 إحصائية الاستهلاك والكوتة')]
tabs['engines']=[H('👁 الوضع البصري'),N('الترجمة من صورة الشاشة (الهاردسب والجمل المطبوعة).'),C('⚡ تلقائي مع كل فيديو','✋ يدوي (بريسيتس / زرار 👁)'),R('المسافة اللي الوضع البصري بيفحصها قدّام مكان التشغيل',30,900,180,'ث'),H('🔊 الوضع الصوتي'),N('التفريغ والترجمة من الصوت. كل محرك بموديلاته وإعداداته.'),H('🤖 الموديل والسرعة'),I('الموديل (اكتب يدوي أو اختار)'),*B('🔄 جلب كل الموديلات من جوجل واختيار واحد','📝 البرومبتات (شوف · انسخ · عدّل · استبدل)'),H('🔀 الوضع الهجين'),N('محركات بتجمع الصوت والصورة مع بعض.')]
tabs['browser']=[H('🌐 المتصفح'),N('إعدادات المتصفح: الصفحة الرئيسية · محرك البحث · الحماية · المواقع · التنزيلات.'),*B('⚙ كل إعدادات المتصفح','🔒 الخصوصية والمواقع','⬇ إعدادات التنزيل','🍪 امسح الكوكيز وبيانات المواقع')]
tabs['more']+=parse(378,385)
tabs['appearance']+=[N('📱 أزرار الشريط السفلي: رتّب الأزرار أو شيل منها (+ «المزيد» دايمًا آخر واحد).'),*B('↺ رجّع شريط الأدوات للافتراضي'),N('🧩 بلاطات «المزيد»: رتّب أو أخفِ أي بلاطة.'),*B('↺ رجّع «المزيد» للافتراضي'),N('🚪 صفحة البداية'),C('يوتيوب (الرئيسية)','اشتراكات يوتيوب','يوتيوب (أنا)','الفيديوهات - الافتراضي','المتصفح','الموسيقى','الإعدادات')]
SS=''.join(open(f,encoding='utf8').read() for f in __import__('glob').glob(P+'SubStyle*.kt'))
fonts=re.findall(r'FontOpt\("[^"]+",\s*"([^"]+)"',SS); anims=re.findall(r'\b(?:Anim\w*|Entrance\w*|Opt)\("[^"]+",\s*"([^"]+)"',SS)
W=lambda t,d=0:['t',t,d]
look=[H('🔤 الخط والحجم'),R('حجم النص',60,200,100,'%'),N('خط الترجمة (كل الـ 22 خط متضمنين)'),C(*fonts),N('نمط الخط'),C('يحاكي الأصلي','عريض','رشيق','عامي'),
 H('✨ الأنيميشن'),N('أنيميشن ظهور الترجمة'),C(*(anims or ['افتراضي'])),R('سرعة الأنيميشن',50,600,250,'ms'),
 H('🎨 العرض والألوان'),N('وضع العرض:'),C('ترجمة فقط','ترجمة فوق + أصلي تحت','إنجليزي + عربي','نص أصلي فقط','أصلي فوق + ترجمة تحت'),W('نص أبيض عادي بحجم ثابت (بدون تلوين الأسماء وكلمة التأكيد والتكبير التلقائي)'),W('لون نص موحّد'),['k',['#FFFFFF','#FFE600','#00CFFF','#A8FF3E','#FF9F1C']],W('الجملة الطويلة على سطرين فوق بعض',1),W('إخفاء الخلفية'),R('غمقان الخلفية (0 = شفافة)',0,100,45,'%'),R('نعومة حواف الخلفية (blur) — 0 = بدون',0,20,0,'')]
i=next(n for n,x in enumerate(tabs['look']) if x[0]=='h' and x[1].startswith('🔘'))
j=max(n for n,x in enumerate(tabs['look']) if x[0]=='h' and x[1].startswith('🔘'))
tabs['look']=look+tabs['look'][j:]
print('fonts',len(fonts),'anims',anims[:40])
def after(h,items,tab='general'):
    a=tabs[tab]; i=next(n for n,x in enumerate(a) if x[0]=='h' and h in x[1]); a[i+1:i+1]=items
after('خطة الترجمة',[N('المحفوظ لزرار «▶ ترجمة» — ولو مفيش بيسألك كل مرة.'),*B('⚙ طريقة الترجمة (نفس زرار ⚙ في المشغّل)')])
after('اللغة الأساسية',[C(*['العربية', 'English', 'Français', 'Español', 'Deutsch', 'Türkçe', 'हिन्दी', '한국어', '日本語', '中文'])]); after('مسرد',[I('مسرد مصطلحات ثابت (كل سطر: الكلمة = ترجمتها)')])
i=next(n for n,x in enumerate(g) if x[0]=='n' and x[1].startswith('الشدة')); g.insert(i+1,C('خفيفة','متوسطة','شديدة'))
i=next(n for n,x in enumerate(g) if x[1]=='⏱ التقطيع والتنقيح'); g.insert(i+1,I('روابط m3u8: عدد الباتشات اللي بتتحمّل مقدّمًا'))
j=max(n for n,x in enumerate(g) if x[0]=='h' and x[1]=='⏱ التقطيع والتنقيح'); moved=g[j+1]; del g[j:j+2]; g.insert(i+1,moved)
tabs['player'].insert(-1,I('رقم مسار الصوت (لو الفيديو فيه أكتر من لغة)'))
# صفوف «إعدادات إضافية»
have={x[1] for v in tabs.values() for x in v if x[0] in 'tr'}
for m in re.finditer(r'R\("(\w+)",\s*"\w+",\s*'+Q+r',\s*"(\w+)"(?:,\s*(\d+))?(?:,\s*(\d+),\s*(\d+),\s*"([^"]*)")?',S):
    tb,t,k,d,lo,hi,u=m.groups(); t=nm(t)
    if tb not in tabs or t in have or 'inline = true' in S[m.end():S.find('\n',m.end())]: continue
    if not any(x==H('🧩 إعدادات إضافية') for x in tabs[tb]): tabs[tb].append(H('🧩 إعدادات إضافية'))
    tabs[tb].append(R(t,int(lo),int(hi),int(d),u)+([m[1]] if 'int' == k and ', 1000)' not in S[m.end():m.end()+20] else []) if k=='int' else I(t) if k=='txt' else ['t',t,int(d or 0),m[1],0])
meta=[(m[1],m[2],nm(m[3])) for m in re.finditer(r'Sec\("(\w+)",\s*"([^"]+)",\s*"([^"]*(?:\$\{[^}]*\}[^"]*)*)"',S)]
for k in tabs:
    if k!='browser' and tabs[k]: tabs[k]+=B('رجّع الافتراضي')
pages={k:{'t':l,'i':tabs.get(k,[])} for k,l,_ in meta}
pages['root']={'t':'⚙️ الإعدادات','i':[['g',k,l,s] for k,l,s in meta]}
def sub(k,t,items): pages[k]={'t':t,'i':items}
sub('lib','📚 مكتبة الترجمات',[C('الكل','جاري','ناقصة','مكتملة'),C('↕ الأحدث','↕ الاسم','↕ النسبة'),N('مفيش ترجمات لسه'),*B('⏸ إيقاف مؤقت','▶ استئناف','⚡ ابدأ دلوقتي')])
sub('logs','🗂 سجل اللوجات',[I('🔍 دوّر باسم الفيديو'),*B('📄 اللوج العام','📋 نسخ اللوج العام','🗑 مسح كل السجل')])
sub('ir','📡 ريموت IR',[*B('📚 ريموتاتي','🛰 ريسيفر ساتلايت'),H('الماركات الشهيرة'),*B('ماركات تانية','كل الماركات')])
sub('tv','📺 وضع TV',[['t','📺 وضع TV شغّال دايمًا',0]])
sub('set','🎛 تركيباتي',[H('الأجزاء'),N('التفريغ والترجمة · مترجم التفريغ · صوت الدبلجة · التشكيل · تحديد المتكلمين · بصمة الصوت · فصل صوت الكلام'),C('سحابي','على الموبايل','من غير'),*B('⬇ نزّل الناقص'),I('اسم التركيبة'),*B('💾 احفظ الحالية','استخدمها','امسحها')])
sub('models','📦 مركز الموديلات',[N('قايمة الموديلات بتتقري من المتجر وقت التشغيل.'),*B('⬇ تنزيل','⏸ إيقاف','▶ استكمال','⬆ حدّث','▶ جرّب','🔁 إعادة تحميل','🗑 حذف')])
sub('push','📤 إرسال التحديث للتلفزيون',B('📤 ابعت التحديث دلوقتي'))
sub('design','🎨 التصميم',[C('⚙ النظام','☀️ فاتح','🌙 داكن'),C('كلاسيك','ماتيريال')])
pages['mr']={'t':'المزيد','i':[H('الأقسام'),['g','lib','📚 مكتبة الترجمات',''],['g','logs','🗂 سجل اللوجات',''],H('تحكم وريموت'),['g','ir','📡 ريموت IR',''],['g','tv','📺 وضع TV',''],H('النظام والتحديث'),['g','set','🎛 تركيباتي',''],['g','models','📦 مركز الموديلات',''],['g','update','🔄 مركز التحديث',''],['g','push','📤 إرسال التحديث للتلفزيون',''],['g','design','🎨 التصميم',''],['g','root','⚙️ الإعدادات','']]}
html='''<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>إعدادات Joyboy</title><style>
:root{--bg:#F5F0E7;--card:#fffaf2;--s:#E6D8C5;--ink:#29241F;--mut:#75695D;--a:#8B6B50;--l:#d7c8b5}.dk{--bg:#000;--card:#0e0e0e;--s:#161616;--ink:#f3efe8;--mut:#a8a29a;--a:#E6D8C5;--l:#2a2a2a}
body{margin:0;background:var(--bg);color:var(--ink);font:14px/1.6 system-ui,sans-serif;transition:background .3s;overflow-x:hidden}main,header{max-width:440px;margin:auto;padding:0 14px}main{padding-bottom:90px}
header{position:sticky;top:0;background:var(--bg);z-index:2;display:flex;gap:10px;align-items:center;padding-block:10px}h1{flex:1;font-size:21px;margin:0}h2{font-size:15px;color:var(--a);margin:20px 4px 8px}
button,input,textarea{font:inherit;color:var(--ink)}button{border:0;background:var(--s);border-radius:14px;padding:9px 14px;cursor:pointer;transition:transform .25s cubic-bezier(.3,1.8,.5,1),background .2s}button:active{transform:scale(.94)}
.row{display:flex;gap:12px;align-items:center;background:var(--card);border-radius:18px;padding:11px 12px;margin-bottom:8px}.row div{flex:1}.row small{display:block;color:var(--mut);font-size:11.5px}
.ic{width:42px;height:42px;flex:none;border-radius:14px;background:var(--s);display:grid;place-items:center;box-shadow:-2px 3px 0 var(--a),-4px 6px 12px #0003}
.tg{width:54px;height:30px;flex:none;padding:0;background:var(--l);position:relative;direction:ltr;border-radius:11px}.tg:after{content:"";position:absolute;top:3px;left:3px;width:24px;height:24px;border-radius:8px;background:var(--card);box-shadow:-2px 2px 0 var(--a);transition:.45s cubic-bezier(.45,0,.2,1.4)}.tg.on{background:#38B9A7}.tg.on:after{left:27px}
.chips{display:flex;flex-wrap:wrap;gap:8px;margin:6px 0 12px}.chips .on{background:var(--a);color:var(--bg);box-shadow:-2px 3px 0 #38B9A7}.act{display:block;width:100%;margin-bottom:8px;text-align:start}
textarea,input:not([type]){box-sizing:border-box;width:100%;background:var(--card);border:1px solid var(--l);border-radius:14px;padding:10px;margin-bottom:8px}input[type=range]{width:100%;accent-color:#38B9A7}p{color:var(--mut);font-size:12px;margin:4px}
.toast{position:fixed;bottom:20px;left:30px;right:30px;max-width:360px;margin:auto;background:var(--ink);color:var(--bg);border-radius:14px;padding:10px;text-align:center;opacity:0;transform:translateY(20px);transition:.3s;pointer-events:none}.toast.on{opacity:1;transform:none}
header{height:58px}h1{font-weight:850}.row,.act{border:1px solid var(--l);box-shadow:0 8px 24px #4b382012}.ic{box-shadow:none}.tg:after{box-shadow:0 2px 5px #0004}.chips .on{box-shadow:none}header button{width:42px;height:42px;border:1px solid var(--l);padding:0}
@media(prefers-reduced-motion:reduce){*{transition:none!important}}</style>
<header><button id="bk" aria-label="رجوع">›</button><h1></h1><button id="th" aria-label="الوضع">🌙</button></header><main><input id="q" placeholder="🔎 ابحث عن أي إعداد…"><div id="v"></div></main><div class="toast"></div><script>
const P=__D__,$=s=>document.querySelector(s),E=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e},st=['root'],keep={};
const anim=d=>matchMedia('(prefers-reduced-motion:reduce)').matches||$('#v').animate([{transform:`translateX(${d*40}px)`,opacity:0},{transform:'none',opacity:1}],{duration:230,easing:'ease-out'});
function toast(t){const e=$('.toast');e.textContent=t+' (تجربة)';e.classList.add('on');clearTimeout(e.t);e.t=setTimeout(()=>e.classList.remove('on'),1400)}
const A=window.Android,cur=()=>st.at(-1),get=k=>A&&k?A.get(k):'';
function item(x,key){const[k,t]=x;let e;
if(A){const linked=(k==='t'&&x[3])||(k==='r'&&x[6])||(k==='c'&&x[2]);if(!linked&&'tcrbik'.includes(k)){e=E('button','act',(k==='c'?t.join(' / '):k==='k'?'ألوان الترجمة':t)+' ‹');e.onclick=()=>A.open(cur());return e}
if(k==='t'){const g=get(x[3]);keep[key]=g===''?x[2]:(g==='1')!==!!x[4]?1:0}
if(k==='r'){const g=get(x[6]);if(g!=='')keep[key]=+g}
if(k==='c'){const i=t.indexOf(get(x[2]));keep[key]=i<0?0:i}}
if(k==='g'){const[,id,l,s]=x,i=l.indexOf(' ');e=E('div','row');const d=E('div');d.append(E('b','',l.slice(i+1)));if(s)d.append(E('small','',s));e.append(E('span','ic',l.slice(0,i)),d,E('span','','‹'));e.tabIndex=0;e.onclick=()=>A&&cur()==='mr'&&id!=='root'?A.more(l.slice(i+1)):go(id);e.onkeydown=v=>v.key==='Enter'&&go(id)}
else if(k==='h')e=E('h2','',t);else if(k==='n')e=E('p','',t);
else if(k==='t'){e=E('div','row');const d=E('div','',t),b=E('button','tg'+((keep[key]??x[2])?' on':''));b.setAttribute('aria-label',t);b.onclick=()=>{keep[key]=b.classList.toggle('on')?1:0;A?.set(x[3],!!keep[key]!==!!x[4]?'1':'0');navigator.vibrate?.(10)};e.append(d,b)}
else if(k==='c'){e=E('div','chips');t.forEach((o,i)=>{const b=E('button',i===(keep[key]??0)?'on':'',o);b.onclick=()=>{keep[key]=i;A?.set(x[2],o);[...e.children].forEach(c=>c.classList.toggle('on',c===b))};e.append(b)})}
else if(k==='r'){const[,,lo,hi,v,u]=x;e=E('div','row');const d=E('div'),b=E('b','',(keep[key]??v)+' '+u),r=E('input');r.type='range';r.min=lo;r.max=hi;r.value=keep[key]??v;r.oninput=()=>{keep[key]=+r.value;A?.set(x[6],r.value);b.textContent=r.value+' '+u};d.append(E('span','',t+' '),b,r);e.append(d)}
else if(k==='k'){e=E('div','chips');t.forEach((o,i)=>{const b=E('button',i===(keep[key]??0)?'on':'',' ');b.style.cssText='width:40px;height:40px;background:'+o+';border:2px solid var(--l)';b.setAttribute('aria-label',o);b.onclick=()=>{keep[key]=i;[...e.children].forEach(c=>c.classList.toggle('on',c===b))};e.append(b)})}
else if(k==='i'){e=E(t.includes('سطر')?'textarea':'input');e.placeholder=t;e.value=keep[key]||'';e.oninput=()=>keep[key]=e.value}
else{e=E('button','act',t);e.onclick=()=>toast(t)}return e}
function draw(){const id=st.at(-1),q=$('#q').value.trim(),v=$('#v');v.textContent='';$('h1').textContent=P[id].t;$('#bk').style.visibility=st.length>1?'visible':'hidden';$('#q').hidden=id!=='root';
if(id==='root'&&q){let n=0;for(const[k,p]of Object.entries(P))p.i.forEach((x,i)=>{if('tr'.includes(x[0])&&x[1].includes(q)&&n<30){n++;v.append(E('p','',p.t),item(x,k+i))}});if(!n)v.append(E('p','','مفيش إعداد مطابق — جرّب كلمة تانية'));return}
P[id].i.forEach((x,i)=>v.append(item(x,id+i)));if(id==='root'){const m=E('button','act','⋯ افتح «المزيد»');m.onclick=()=>go('mr');v.prepend(m)}}
function go(id){st.push(id);draw();scrollTo(0,0);anim(-1)}function back(){if(st.length<2)return false;st.pop();draw();anim(1);return true}
$('#bk').onclick=back;$('#q').oninput=draw;$('#th').onclick=e=>e.target.textContent=document.documentElement.classList.toggle('dk')?'☀️':'🌙';
let sx,sy;addEventListener('touchstart',e=>{sx=e.target.closest('input,textarea')?null:e.touches[0].clientX;sy=e.touches[0].clientY},{passive:true});addEventListener('touchend',e=>{if(sx==null)return;const c=e.changedTouches[0];if(sx-c.clientX>80&&Math.abs(c.clientY-sy)<60)back()});
if(A){st.splice(0,1,'mr');if(A.dark())$('#th').click()}draw();</script></html>'''
open('app/src/main/assets/ui/joyboy.html','w',encoding='utf8').write(html.replace('__D__',json.dumps(pages,ensure_ascii=False).replace('</','<\\/')))
for k,v in pages.items(): print(k,sum(x[0] in 'trcbi' for x in v['i']),end='; ')
