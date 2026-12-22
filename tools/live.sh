#!/usr/bin/env bash
# تسجيل لايف على فرع work: كل أمر + رده + أي تعديل بيترفع فورًا.
#   GH_TOKEN=... bash tools/live.sh run "بعمل إيه" 'الأمر'
#   GH_TOKEN=... bash tools/live.sh note "لقيت إيه / الخطوة الجاية"
cd "$(git rev-parse --show-toplevel)" || exit 1
[ "$(git branch --show-current)" = work ] || { echo "لازم تكون على فرع work"; exit 1; }
LOG=docs/LIVE.md; mkdir -p docs
clean() { sed -E 's/(github_pat_|ghp_|AIza|gsk_|sk-)[A-Za-z0-9_-]{10,}/[مخفي]/g'; }
push() {
  git add -A
  git -c user.name=agent -c user.email=agent@users.noreply.github.com commit -qm "live: ${1:0:60} [skip ci]" || return 0
  local a=()
  [ -n "$GH_TOKEN" ] && a=(-c "http.extraheader=AUTHORIZATION: basic $(printf 'x-access-token:%s' "$GH_TOKEN" | base64 | tr -d '\n')")
  git "${a[@]}" push -q origin work || echo "!! الرفع فشل — صلّحه قبل ما تكمّل"
}
title=$(printf '%s' "$2" | clean); rc=0
case "$1" in
  note) printf '\n## %s %s\n' "$(date -u +%H:%M)" "$title" >> $LOG ;;
  run)
    # العنوان والأمر بيترفعوا قبل التنفيذ، عشان لو وقف في النص يبان كان بيعمل إيه
    printf '\n## %s %s\n```bash\n%s\n```\n' "$(date -u +%H:%M)" "$title" "$(printf '%s' "$3" | clean | head -c 3000)" >> $LOG
    push "$title"
    out=$(bash -c "$3" 2>&1); rc=$?
    printf '%s\n' "$out"
    printf 'الرد (كود %s):\n```\n%s\n```\n' "$rc" "$(printf '%s' "$out" | clean | head -c 1500)" >> $LOG ;;
  *) echo "run أو note"; exit 1 ;;
esac
push "$title"; exit $rc
