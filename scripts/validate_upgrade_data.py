import json
from pathlib import Path
root=Path(__file__).resolve().parents[1]/"src/main/resources/data/dmzhideout/facility_upgrades"
files=list(root.glob("*/*.json"))
assert len(files)==6
for facility in ("med_station","trading_center","salvage_workbench"):
    for tier in (2,3):
        d=json.loads((root/facility/f"{tier}.json").read_text())
        assert d["enabled"] is True and tier<=d["minimum_core_tier"]<=5
        assert [x["required_mods"] for x in d["profiles"]]==[["dmzloot"],[]]
        for profile in d["profiles"]:
            m=profile["materials"]
            assert 1<=len(m)<=4 and len({x["item"] for x in m})==len(m)
            assert all(1<=x["count"]<=4096 for x in m)
            assert all(x["item"].startswith("dmzloot:" if profile["required_mods"] else "minecraft:") for x in m)
print("Facility upgrade definitions: OK")
