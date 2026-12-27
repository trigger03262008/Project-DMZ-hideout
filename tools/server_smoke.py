#!/usr/bin/env python3
"""Run the packaged MOD in an installed Forge 1.20.1 dedicated server (CI only)."""
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import time
from pathlib import Path

READY = re.compile(r'Done \([0-9.]+s\)! For help, type "help"')
ACTION_START = re.compile(r'/hideout\s+status\b')
DATA_PASS = re.compile(r"HIDEOUT_SERVER_DATA_SMOKE_PASS zones owners stash legacy_nbt infrastructure")
RELOAD_PASS = re.compile(r"HIDEOUT_INFRASTRUCTURE_RELOAD_PASS")
ACTION_CANCEL = re.compile(r'/hideout\s+share\b')

def wait_for(process, reader, patterns, timeout):
    deadline = time.monotonic() + timeout
    found = set()
    while time.monotonic() < deadline:
        for line in reader.readlines():
            for index, pattern in enumerate(patterns):
                if pattern.search(line):
                    found.add(index)
        if len(found) == len(patterns):
            if process.poll() is not None:
                raise RuntimeError(f"Server exited before completing test: {process.returncode}")
            return
        if process.poll() is not None:
            raise RuntimeError(f"Server exited before completing test: {process.returncode}")
        time.sleep(0.5)
    raise TimeoutError(f"Server log checkpoint timed out; matched {len(found)}/{len(patterns)}")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server-dir", type=Path, required=True)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--forge", default="1.20.1-47.4.28")
    parser.add_argument("--timeout", type=int, default=240)
    parser.add_argument("--dependencies", type=Path)
    parser.add_argument("--survival", action="store_true", help="Require the pinned Survival-only fixture")
    args = parser.parse_args()
    root = args.server_dir.resolve()
    jar = args.jar.resolve()
    launch = root / "libraries/net/minecraftforge/forge" / args.forge / "unix_args.txt"
    if not launch.is_file() or not jar.is_file():
        raise FileNotFoundError("Forge server installation or Hideout artifact missing")
    if (root / "world").exists() or (root / "server.properties").exists():
        raise RuntimeError("Refusing to modify an existing world; use a fresh CI installation")
    mods = root / "mods"
    mods.mkdir(exist_ok=True)
    if any(mods.iterdir()):
        raise RuntimeError("Dedicated smoke test requires an empty mods directory")
    shutil.copy2(jar, mods / jar.name)
    dependencies=[]
    if args.survival and not args.dependencies:raise RuntimeError("Survival fixture requires its pinned artifact")
    if args.dependencies:
        files=sorted(args.dependencies.resolve().glob("*.jar"))
        if len(files)!=(1 if args.survival else 5):raise RuntimeError("Unexpected dependency jar count")
        for dep in files:
            shutil.copy2(dep,mods/dep.name)
            dependencies.append({"jar":dep.name,"sha256":hashlib.sha256(dep.read_bytes()).hexdigest()})
    # CI environment only: bind loopback, no public/offline service, disposable flat world.
    (root / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (root / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=25575\nonline-mode=true\n"
        "level-type=minecraft:flat\nlevel-seed=1\nview-distance=2\nsimulation-distance=2\n"
        "generate-structures=false\nspawn-protection=0\nmax-players=2\nenable-rcon=false\n",
        encoding="utf-8")
    log = root / "hideout-smoke.log"
    evidence = {"forge": args.forge, "jar": jar.name,
                "sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
                "dependencies": dependencies, "startup": False, "hideout_command_registration": False,
                "data_runtime_smoke": False, "infrastructure_reload": False, "clean_exit": False, "result": "FAIL"}
    launch_args = ["java", "-Xms512M", "-Xmx2G", "-Ddmzhideout.serverSmoke=true", "-Ddmzhideout.integrationSmoke="+str(bool(dependencies) and not args.survival).lower(), "-Ddmzhideout.survivalSmoke="+str(args.survival).lower(), "@" + str(launch.relative_to(root)), "nogui"]
    process = None
    try:
        with log.open("w", encoding="utf-8") as writer, log.open("r", encoding="utf-8", errors="replace") as reader:
            process = subprocess.Popen(
                launch_args,
                cwd=root, stdin=subprocess.PIPE, stdout=writer, stderr=subprocess.STDOUT,
                text=True)
            wait_for(process, reader, [READY], args.timeout)
            evidence["startup"] = True
            process.stdin.write("help hideout\n")
            process.stdin.flush()
            wait_for(process, reader, [ACTION_START, ACTION_CANCEL], 30)
            evidence["hideout_command_registration"] = True
            process.stdin.write("dmzhideout_ci_data_smoke\n")
            process.stdin.flush()
            wait_for(process, reader, [DATA_PASS], 30)
            evidence["data_runtime_smoke"] = True
            process.stdin.write("stop\n")
            process.stdin.flush()
            if process.wait(timeout=90) != 0:
                raise RuntimeError(f"Nonzero server exit: {process.returncode}")
            if not (root / "world/level.dat").is_file():
                raise RuntimeError("World was not saved")
        # A fresh process reloads the exact same world and validates persistent blocks.
        with log.open("a", encoding="utf-8") as writer, log.open("r", encoding="utf-8", errors="replace") as reader:
            reader.seek(0, 2)
            process = subprocess.Popen(launch_args, cwd=root, stdin=subprocess.PIPE, stdout=writer, stderr=subprocess.STDOUT, text=True)
            wait_for(process, reader, [READY], args.timeout)
            process.stdin.write("dmzhideout_ci_infrastructure_reload\n")
            process.stdin.flush()
            wait_for(process, reader, [RELOAD_PASS], 30)
            evidence["infrastructure_reload"] = True
            process.stdin.write("stop\n")
            process.stdin.flush()
            if process.wait(timeout=90) != 0:
                raise RuntimeError(f"Nonzero reload server exit: {process.returncode}")
            evidence["clean_exit"] = True
            evidence["result"] = "PASS"
    finally:
        if process is not None and process.poll() is None:
            try:
                process.terminate()
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=15)
        (root / "hideout-smoke-result.json").write_text(json.dumps(evidence, indent=2) + "\n", encoding="utf-8")
        if log.exists():
            print("\n".join(log.read_text(encoding="utf-8", errors="replace").splitlines()[-100:]))
        print(json.dumps(evidence, indent=2))

if __name__ == "__main__":
    main()
