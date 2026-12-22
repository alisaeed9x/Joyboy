#!/usr/bin/env bash
# نظام فرع work (انظر AI_GUIDE.md). التوكن في GH_TOKEN مع كل أمر، ومابيتحفظش.
#   bash tools/work.sh start | save "رسالة" | patch NNNN
set -o pipefail
cd "$(git rev-parse --show-toplevel)" || exit 1
G=(git -c user.name=agent -c user.email=agent@users.noreply.github.com)
[ -n "$GH_TOKEN" ] && G+=(-c "http.extraheader=AUTHORIZATION: basic $(printf 'x-access-token:%s' "$GH_TOKEN" | base64 | tr -d '\n')")
die() { echo "!! $*"; exit 1; }
idle() { [ ! -f docs/WORK.md ] || grep -q '^الحالة: فاضي' docs/WORK.md; }
empty_note() { mkdir -p docs; printf '# الشغل الحالي\nالحالة: فاضي\n\n## المطلوب\n\n## الخطة (علّم اللي خلص)\n\n## لقيت / قررت\n\n## الخطوة الجاية\n' > docs/WORK.md; }
save() {
  [ "$(git branch --show-current)" = work ] || die "لازم تكون على فرع work"
  git add -A || die "add فشل"
  git diff --cached --quiet || "${G[@]}" commit -qm "work: $1 [skip ci]" || die "commit فشل"
  "${G[@]}" push -q origin work || die "الرفع فشل — صلّحه قبل ما تكمّل"
}
sync_main() {
  "${G[@]}" fetch -q origin || die "fetch فشل"
  local opt=(); idle && opt=(-X theirs)   # مفيش شغل مفتوح: نسخة main هي الصح
  "${G[@]}" merge -q --no-edit "${opt[@]}" origin/main || die "تعارض مع main: حلّه، وبعدين: bash tools/work.sh save 'دمج main'"
}
case "$1" in
  start)
    "${G[@]}" fetch -q origin || die "fetch فشل"
    if git rev-parse -q --verify origin/work >/dev/null; then git checkout -q -B work origin/work
    else git checkout -q -B work origin/main; fi || die "checkout فشل"
    sync_main
    [ -f docs/WORK.md ] || empty_note
    save "بداية جلسة"; cat docs/WORK.md ;;
  save) save "${2:-تعديل}"; echo "اترفع ✔" ;;
  patch)
    N="$2"; [[ "$N" =~ ^[0-9]+$ ]] || die "اكتب رقم النسخة"
    [ -z "$(git status --porcelain)" ] || die "اعمل save الأول"
    sync_main
    [ -f "CHANGES_v$N.md" ] || die "CHANGES_v$N.md ناقص"
    git cat-file -e "origin/main:CHANGES_v$N.md" 2>/dev/null && die "رقم $N مستخدم على main"
    T=$(mktemp -d)
    python3 - "$T/patch-v$N.zip" <<'PY' || die "عمل الـzip فشل"
import subprocess, sys, zipfile
def names(f):
    r = subprocess.run(['git','diff','-z','--name-only','--no-renames','--diff-filter='+f,'origin/main','HEAD'], capture_output=True, check=True)
    return [p for p in r.stdout.decode().split('\0') if p and p != 'docs/WORK.md' and not p.startswith(('.github/','patches/'))]
with zipfile.ZipFile(sys.argv[1], 'w', zipfile.ZIP_DEFLATED) as z:
    for p in names('AMT'): z.write(p); print('  +', p)
    d = names('D')
    if d: z.writestr('_delete.txt', '\n'.join(d) + '\n'); print('  - حذف:', len(d))
PY
    "${G[@]}" worktree add -q --detach "$T/main" origin/main || die "worktree فشل"
    mkdir -p "$T/main/patches" && cp "$T/patch-v$N.zip" "$T/main/patches/"
    ( cd "$T/main" && git add -f patches && "${G[@]}" commit -qm "patch-v$N" && "${G[@]}" push -q origin HEAD:main ) || die "رفع الـpatch فشل"
    git worktree remove --force "$T/main"
    empty_note; save "خلصت v$N"; echo "patch-v$N.zip اترفع على main ✔" ;;
  *) die "start أو save أو patch" ;;
esac
