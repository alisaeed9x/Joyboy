#!/usr/bin/env python3
"""حصر مصادر المظهر. الاستخدام: theme_audit.py [report|baseline|check] — فحص ثابت للنص، مش تشغيل."""
import os, re, sys, json, collections
ROOTS = ['app','clint','nvplayer','skipii','meetube','desktop']
BASE = 'dev-tests/theme_baseline.json'
HARD = re.compile(r'Color\.parseColor\(|\bColor\(0x[0-9A-Fa-f]{6,8}|\b0x[Ff]{2}[0-9A-Fa-f]{6}\b|Color\.(?:WHITE|BLACK|GRAY|DKGRAY|LTGRAY|RED|GREEN|BLUE|YELLOW|CYAN|MAGENTA)\b|\bColor\.(?:White|Black|Gray|Red|Green|Blue|Yellow)\b|(?<![\w&])#(?:[0-9A-Fa-f]{8}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{3})\b')
SRC = {
 'Themes (المركزي)': r'Themes\.current\(|\bth\.(?:bg|surface|card|border|primary|accent|text|muted|danger|success|onPrimary)\b',
 'MeeRes': r'\bMeeRes\.', 'MtSkin/YtSkin': r'\b(?:MtSkin|YtSkin)\.', 'TvSkins': r'\bTvSkins?\w*\.',
 'Glass': r'\b(?:Glass|MtGlass|MeeGlass)\.', 'MaterialTheme': r'MaterialTheme\.', 'XML theme/res': r'\?attr/|\?android:attr/|@color/|R\.color\.|R\.attr\.|colorResource\(|var\(--'}
DIALOG = re.compile(r'AlertDialog|\bDialog\(|BottomSheet|PopupWindow|PopupMenu|DropdownMenu|\bGAlert\(|\.sheet\(|Toast\.makeText|Snackbar|Notice\.(?:show|ask)')
MOTION = re.compile(r'\.animate\(\)|ObjectAnimator|ValueAnimator|AnimationUtils|animate\w*AsState|AnimatedVisibility|tween\(|spring\(|@keyframes|transition:')
SHAPE = re.compile(r'cornerRadius|RoundedCornerShape|android:radius|border-radius|textSize\s*=|fontSize\s*=|android:textSize|font-size')
EXT = ('.kt','.java','.xml','.html','.css','.js')
SKIP = {'build','.git','test','androidTest','assets-vendor','node_modules'}

def files():
    for root in ROOTS:
        for d, ds, fs in os.walk(root):
            ds[:] = [x for x in ds if x not in SKIP and 'test' not in x.lower()]
            for f in fs:
                p = os.path.join(d, f)
                if f.endswith(EXT) and '.min.' not in f and '/src/' in p: yield p

def scan():
    out = {}
    for p in files():
        s = open(p, encoding='utf-8', errors='ignore').read()
        if p.endswith(('.kt','.java','.js')):
            s = re.sub(r'/\*.*?\*/', '', s, flags=re.S); s = re.sub(r'(?m)^\s*//.*$', '', s)
        # ملفات تعريف الألوان نفسها مش مخالفة
        palette = bool(re.search(r'/res/values[^/]*/(?:colors|themes|styles)[^/]*\.xml$|/(?:Theme|Color|Palette)\w*\.(?:kt|java)$', p))
        h = len(HARD.findall(s))
        srcs = [n for n, rx in SRC.items() if re.search(rx, s)]
        d, m, sh = len(DIALOG.findall(s)), len(MOTION.findall(s)), len(SHAPE.findall(s))
        if not (h or srcs or d or m or sh): continue
        st = 'تعريف ألوان' if palette else 'مختلط' if h and srcs else 'ثابت' if h else 'رموز ثيم' if srcs else 'من غير ألوان'
        out[p] = dict(h=h, src=srcs, d=d, m=m, sh=sh, st=st, palette=palette)
    return out

def report(r):
    L = ['# حصر تغطية الثيم', '', 'متولّد من `python3 tools/theme_audit.py report`. فحص نصّي ثابت: **الحالة مش دليل إن المكوّن بيتحدّث وقت التشغيل**، ولا في أي مكوّن اتجرّب.', '']
    mods = collections.defaultdict(collections.Counter)
    for p, v in r.items():
        c = mods[p.split('/')[0]]; c['files'] += 1; c[v['st']] += 1
        for k in ('h','d','m','sh'): c[k] += v[k] if not (k == 'h' and v['palette']) else 0
    L += ['## ملخّص الموديولات', '', '| الموديول | ملفات شكل | رموز ثيم | مختلط | ثابت | ألوان ثابتة | نوافذ | حركة | خط/حواف |', '|---|--|--|--|--|--|--|--|--|']
    for k, c in sorted(mods.items()):
        L.append('| %s | %d | %d | %d | %d | %d | %d | %d | %d |' % (k, c['files'], c['رموز ثيم'], c['مختلط'], c['ثابت'], c['h'], c['d'], c['m'], c['sh']))
    use = collections.Counter(s for v in r.values() for s in v['src'])
    L += ['', '## مصادر الثيم (عدد الملفات)', ''] + ['- %s: %d' % x for x in use.most_common()]
    L += ['', '## كل ملف', '', '| الملف | الحالة | المصدر | ألوان ثابتة | نوافذ | حركة |', '|---|---|---|--|--|--|']
    for p, v in sorted(r.items(), key=lambda x: (-x[1]['h'], x[0])):
        L.append('| %s | %s | %s | %d | %d | %d |' % (p, v['st'], '، '.join(v['src']) or '—', v['h'], v['d'], v['m']))
    open('docs/THEME_COVERAGE.md', 'w').write('\n'.join(L) + '\n')
    print('\n'.join(L[:L.index('## كل ملف')]))

def counts(r): return {p: v['h'] for p, v in r.items() if v['h'] and not v['palette']}

if __name__ == '__main__':
    os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
    mode = sys.argv[1] if len(sys.argv) > 1 else 'report'
    r = scan()
    if mode == 'report': report(r)
    elif mode == 'baseline': json.dump(counts(r), open(BASE, 'w'), indent=0, sort_keys=True); print('files', len(counts(r)), 'colors', sum(counts(r).values()))
    else:
        b = json.load(open(BASE)); bad = [(p, b.get(p, 0), n) for p, n in counts(r).items() if n > b.get(p, 0)]
        for p, a, n in bad: print('❌ لون ثابت جديد: %s (%d → %d)' % (p, a, n))
        print('✅ مفيش ألوان ثابتة جديدة' if not bad else 'استخدم رموز الثيم، أو وثّق الاستثناء وحدّث الأساس')
        sys.exit(1 if bad else 0)
