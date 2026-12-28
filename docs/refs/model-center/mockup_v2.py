import json,re
R='/mnt/user-data/outputs/artifacts/197f308f-0138-4ac6-b831-5ce10d4b1654/project/'
s=open(R+'Main.dc.html',encoding='utf-8').read()
def get(): return '<button style="min-height:44px;padding:0 14px;border-radius:14px;font:700 13px Cairo;background:#E6D8C5;color:#29241F;border:0;cursor:pointer">تنزيل</button>'
OK='<span style="font-size:13px;color:#7FD1C1;padding:0 6px">جاهز ✓</span>'
def row(n,d,ready): return f'<div style="display:flex;align-items:center;gap:10px;min-height:56px;padding:0 14px;border-top:1px solid #222"><div style="flex:1"><div style="font-size:15px;font-weight:700">{n}</div><div style="font-size:12px;color:#A89F93">{d}</div></div>{OK if ready else get()}</div>'
def sub(t): return f'<div style="padding:8px 14px 4px;border-top:1px solid #222;font-size:12px;font-weight:700;color:#E6D8C5">{t}</div>'
def card(t,d,state,color,body,op=''): return f'<details name="mc" {op} style="background:#0E0E0E;border:1px solid #2A2A2A;border-radius:20px;overflow:hidden;flex:none"><summary style="display:flex;align-items:center;gap:10px;min-height:66px;padding:0 14px;cursor:pointer;list-style:none"><span style="flex:1"><b style="display:block;font-size:16px">{t}</b><span style="font-size:12px;color:#A89F93">{d}</span></span><span style="font-size:13px;font-weight:700;color:{color}">{state}</span><span aria-hidden="true" style="color:#A89F93">⌄</span></summary>{"".join(body)}</details>'
G='#7FD1C1';M='#E8B66B'
cards=[
 card('لغات السمع','العربية · الإنجليزية','','#A89F93',[sub('اللي متحمّل'),row('العربية','حزمة تليجرام',1),row('الإنجليزية','ومعاها الإسباني والإيطالي والبرتغالي',1),sub('لغات تانية'),row('اليابانية','حزمة تليجرام',0)]),
 card('لغات الترجمة','العربية · الإنجليزية','','#A89F93',[row('العربية','ترجمة من غير نت',1),row('الإنجليزية','ترجمة من غير نت',1),row('الفرنسية','ترجمة من غير نت',0)]),
 card('الدبلجة','الأصوات','2 من 5',M,[sub('مصري'),row('KemeTone','صوت مصري',0),sub('فصحى'),row('Piper — كريم','راجل',1),row('Piper — Miro و Dii','أصوات تانية',0),row('nipponjo','أصوات متعددة',1),row('Tiny-Voca','خفيف',0)],'open'),
 card('أدوات الصوت','فصل الموسيقى والمتكلمين','1 من 3',M,[row('فصل الصوت عن الموسيقى','للدبلجة',1),row('تحديد المتكلمين','مين بيتكلم',0),row('راجل ولا ست','نوع الصوت',0)]),
 card('قراءة وصورة','من الشاشة والصور','0 من 2',M,[row('قراءة النص من الشاشة','OCR',0),row('فحص الصور','للمحتوى المحمي',0)]),
 card('أساسيات البرنامج','ملفات ومكتبات وخطوط','3 من 3',G,[row('الملفات','أول تشغيل',1),row('المكتبات','أول تشغيل',1),row('الخطوط','شكل الترجمة',1)])]
head='<div><h1 style="margin:0;font-size:24px">مركز الموديلات</h1><div style="font-size:13px;color:#A89F93">دوس على الكارت يفتح ويقفل</div></div>'
new=head+''.join(cards)
a=s.index('<div><h1'); b=s.index('</div>\n</x-dc>')
s=s[:a]+new+s[b:]
s=s.replace('overflow:hidden">'+'<div><h1','overflow:auto"><div><h1').replace('<style>body{margin:0}</style>','<style>body{margin:0}summary::-webkit-details-marker{display:none}</style>')
open(R+'Main.dc.html','w',encoding='utf-8').write(s)
j=json.load(open(R+'canvas.json',encoding='utf-8'))
j['boards']={'Main.dc.html':{**j['boards']['Main.dc.html'],'is_interactive':True}}; j['order']=['Main.dc.html']
json.dump(j,open(R+'canvas.json','w'),ensure_ascii=False)
