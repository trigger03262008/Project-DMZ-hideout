import json
from pathlib import Path
root=Path(__file__).resolve().parents[1]/"src/main/resources/data/dmzhideout/med_recipes"
expected={1:{"bandage","simple_splint","esmarch"},2:{"army_bandage","cat","ai2","aluminum_splint"},3:{"ifak","cms","grizzly"}}
for tier,names in expected.items():
    for name in names:
        data=json.loads((root/(name+".json")).read_text())
        assert data["minimum_station_tier"]==tier
        assert data["id"]=="dmzhideout:"+name
        assert data["output"]=="dmzcore:"+name
        assert data["required_mods"]==["dmzhealth"]
        assert data["count"]==1 and data["ingredients"]
        assert all(x["count"]>0 for x in data["ingredients"])
print("Medical recipe assets: OK")
