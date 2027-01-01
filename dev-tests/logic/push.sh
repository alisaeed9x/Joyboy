#!/bin/bash
# رفع النتايج لفرع logic-results (مجلد لكل وضع)
M=${MODE:-phone}; W=/tmp/res
if [ ! -d $W ]; then
  git fetch -q origin logic-results 2>/dev/null && git worktree add -q -B logic-results $W origin/logic-results || { git worktree add -q --detach $W && (cd $W && git checkout -q --orphan logic-results && git rm -rqf .); }
fi
python3 dev-tests/sanitize_out.py out >/dev/null 2>&1   # مسح أي مفتاح قبل الرفع (الريبو عام)
cd $W || exit 0
for i in 1 2 3 4 5; do
  git fetch -q origin logic-results 2>/dev/null && git reset -q --hard origin/logic-results
  rm -rf $M; mkdir -p $M; cp $GITHUB_WORKSPACE/out/*.txt $GITHUB_WORKSPACE/out/*.jpg $M/ 2>/dev/null
  git add -A; git -c user.name=joyboy-bot -c user.email=bot@users.noreply.github.com commit -qm "logic $M [skip ci]" || exit 0
  git push -q origin logic-results && exit 0; sleep $((i*3))
done
