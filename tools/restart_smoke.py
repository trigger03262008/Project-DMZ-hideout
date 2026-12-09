#!/usr/bin/env python3
"""Restart a copy of the world created by the graphical RC4 test, not any user save."""
import argparse
import hashlib
import json
import re
import shutil
import subprocess
from pathlib import Path
from server_smoke import wait_for, READY

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--world",type=Path,required=True)
    p.add_argument("--server-dir",type=Path,required=True)
    p.add_argument("--jar",type=Path,required=True)
    a=p.parse_args()
    source=a.world.resolve()
    root=a.server_dir.resolve()
    jar=a.jar.resolve()
    if tuple(source.parts[-3:])!=("run-client-smoke","saves","dmzhideout-ci-gui") or not (source/"hideout-qa-expected.dat").is_file() or not (source/"level.dat").is_file():
        raise RuntimeError("Not the generated RC4 world")
    if root.name!="smoke-restart" or (root/"world").exists() or (root/"server.properties").exists():
        raise RuntimeError("Not a fresh restart directory")
    launch=root/"libraries/net/minecraftforge/forge/1.20.1-47.4.28/unix_args.txt"
    if not launch.is_file() or not jar.is_file():raise RuntimeError("Missing installation or JAR")
    mods=root/"mods";mods.mkdir(exist_ok=True)
    if any(mods.iterdir()):raise RuntimeError("mods directory not empty")
    shutil.copy2(jar,mods/jar.name)
    shutil.copytree(source,root/"world",ignore=shutil.ignore_patterns("session.lock"))
    (root/"eula.txt").write_text("eula=true\n")
    (root/"server.properties").write_text("server-ip=127.0.0.1\nserver-port=25576\nonline-mode=true\nview-distance=2\nsimulation-distance=2\nenable-rcon=false\n")
    result={"sha256":hashlib.sha256(jar.read_bytes()).hexdigest(),"world_manifest_sha256":hashlib.sha256((source/"hideout-qa-expected.dat").read_bytes()).hexdigest(),"startup":False,"readback":False,"clean_exit":False,"result":"FAIL"}
    process=None;log=root/"restart.log"
    try:
        with log.open("w",encoding="utf-8") as writer,log.open("r",encoding="utf-8",errors="replace") as reader:
            process=subprocess.Popen(["java","-Xms512M","-Xmx2G","-Ddmzhideout.restartSmoke=true","@"+str(launch.relative_to(root)),"nogui"],cwd=root,stdin=subprocess.PIPE,stdout=writer,stderr=subprocess.STDOUT,text=True)
            wait_for(process,reader,[READY],240)
            result["startup"]=True
            process.stdin.write("dmzhideout_ci_restart_smoke\n");process.stdin.flush()
            wait_for(process,reader,[re.compile(r"HIDEOUT_RESTART_SMOKE_PASS core=ok enrollment=ok stash=ok player_inventory=ok")],60)
            result["readback"]=True
            process.stdin.write("stop\n");process.stdin.flush()
            if process.wait(timeout=90)!=0:raise RuntimeError("Restart server exit")
            result["clean_exit"]=True;result["result"]="PASS"
    finally:
        if process is not None and process.poll() is None:
            process.terminate()
            try:process.wait(timeout=15)
            except subprocess.TimeoutExpired:process.kill();process.wait(timeout=15)
        (root/"restart-result.json").write_text(json.dumps(result,indent=2)+"\n")
        if log.exists():print("\n".join(log.read_text(errors="replace").splitlines()[-100:]))
        print(json.dumps(result,indent=2))
if __name__=="__main__":main()
