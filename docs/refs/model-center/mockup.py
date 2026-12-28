import os,json
R='/mnt/user-data/outputs/artifacts/197f308f-0138-4ac6-b831-5ce10d4b1654/project/';os.makedirs(R,exist_ok=True)
BTN='min-height:44px;padding:0 14px;border-radius:14px;font:700 13px Cairo;cursor:pointer;'
def get(): return f'<button style="{BTN}background:#E6D8C5;color:#29241F;border:0">تنزيل</button>'
def ok(t='جاهز ✓'): return f'<button style="{BTN}background:none;color:#7FD1C1;border:1px solid #2A2A2A">{t}</button>'
def row(n,d,b): return f'<div style="display:flex;align-items:center;gap:10px;padding:8px 14px;border-top:1px solid #222"><div style="flex:1"><div style="font-size:15px;font-weight:700">{n}</div><div style="font-size:12px;color:#A89F93">{d}</div></div>{b}</div>'
def group(t,s,rows): return f'<div style="background:#0E0E0E;border:1px solid #2A2A2A;border-radius:20px;overflow:hidden"><div style="display:flex;justify-content:space-between;padding:12px 14px"><h2 style="margin:0;font-size:14px;color:#E6D8C5">{t}</h2><span style="font-size:12px;color:#A89F93">{s}</span></div>{"".join(rows)}</div>'
def chips(c): return '<div style="display:flex;gap:8px">'+''.join(f'<button style="{BTN}'+('background:#E6D8C5;color:#29241F;border:0' if i==0 else 'background:#161616;color:#F5F0E7;border:1px solid #2A2A2A')+f'">{x}</button>' for i,x in enumerate(c))+'</div>'
def page(title,sub,body):
    return ('<!doctype html>\n<html lang="ar">\n<head>\n<meta charset="utf-8">\n<title>'+title+'</title>\n<script src="./support.js"></script>\n</head>\n<body>\n<x-dc>\n<helmet><link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Cairo:wght@400;700&display=swap"><style>body{margin:0}</style></helmet>\n'
    f'<div dir="rtl" style="width:390px;height:844px;box-sizing:border-box;padding:24px 16px;background:#000;color:#F5F0E7;font-family:Cairo,sans-serif;display:flex;flex-direction:column;gap:12px;overflow:hidden"><div><h1 style="margin:0;font-size:24px">{title}</h1><div style="font-size:13px;color:#A89F93">{sub}</div></div>{body}</div>\n'
    '</x-dc>\n<script type="text/x-dc" data-dc-script data-props=\'{"$preview":{"width":390,"height":844}}\'>\nclass Component extends DCLogic { renderVals(){ return {}; } }\n</script>\n</body>\n</html>\n')
def card(n,t,d,s,c): return f'<button style="display:flex;align-items:center;gap:12px;text-align:right;padding:14px;background:#0E0E0E;border:1px solid #2A2A2A;border-radius:20px;color:#F5F0E7;font-family:Cairo;cursor:pointer"><span style="width:40px;height:40px;border-radius:12px;background:#E6D8C5;color:#29241F;font-weight:700;font-size:18px;line-height:40px;text-align:center">{n}</span><span style="flex:1"><b style="display:block;font-size:16px">{t}</b><span style="font-size:12px;color:#A89F93">{d}</span></span><span style="font-size:12px;color:{c}">{s}</span></button>'
G='#7FD1C1';M='#E8B66B';N='#A89F93'
main=page('مركز الموديلات','مترتب بخطوات الشغل: اسمع ← ترجم ← انطق',
 '<input aria-label="بحث" placeholder="دوّر على لغة أو صوت أو أداة" style="min-height:46px;border-radius:14px;border:1px solid #2A2A2A;background:#161616;color:#F5F0E7;padding:0 14px;font:14px Cairo">'
 +card('١','السمع (تفريغ الكلام)','حزم اللغات ومحركات التفريغ','جاهز',G)+card('٢','الترجمة','موديلات الترجمة من غير نت','ناقص لغة',M)+card('٣','الدبلجة (النطق)','الأصوات: مصري، فصحى، أونلاين','جاهز',G)
 +card('+','أدوات الصوت','فصل الموسيقى، تحديد المتكلمين','اختياري',N)+card('+','قراءة وصورة','قراءة النص من الشاشة، فحص الصور','اختياري',N)+card('⚙','أساسيات البرنامج','ملفات ومكتبات وخطوط','جاهز',G)
 +'<div style="margin-top:auto;display:flex;justify-content:space-between;padding:12px 14px;border-radius:16px;background:#161616;font-size:13px"><span>المساحة المستخدمة: [الحجم]</span><span style="color:#E6D8C5">إدارة ومسح</span></div>')
dub=page('٣ · الدبلجة','الأصوات متقسمة على حسب اللهجة',chips(['الكل','اللي عندي','أوفلاين'])
 +group('مصري','أوفلاين',[row('KemeTone','صوت مصري',get()),row('Nabra في الميكس','تحت التجربة',get())])
 +group('عربي فصحى','أوفلاين',[row('Piper — كريم','راجل',ok()),row('Piper — Miro و Dii','أصوات تانية',get()),row('nipponjo','أصوات متعددة',ok()),row('Tiny-Voca','خفيف',get())])
 +group('أونلاين','محتاج نت ومفتاح',[row('Gemini TTS','أصوات جيميناي',ok('المفتاح ✓'))]))
asr=page('١ · السمع','اختار المحرك، وبعدين لغاتك',chips(['تليجرام','Whisper','النظام'])
 +group('لغاتي','اللي نزلته',[row('العربية','حزمة تليجرام',ok()),row('الإنجليزية','ومعاها الإسباني والإيطالي والبرتغالي',ok())])
 +group('مقترحة','',[row('اليابانية','حزمة تليجرام',get())])
 +group('كل اللغات','بالمنطقة',[row('أوروبا','',ok('فتح ‹')),row('آسيا','',ok('فتح ‹')),row('الشرق الأوسط وأفريقيا','',ok('فتح ‹'))])
 +group('مشترك','بيتنزل مرة',[row('كشف الصمت واللغة','لازم لتليجرام',ok())]))
F=[('Main.dc.html',main),('Ears.dc.html',asr),('Dub.dc.html',dub)]
b={}
for i,(n,h) in enumerate(F):
    open(R+n,'w').write(h); b[n]={"x":i*470,"y":0,"w":390,"h":844}
json.dump({"v":3,"createdOnFiles":{"v":1,"at":"2026-12-28T07:40:00Z"},"title":"مركز الموديلات الجديد — Joyboy","launch":{"view":"canvas"},"pages":[],"boards":b,"order":[n for n,_ in F],"notes":{},"designSystems":[]},open(R+'canvas.json','w'),ensure_ascii=False)
