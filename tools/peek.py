#!/usr/bin/env python3
"""اقرا المطلوب بس بدل الملف كله.
  python3 tools/peek.py NAME          → تعريف الدالة/الكلاس NAME بسطوره (كل الملفات)
  python3 tools/peek.py -o File.kt    → فهرس الملف: كل تعريف ورقم سطره
"""
import glob, os, re, sys
D = os.path.join(os.path.dirname(__file__), '..', 'app/src/main/java/com/tttt/subtitler/')
DECL = re.compile(r'^(\s*)(?:@\w+\s+)*(?:(?:private|internal|public|protected|override|open|inner|data|enum|suspend|inline|companion)\s+)*(fun|class|object|interface)\s+(?:<[^>]+>\s+)?(?:[\w<>?]+\.)?(\w+)')
MAX = 150

def outline(name):
    for i, l in enumerate(open(D + name, encoding='utf-8').read().split('\n'), 1):
        m = DECL.match(l)
        if m and len(m[1]) <= 4:
            print(f'{i:6} {m[1]}{m[2]} {m[3]}')

def show(want):
    found = 0
    for f in sorted(glob.glob(D + '*.kt')):
        L = open(f, encoding='utf-8').read().split('\n')
        for i, l in enumerate(L):
            m = DECL.match(l)
            if not m or m[3] != want:
                continue
            ind, end = m[1], i
            if not (l.count('{') and l.count('{') == l.count('}')):
                for j in range(i + 1, len(L)):
                    s = L[j]
                    if s.startswith(ind + '}'):
                        end = j; break
                    if s.strip() and len(s) - len(s.lstrip()) <= len(ind) and not s.lstrip().startswith((')', '{')):
                        break
                    end = j
            print(f'== {os.path.basename(f)}:{i + 1}-{end + 1}')
            for k in range(i, min(end + 1, i + MAX)):
                print(f'{k + 1:6} {L[k]}')
            if end - i >= MAX:
                print(f'   … باقي {end - i + 1 - MAX} سطر')
            found += 1
    if not found:
        print('مفيش تعريف بالاسم ده — دوّر بـ grep -n')

if __name__ == '__main__':
    a = sys.argv[1:]
    if len(a) == 2 and a[0] == '-o': outline(a[1])
    elif len(a) == 1: show(a[0])
    else: print(__doc__)
