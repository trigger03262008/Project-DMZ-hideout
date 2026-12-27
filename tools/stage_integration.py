#!/usr/bin/env python3
"""Download only successful, commit-pinned CI artifacts; stage reobfuscated jars and a local Maven repo."""
import argparse,hashlib,json,subprocess,zipfile,shutil,re
from pathlib import Path
def gh(*args):
    return subprocess.check_output(["gh",*args],text=True)
parser=argparse.ArgumentParser()
parser.add_argument("--lock",type=Path,default=Path("tools/integration-lock.json"))
args=parser.parse_args()
root=Path("integration-deps")
repo=Path("smoke-deps")
assert not root.exists() and not repo.exists()
root.mkdir()
result=[]
for spec in json.loads(args.lock.read_text()):
    run=json.loads(gh("api",f"repos/{spec['repo']}/actions/runs/{spec['run']}"))
    if run["head_sha"]!=spec["sha"] or run["conclusion"]!="success":raise RuntimeError("Pin mismatch "+spec["key"])
    target=Path("integration-download")/spec["key"]
    subprocess.run(["gh","run","download",str(spec["run"]),"--repo",spec["repo"],"--name",spec["artifact"],"--dir",str(target)],check=True)
    jars=[p for p in target.rglob("*.jar") if not p.name.endswith(("-sources.jar","-dev.jar","-javadoc.jar"))]
    if len(jars)!=1:raise RuntimeError(f"Expected exactly one runtime jar for {spec['key']}: {jars}")
    jar=jars[0]
    with zipfile.ZipFile(jar) as z:
        import tomllib
        meta=tomllib.loads(z.read("META-INF/mods.toml").decode())
        if not any(m["modId"]==spec["mod_id"] and m["version"]==spec["version"] for m in meta["mods"]):raise RuntimeError("Wrong mod identity/version "+spec["key"])
    artifact="project-dmz-"+spec["key"]
    name=artifact+"-"+spec["version"]+".jar"
    shutil.copy2(jar,root/name)
    coord=repo/Path(spec["group"].replace(".","/"))/artifact/spec["version"]
    coord.mkdir(parents=True)
    shutil.copy2(jar,coord/name)
    (coord/(name[:-4]+".pom")).write_text(f"<project><modelVersion>4.0.0</modelVersion><groupId>{spec['group']}</groupId><artifactId>{artifact}</artifactId><version>{spec['version']}</version></project>")
    result.append({**spec,"source_file":jar.name,"sha256":hashlib.sha256(jar.read_bytes()).hexdigest()})
    Path("integration-lock-result.json").write_text(json.dumps(result,indent=2)+"\n")
print("Pinned artifacts verified",len(result))
