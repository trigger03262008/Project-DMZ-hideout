import argparse,json
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument("--log",type=Path,required=True)
p.add_argument("--exit-code",type=int,required=True)
a=p.parse_args()
s=a.log.read_text(errors="replace") if a.log.exists() else ""
marker="HIDEOUT_INTEGRATION_SMOKE_PASS mods=5 craft=ok health_cash=ok buy=ok sell=ok loot=ok inventory=ok"
rollback="HIDEOUT_INTEGRATION_MED_ROLLBACK_PASS"
infrastructure="HIDEOUT_INTEGRATION_INFRASTRUCTURE_PASS"
ok=a.exit_code==0 and infrastructure in s and rollback in s and marker in s and "HIDEOUT_CLIENT_SMOKE_PASS title_frames=3" in s and "HIDEOUT_CLIENT_SMOKE_FAIL" not in s
result={"exit_code":a.exit_code,"transaction_checkpoint":marker in s,"medical_rollback":rollback in s,"infrastructure":infrastructure in s,"result":"PASS" if ok else "FAIL"}
(a.log.parent/"result.json").write_text(json.dumps(result,indent=2)+"\n")
print(json.dumps(result))
if not ok:raise SystemExit(1)
