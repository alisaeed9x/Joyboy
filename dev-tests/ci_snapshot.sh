#!/bin/bash
# (v1871) لقطة حالة الاختبارات/الـCI — قبل وبعد أي تعديل على build.yml.
# الاستخدام: bash dev-tests/ci_snapshot.sh /tmp/snap-before.json
set -u
cd "$(dirname "$0")/.."
OUT=${1:-/tmp/ci-snapshot.json}
python3 - "$OUT" <<'PY'
import json,os,re,glob,sys
out=sys.argv[1]
y=open('.github/workflows/build.yml',encoding='utf-8').read()
tests=sorted({os.path.basename(p)[:-3] for p in glob.glob('app/src/test/**/*.kt',recursive=True)})
args=sorted(set(re.findall(r"--tests '([^']+)'", y)))
shell=[]
for m in re.finditer(r'run:\s*bash (dev-tests/[\w\-]+\.sh)', y): shell.append(m.group(1))
shell=sorted(set(shell))
gates=sorted(set(re.findall(r'- name:\s*"([^"]*gate[^"]*)"', y)))
jobs=sorted(set(re.findall(r'^  ([a-z\-]+):\s*$', y, re.M)) - {'push','pull_request','workflow_dispatch','schedule'})
executed=[]
for f in glob.glob('app/build/test-results/testDebugUnitTest/TEST-*.xml'):
    executed.append(os.path.basename(f)[5:-4])
d={"tests_on_disk":tests,"ci_tests_args":args,"ci_shell_tests":shell,"ci_gate_steps":gates,
   "ci_jobs":jobs,"executed_tests":sorted(executed),"executed_count":len(executed)}
json.dump(d,open(out,'w',encoding='utf-8'),ensure_ascii=False,indent=1)
print(f"لقطة اتحفظت في {out}: {len(tests)} ملف اختبار · {len(args)} مدخل --tests · {len(shell)} سكربت shell · {len(jobs)} job · {len(executed)} اختبار منفَّذ")
PY
