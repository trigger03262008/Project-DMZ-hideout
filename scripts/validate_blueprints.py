import json
from pathlib import Path
root = Path(__file__).resolve().parents[1] / "src/main/resources/data/dmzhideout/construction_blueprints"
expected = {"stash":"stone_bricks", "med_station":"smooth_stone", "trading_center":"bricks", "salvage_workbench":"cobblestone"}
assert {p.stem for p in root.glob("*.json")} == set(expected)
for name, material in expected.items():
    data = json.loads((root / (name + ".json")).read_text())
    assert data["enabled"] is True and data["minimum_core_tier"] == 1
    cells = {(c["x"],c["y"],c["z"]):c["block"] for c in data["foundation"]}
    assert len(cells) == len(data["foundation"]) == 5
    assert cells[(0,-1,0)] == "minecraft:iron_block"
    for x,z in [(1,0),(-1,0),(0,1),(0,-1)]:
        assert cells[(x,-1,z)] == "minecraft:"+material
print("Construction blueprint assets: OK")
