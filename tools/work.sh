#!/usr/bin/env bash
# نظام فرع work (انظر AI_GUIDE.md). التوكن في GH_TOKEN مع كل أمر، ومابيتحفظش.
#   bash tools/work.sh start | save "رسالة" | patch NNNN "سطر STATUS"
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
  if git diff --cached -U0 | grep -qE '^\+.*(github_pat_[A-Za-z0-9_]{20,}|ghp_[A-Za-z0-9]{30,})'; then
    git reset -q; die "فيه توكن مكتوب في ملف! شيله وبعدين اعمل save (مفيش حاجة اترفعت)"
  fi
  git diff --cached --quiet || "${G[@]}" commit -qm "work: $1 [skip ci]" || die "commit فشل"
  "${G[@]}" push -q origin work || die "الرفع فشل — صلّحه قبل ما تكمّل"
}
sync_main() {
  "${G[@]}" fetch -q origin || die "fetch فشل"
  local opt=(); idle && opt=(-X theirs)   # مفيش شغل مفتوح: نسخة main هي الصح
  git log --format=%s HEAD..origin/main | grep -q '^rollback to' && ! idle && echo "⚠️ علي عمل Rollback على main والمهمة لسه مفتوحة: اسأله قبل ما ترجّع أي كود اترفع قبل كده."
  if ! "${G[@]}" merge -q --no-edit "${opt[@]}" origin/main; then
    # ملفات CHANGES: نسخة main هي الصح (الـworkflow بيزوّد عليها)
    git diff --name-only --diff-filter=U | grep -E '^CHANGES_v[0-9]+\.md$' | while read -r f; do git checkout -q --theirs -- "$f" && git add -- "$f"; done
    [ -z "$(git diff --name-only --diff-filter=U)" ] && "${G[@]}" commit -q --no-edit || die "تعارض مع main: حلّه، وبعدين: bash tools/work.sh save 'دمج main'"
  fi
}
patch_no() { grep -m1 -oE '^آخر patch: v[0-9]+' docs/WORK.md 2>/dev/null | grep -oE '[0-9]+'; }
applied() { [ -n "$(git log origin/main --format=%h -E --grep="^v[0-9]+: apply patch.* patch-v$1\.zip" -1)" ]; }
# مفيش مهمة مفتوحة والـpatch الأخير اتطبّق: work يبقى نسخة من main (عشان Rollback مايترجعش فيه)
mirror_main() {
  local n; n=$(patch_no)
  [ -n "$n" ] && idle && applied "$n" || return 0
  local keep; keep=$(cat docs/WORK.md)
  git rm -rq . && git checkout origin/main -- . || die "مزامنة main فشلت"
  mkdir -p docs; printf '%s\n' "$keep" > docs/WORK.md
}
# الفحوصات: بنمنع الأخطاء الجديدة بس (main نفسه فيه أخطاء قديمة)
errs() { ( cd "$1" && for f in check_feature_wiring check_panic_traces; do [ -f dev-tests/$f.sh ] && bash dev-tests/$f.sh 2>&1; done ) | grep -E '❌|^[[:space:]]+-' | LC_ALL=C sort -u; }
gates() {
  local d; d=$(mktemp -d)
  "${G[@]}" worktree add -q --detach "$d/m" origin/main || die "worktree فشل"
  local new; new=$(LC_ALL=C comm -13 <(errs "$d/m") <(errs .))
  git worktree remove --force "$d/m"
  [ -z "$new" ] || die "فحوصات dev-tests لقت أخطاء جديدة، صلّحها قبل الـpatch:
$new"
}
last_patch() {
  local n; n=$(patch_no); [ -n "$n" ] || return 0
  if ! applied "$n"; then echo "⚠️ v$n اترفع ولسه ما اتطبّقش على main — قول لعلي يبص على Actions."
  elif git cat-file -e "origin/main:CHANGES_v$n.md" 2>/dev/null; then echo "ℹ️ v$n اتطبّق على main. نجاح البيلد ما اتأكدش: لو علي قال وقع، صلّحه."
  else echo "↩️ v$n اترجع (Rollback). ماترجّعش كوده غير لو علي طلب."; fi
}
case "$1" in
  start)
    # حتى لو الـclone كان --depth 1: هات كل الفروع والتاريخ، وإلا فرع work مايتشافش
    [ "$(git rev-parse --is-shallow-repository)" = true ] && { "${G[@]}" fetch -q --unshallow --filter=blob:none origin || die "fetch التاريخ فشل"; }
    "${G[@]}" fetch -q origin '+refs/heads/*:refs/remotes/origin/*' || die "fetch فشل"
    if git rev-parse -q --verify origin/work >/dev/null; then git checkout -q -B work origin/work
    else git checkout -q -B work origin/main; fi || die "checkout فشل"
    sync_main
    mirror_main
    [ -f docs/WORK.md ] || empty_note
    save "بداية جلسة"; cat docs/WORK.md; last_patch ;;
  save) save "${2:-تعديل}"; echo "اترفع ✔" ;;
  ship)   # (v2284) بيلد تجريبي على work، ولو نجح auto-ship.yml بيرفع patch-vN على main لوحده
    N="$2"; LINE="$3"; [[ "$N" =~ ^[0-9]+$ ]] || die "اكتب رقم النسخة"
    [ -n "$LINE" ] || die "اكتب وصف: ship NNNN 'الوصف'"
    [ -f "CHANGES_v$N.md" ] || die "CHANGES_v$N.md ناقص"
    save "قبل ship v$N"; gates
    date -u +%FT%TZ > app/.ci-stamp; git add app/.ci-stamp   # لازم الكوميت يلمس app/ عشان البيلد ما يتخطّاش
    "${G[@]}" commit -qm "[ship v$N] $LINE" || die "commit فشل"
    "${G[@]}" push -q origin work || die "الرفع فشل"; echo "البيلد التجريبي بدأ. لو نجح v$N هيترفع لوحده ✔" ;;
  patch)
    N="$2"; LINE="$3"; [[ "$N" =~ ^[0-9]+$ ]] || die "اكتب رقم النسخة"
    [ -n "$LINE" ] || die "اكتب وصف سطر STATUS: patch NNNN 'الوصف'"
    [ -z "$(git status --porcelain)" ] || die "اعمل save الأول"
    sync_main
    [ -f "CHANGES_v$N.md" ] || die "CHANGES_v$N.md ناقص"
    git cat-file -e "origin/main:CHANGES_v$N.md" 2>/dev/null && die "رقم $N مستخدم على main"
    gates
    python3 - "$N" "$LINE" <<'PY' || die "تحديث STATUS.txt فشل"
import sys, datetime
n, line = sys.argv[1], ' '.join(sys.argv[2].split())
b = open('STATUS.txt','rb').read() if __import__('os').path.exists('STATUS.txt') else b''
if not b.startswith(f'v{n} '.encode()):
    open('STATUS.txt','wb').write(f'v{n} ({datetime.date.today()}) — {line}\n'.encode() + b)
PY
    save "STATUS v$N"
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
    empty_note; printf '\nآخر patch: v%s\n' "$N" >> docs/WORK.md; save "رفعت v$N"; echo "patch-v$N.zip اترفع على main ✔" ;;
  *) die "start أو save أو ship أو patch" ;;
esac
