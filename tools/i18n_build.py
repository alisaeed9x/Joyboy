# يترجم كل نصوص الواجهة العربي لإنجليزي ويحفظها في assets/i18n_en.json (المترجم يدويًا بيفضل زي ما هو)
import os,re,json,time,urllib.request,urllib.parse
OUT='app/src/main/assets/i18n_en.json'
AR=re.compile('[\u0621-\u064a]')
def lits(s):
    i,n=0,len(s)
    while i<n:
        if s.startswith('//',i): j=s.find('\n',i); i=n if j<0 else j; continue
        if s.startswith('/*',i): j=s.find('*/',i+2); i=n if j<0 else j+2; continue
        if s.startswith('"""',i): j=s.find('"""',i+3); j=n if j<0 else j; yield s[i+3:j]; i=j+3; continue
        if s[i]=="'":
            m=re.match(r"'(\\u[0-9a-fA-F]{4}|\\.|[^\\'])'",s[i:i+9]); i+=len(m[0]) if m else 1; continue
        if s[i]=='"':
            j,d,b=i+1,0,''
            while j<n:
                if s[j]=='\\': b+=s[j:j+2]; j+=2; continue
                if not d and s[j]=='"': break
                if s.startswith('${',j): d+=1; b+='${'; j+=2; continue
                if d and s[j]=='{': d+=1
                if d and s[j]=='}': d-=1
                b+=s[j]; j+=1
            yield b; i=j+1; continue
        i+=1
def norm(k):
    k=re.sub(r'\$\{(?:[^{}]|\{[^{}]*\})*\}|\$[A-Za-z_]\w*','{}',k)
    return re.sub(r'\\u([0-9a-fA-F]{4})|\\(.)',lambda m: chr(int(m[1],16)) if m[1] else {'n':'\n','t':'\t'}.get(m[2],m[2]),k)
D=json.load(open(OUT,encoding='utf-8'))
todo={}
for d,_,fs in os.walk('app/src/main/java'):
    for f in fs:
        if f.endswith('.kt') and 'Prompt' not in f:
            for k in lits(open(os.path.join(d,f),encoding='utf-8').read()):
                k=norm(k)
                if AR.search(k) and len(k)<=1000 and k not in D: todo[k]=1
todo=list(todo); print('todo',len(todo))
def gt(t):
    u='https://translate.googleapis.com/translate_a/single?client=gtx&sl=ar&tl=en&dt=t'
    for a in range(5):
        try:
            r=urllib.request.urlopen(urllib.request.Request(u,data=urllib.parse.urlencode({'q':t}).encode(),headers={'User-Agent':'Mozilla/5.0'}),timeout=30)
            return ''.join(x[0] for x in json.load(r)[0] if x[0])
        except Exception as e: print(e); time.sleep(10*(a+1))
    return None
fail=0
for i,k in enumerate(todo):
    n=k.count('{}'); q=k
    for x in range(n): q=q.replace('{}','{%d}'%x,1)
    v=gt(q)
    if v is None:
        fail+=1
        if fail>=5: break
        continue
    fail=0
    v=re.sub(r'\{\s*\d+\s*\}','{}',v)
    if v.count('{}')==n:
        # المسافات في الأطراف مهمة للجمل المتلزّقة
        D[k]=(' ' if k[:1]==' ' else '')+v.strip()+(' ' if k[-1:]==' ' else '')
    if i%200==0: json.dump(D,open(OUT,'w',encoding='utf-8'),ensure_ascii=False,indent=0); print(i,flush=True)
    time.sleep(0.15)
json.dump(D,open(OUT,'w',encoding='utf-8'),ensure_ascii=False,indent=0)
left=sum(k not in D for k in todo); print('total',len(D),'left',left)
open('/tmp/i18n_sum','w').write('%d %d'%(len(D),left))
