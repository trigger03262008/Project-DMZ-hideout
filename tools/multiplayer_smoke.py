#!/usr/bin/env python3
"""Isolated real two-client test, no accounts or public listener; CI only."""
import argparse,hashlib,json,os,re,shutil,subprocess,time,tarfile
from pathlib import Path
from server_smoke import wait_for,READY

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--server-dir",type=Path,required=True);p.add_argument("--jar",type=Path,required=True)
    a=p.parse_args();root=a.server_dir.resolve();jar=a.jar.resolve();clients=Path("multiplayer-clients").resolve()
    launch=root/"libraries/net/minecraftforge/forge/1.20.1-47.4.28/unix_args.txt"
    if root.name!="smoke-multiplayer" or not launch.is_file() or not jar.is_file() or clients.exists() or any((root/n).exists() for n in ("world","server.properties","control")):raise RuntimeError("Not a fresh isolated CI installation")
    mods=root/"mods";mods.mkdir(exist_ok=True)
    if any(mods.iterdir()):raise RuntimeError("mods not empty")
    shutil.copy2(jar,mods/jar.name)
    control=root/"control";control.mkdir();(control/"fixture").write_text("hideout-multiplayer-rc6")
    (root/"eula.txt").write_text("eula=true\n")
    (root/"server.properties").write_text("server-ip=127.0.0.1\nserver-port=25577\nonline-mode=false\nlevel-type=minecraft:flat\nlevel-seed=3\nview-distance=2\nsimulation-distance=2\ngenerate-structures=false\nspawn-protection=0\nmax-players=2\nenable-rcon=false\n")
    # Separate Gradle projects/working directories: no shared world, options or project locks.
    clients.mkdir();archive=clients/"source.tar"
    with archive.open("wb") as out:subprocess.run(["git","archive","HEAD"],stdout=out,check=True)
    for role in ("owner","guest"):
        folder=clients/role;folder.mkdir()
        with tarfile.open(archive) as tar:tar.extractall(folder,filter="data")
        game=folder/"run-multiplayer-smoke";game.mkdir()
        (game/"options.txt").write_text("version:3465\nonboardAccessibility:false\nnarrator:0\nguiScale:2\noverrideWidth:1280\noverrideHeight:720\nrenderDistance:2\nsimulationDistance:5\n")
    archive.unlink()
    result={"jar_sha256":hashlib.sha256(jar.read_bytes()).hexdigest(),"owner_assets":False,"guest_assets":False,"server":False,"owner":False,"guest":False,"clean_exit":False,"result":"FAIL"}
    processes=[];handles=[]
    try:
        log=root/"server.log";writer=log.open("w");handles.append(writer)
        server=subprocess.Popen(["java","-Xms256M","-Xmx1536M","-Ddmzhideout.multiplayerSmoke=true","@"+str(launch.relative_to(root)),"nogui"],cwd=root,stdin=subprocess.PIPE,stdout=writer,stderr=subprocess.STDOUT,text=True,start_new_session=True)
        processes.append(server)
        with log.open(errors="replace") as reader:wait_for(server,reader,[READY],240)
        # ForgeGradle's downloadAssets uses a shared Gradle user-home cache.
        # Complete and validate both preparations serially before concurrent JVMs.
        # Retry only the asset task, never gameplay failures.
        for role in ("owner","guest"):
            out=(root/(role+"-prepare.log")).open("w");handles.append(out)
            subprocess.run(["gradle","classes","--no-daemon","--max-workers=1"],cwd=clients/role,stdout=out,stderr=subprocess.STDOUT,check=True,timeout=420)
            for attempt in range(1,4):
                out.write(f"\n=== {role} downloadAssets attempt {attempt} ===\n");out.flush()
                status=subprocess.run(["gradle","downloadAssets","--no-daemon","--max-workers=1","--stacktrace"],cwd=clients/role,stdout=out,stderr=subprocess.STDOUT,timeout=240).returncode
                if status==0:break
                if attempt==3:raise RuntimeError(role+" asset preparation failed")
                time.sleep(5*attempt)
            result[role+"_assets"]=True
        print("HIDEOUT_MULTIPLAYER_ASSETS_READY owner=ok guest=ok",flush=True)
        roles={}
        for role,display in (("owner","90"),("guest","91")):
            out=(root/(role+".log")).open("w");handles.append(out)
            proc=subprocess.Popen(["xvfb-run","-n",display,"-s","-screen 0 1600x900x24","gradle","runClient","-x","downloadAssets","-PhideoutMultiplayerRole="+role,"-PhideoutMultiplayerControl="+str(control),"--no-daemon","--max-workers=1"],cwd=clients/role,stdout=out,stderr=subprocess.STDOUT,start_new_session=True)
            processes.append(proc);roles[role]=proc
        deadline=time.monotonic()+900
        marker="HIDEOUT_MULTIPLAYER_SMOKE_PASS private=ok shared=ok stale=ok race=ok reconnect=ok revoked=ok"
        while time.monotonic()<deadline:
            server_text=log.read_text(errors="replace")
            if "HIDEOUT_MULTIPLAYER_SMOKE_FAIL" in server_text or server.poll() is not None:raise RuntimeError("Server QA failed")
            for role,proc in roles.items():
                client_text=(root/(role+".log")).read_text(errors="replace")
                if "HIDEOUT_MULTIPLAYER_CLIENT_FAIL" in client_text or (proc.poll() is not None and (proc.returncode!=0 or "HIDEOUT_MULTIPLAYER_CLIENT_PASS "+role not in client_text)):raise RuntimeError(role+" client failed")
            if marker in server_text and all(proc.poll()==0 for proc in roles.values()):break
            time.sleep(1)
        else:raise TimeoutError("multiplayer checkpoint timeout")
        result["server"]=True
        for role in roles:
            result[role]="HIDEOUT_MULTIPLAYER_CLIENT_PASS "+role in (root/(role+".log")).read_text(errors="replace")
        if not all(result[k] for k in ("owner_assets","guest_assets","server","owner","guest")):raise RuntimeError("missing client markers")
        server.stdin.write("stop\n");server.stdin.flush()
        if server.wait(timeout=90)!=0 or not (root/"world/level.dat").is_file():raise RuntimeError("server did not save cleanly")
        result["clean_exit"]=True;result["result"]="PASS"
    finally:
        import signal
        for proc in reversed(processes):
            if proc.poll() is None:
                try:os.killpg(proc.pid,signal.SIGTERM);proc.wait(timeout=15)
                except subprocess.TimeoutExpired:os.killpg(proc.pid,signal.SIGKILL);proc.wait(timeout=15)
                except ProcessLookupError:pass
        for h in handles:h.close()
        (root/"result.json").write_text(json.dumps(result,indent=2)+"\n")
        for path in sorted(root.glob("*.log")):
            print("\n--- "+path.name+" ---\n"+"\n".join(path.read_text(errors="replace").splitlines()[-75:]))
        print(json.dumps(result,indent=2))
if __name__=="__main__":main()
