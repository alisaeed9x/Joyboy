#!/usr/bin/env python3
"""بيولّد docs/MAP.md و docs/SYMBOLS.txt و docs/STATE.md و docs/FUNC_LOG.md من غير أي ذكاء اصطناعي."""
import argparse, glob, os, re, subprocess
SRC = 'app/src/main/java'
FUN = re.compile(r'^(\s*)(?:@\w+(?:\([^)]*\))?\s+)*(?:(?:private|public|internal|protected|override|suspend|inline|open|final|operator|infix|tailrec|external|actual)\s+)*fun\s+(?:<[^>]*>\s*)?(?:[\w.<>?*, ]+\.)?(`[^`]+`|\w+)\s*\(')
TYPE = re.compile(r'^\s*(?:(?:private|public|internal|data|sealed|open|abstract|enum|inner|annotation|value|companion)\s+)*(class|object|interface)\s+(\w+)')

def funcs(text):
    """[(name, line, body)] — الجسم بيتحدد بالمسافة البادئة."""
    L = text.split('\n'); out = []
    for i, s in enumerate(L):
        m = FUN.match(s)
        if not m: continue
        ind = len(m.group(1)); j = i + 1
        while j < len(L):
            t = L[j].lstrip(); d = len(L[j]) - len(t)
            if not t or d > ind: j += 1; continue
            if d == ind and t[0] in '})': j += 1; continue
            break
        out.append((m.group(2), i + 1, '\n'.join(x.strip() for x in L[i:j] if x.strip())))
    return out

def bodies(text):
    d = {}
    for n, _, b in funcs(text): d[n] = d.get(n, '') + '\n' + b
    return d

def read(p):
    try:
        with open(p, encoding='utf-8', errors='replace') as f: return f.read()
    except OSError: return ''

def old(base, p):
    r = subprocess.run(['git', 'show', f'{base}:{p}'], capture_output=True)
    return r.stdout.decode('utf-8', 'replace') if r.returncode == 0 else ''

def versions():
    """[(رقم, عنوان, [ملفات])] الأحدث الأول — من ملفات CHANGES."""
    out = []
    for p in glob.glob('CHANGES_v*.md'):
        m = re.match(r'CHANGES_v(\d+)\.md$', p)
        if not m: continue
        t = read(p); head = t.strip().split('\n')[0].lstrip('# ').strip() if t.strip() else ''
        files = re.findall(r'^(?:➕ أضاف:|✏️ عدّل:|🗑️ حذف:)\s+(\S+)', t, re.M)
        out.append((int(m.group(1)), head, files))
    return sorted(out, reverse=True)

def describe(text):
    for s in text.split('\n')[:80]:
        t = s.strip()
        if t.startswith(('/**', '//', '*')):
            c = t.lstrip('/* ').rstrip('*/ ')
            if len(c) > 8: return c[:90]
    names = [m.group(2) for m in map(TYPE.match, text.split('\n')) if m]
    return ', '.join(names[:4])

def func_log(ver, base):
    r = subprocess.run(['git', 'diff', '--no-renames', '--name-only', base, '--', SRC], capture_output=True, text=True, check=True)
    lines = []
    for p in r.stdout.split():
        if not p.endswith('.kt'): continue
        a, b = bodies(old(base, p)), bodies(read(p))
        parts = []
        for label, names in (('أضاف', sorted(set(b) - set(a))), ('عدّل', sorted(n for n in set(a) & set(b) if a[n] != b[n])), ('حذف', sorted(set(a) - set(b)))):
            if names: parts.append(f'{label}: ' + ', '.join(names))
        lines.append(f'- `{os.path.basename(p)}` — ' + (' | '.join(parts) or 'تعديل بره الدوال'))
    if not lines: return
    path = 'docs/FUNC_LOG.md'
    header = '# سجل الدوال اللي اتغيّرت (أوتوماتيك — الأحدث فوق)\n'
    prev = read(path)[len(header):]
    prev = re.sub(rf'\n## v{ver}\n.*?(?=\n## v|\Z)', '', prev, flags=re.S)
    with open(path, 'w', encoding='utf-8') as f:
        f.write(header + f'\n## v{ver}\n' + '\n'.join(lines) + '\n' + prev)

def main():
    ap = argparse.ArgumentParser(); ap.add_argument('--ver'); ap.add_argument('--base', default='HEAD')
    a = ap.parse_args(); os.makedirs('docs', exist_ok=True)
    if a.ver: func_log(a.ver, a.base)
    vs = versions(); touched = {}
    for v, _, files in vs:
        for p in files: touched.setdefault(p, []).append(v)
    rows, syms = [], []
    for p in sorted(glob.glob(SRC + '/**/*.kt', recursive=True)):
        t = read(p); short = p[len(SRC) + 1:].replace('com/tttt/subtitler/', '')
        last = ' '.join(f'v{v}' for v in touched.get(p, [])[:3]) or 'مفيش تعديل مسجّل'
        rows.append(f'| {short} | {t.count(chr(10))} | {last} | {describe(t).replace("|", "/")} |')
        for n, line, _ in funcs(t): syms.append(f'{short}:{line} {n}')
    with open('docs/MAP.md', 'w', encoding='utf-8') as f:
        f.write('# خريطة الكود (أوتوماتيك — ماتعدّلهاش بإيدك)\nدوّر هنا بـgrep. المسار من `app/src/main/java/com/tttt/subtitler/`. أماكن الدوال في `docs/SYMBOLS.txt`.\n\n| الملف | سطور | آخر تعديلات | الوصف |\n|---|---|---|---|\n' + '\n'.join(rows) + '\n')
    with open('docs/SYMBOLS.txt', 'w', encoding='utf-8') as f: f.write('\n'.join(syms) + '\n')
    with open('docs/STATE.md', 'w', encoding='utf-8') as f:
        f.write('# آخر 10 نسخ (أوتوماتيك — ماتعدّلهاش بإيدك)\nالشرح الكامل في `CHANGES_vNNNN.md`، والدوال في `docs/FUNC_LOG.md`.\n\n')
        for v, head, files in vs[:10]:
            names = ', '.join(os.path.basename(x) for x in files if x.endswith('.kt'))
            f.write(f'- **v{v}** — {head}\n' + (f'  - ملفات: {names}\n' if names else ''))
        f.write('\n## المفتوح واللي لسه ما اتعملش\nاقرا `docs/OPEN.md`.\n')
    print(len(rows), 'ملف،', len(syms), 'دالة')

main()
