#!/usr/bin/env python3
"""Verify a development-client smoke run. A missing checkpoint is a failure."""
import argparse
import json
from pathlib import Path

PASS="HIDEOUT_CLIENT_SMOKE_PASS title_frames=3 menus=4 facilities=5 resources=ok"
FAIL="HIDEOUT_CLIENT_SMOKE_FAIL"
WORLD_PASS="HIDEOUT_WORLD_SMOKE_PASS placement=ok rollback=ok enrollment=ok paid_upgrade=ok stale=ok stash_move=ok manifest=ok"
GUI_PASS="HIDEOUT_GUI_SMOKE_PASS stash=ok med=ok trade=ok upgrade=ok close=ok conservation=ok"

def evaluate(text, exit_code):
    return exit_code == 0 and PASS in text and GUI_PASS in text and WORLD_PASS in text and FAIL not in text and "HIDEOUT_GUI_SMOKE_FAIL" not in text

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--log",type=Path,required=True)
    parser.add_argument("--exit-code",type=int,required=True)
    parser.add_argument("--result",type=Path,required=True)
    args=parser.parse_args()
    text=args.log.read_text(encoding="utf-8",errors="replace") if args.log.exists() else ""
    passed=evaluate(text,args.exit_code)
    result={"mode":"ForgeGradle development client; not packaged JAR",
            "gradle_exit_code":args.exit_code,"checkpoint":PASS in text,"gui_checkpoint":GUI_PASS in text,"world_checkpoint":WORLD_PASS in text,
            "failure_marker":FAIL in text,"result":"PASS" if passed else "FAIL"}
    args.result.write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,indent=2))
    if not passed:
        raise SystemExit(1)

if __name__=="__main__":
    main()
