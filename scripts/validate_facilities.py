#!/usr/bin/env python3
"""Independent static checks for the v0.4.0 standalone facility slice."""
import json
from pathlib import Path

root=Path(__file__).resolve().parents[1]
def read(path):
    return (root/path).read_text(encoding="utf-8")
def js(path):
    return json.loads(read(path))

names=("stash","med_station","trading_center")
registry=read("src/main/java/dev/dmzhideout/block/HideoutBlocks.java")
for name in names:
    assert '"' + name + '"' in registry, "Missing registry: "+name
    for path in (
        f"src/main/resources/assets/dmzhideout/blockstates/{name}.json",
        f"src/main/resources/assets/dmzhideout/models/block/{name}.json",
        f"src/main/resources/assets/dmzhideout/models/item/{name}.json",
        f"src/main/resources/data/dmzhideout/loot_tables/blocks/{name}.json",
    ):
        assert js(path), path
    loot=js(f"src/main/resources/data/dmzhideout/loot_tables/blocks/{name}.json")
    assert loot["pools"][0]["entries"][0]["name"] == f"dmzhideout:{name}"
    assert js(f"src/main/resources/assets/dmzhideout/blockstates/{name}.json")["variants"][""]["model"] == f"dmzhideout:block/{name}"
    assert js(f"src/main/resources/assets/dmzhideout/models/item/{name}.json")["parent"] == f"dmzhideout:block/{name}"

for locale in ("en_us","ja_jp"):
    lang=js(f"src/main/resources/assets/dmzhideout/lang/{locale}.json")
    for name in names:
        assert lang[f"block.dmzhideout.{name}"]

recipe=js("src/main/resources/data/dmzhideout/med_recipes/bandage.json")
assert recipe["id"]=="dmzhideout:bandage"
assert recipe["required_mods"]==["dmzhealth"]
assert recipe["output"]=="dmzcore:bandage"
assert recipe["count"]==1
assert len(recipe["ingredients"])>=1
assert all(i["count"]>0 and ":" in i["item"] for i in recipe["ingredients"])

assert js("src/main/resources/pack.mcmeta")["pack"]["pack_format"]==15
# Keep the artifact check tied to the declared Gradle version so patch
# releases cannot accidentally fail on a hard-coded previous version.
import re
version_match = re.search(r"(?m)^version\s*=\s*'(\d+\.\d+\.\d+(?:-rc\d+)?)'\s*$", read("build.gradle"))
assert version_match, "Missing semantic version in build.gradle"
version = version_match.group(1)
assert f"project-dmz-hideout-{version}" in read(".github/workflows/hideout-ci.yml")
source=read("src/main/java/dev/dmzhideout/block/StashBlockEntity.java")
assert "MAX_LEVEL = 5" in source and "SLOTS_PER_LEVEL = 270" in source
for token in ("setChanged()","getIntArray(\"Locked\")","toggleShared","upgrade","insert("):
    assert token in source
bridge=read("src/main/java/dev/dmzhideout/api/StashApi.java")
for method in ("findAdjacent","canInsert","insert","extract","snapshot","restore","spendableSnapshot"):
    assert method in bridge

print("Hideout v0.4.0 facility assets, medical recipes and storage bridge: OK")

# Regression: custom grid selection and basket controls precede vanilla
# container-slot handling. Physical Stash items are never removed by click.
screen=read("src/main/java/dev/dmzhideout/client/TradeScreen.java")
assert screen.index("private int rightVisible(")<screen.index("return super.mouseClicked(mx,my,button);")
assert screen.index("private int basketVisible(")<screen.index("return super.mouseClicked(mx,my,button);")
assert "TRADE_BASKET_ADD" in screen and "TRADE_BATCH_SELL" in screen
assert "TRADERS_PER_PAGE=5" in screen
assert "pendingStash" in screen
stash=read("src/main/java/dev/dmzhideout/menu/StashMenu.java")
assert "ScrollMath.maxScroll" in stash
assert "EquipmentSlot.HEAD" in stash and "EquipmentSlot.FEET" in stash
assert "inventory,40" in stash
medical=read("src/main/java/dev/dmzhideout/med/MedRecipes.java")
assert "stashFirst" in medical and "StashApi.restore" in medical
medui=read("src/main/java/dev/dmzhideout/client/MedScreen.java")
assert "CRAFT / 製造" in medui and "HEAL / 治療" in medui
print("Hideout v0.4.0 Med/Stash/Trade UI contracts: OK")

# Hotfix: healing quote must not depend on PDA cash initialization, legacy
# Health state adapters must be tried when the public treatment API is absent,
# and both GUI screens show the synced PDA balance without trusting clients.
compat=read("src/main/java/dev/dmzhideout/compat/MedicalCompat.java")
cash=read("src/main/java/dev/dmzhideout/client/CashDisplay.java")
med=read("src/main/java/dev/dmzhideout/client/MedScreen.java")
trade=read("src/main/java/dev/dmzhideout/client/TradeScreen.java")
assert "legacyQuote(" in compat and "legacyHeal(" in compat
assert "quoteFullTreatment" in compat and "healFully" in compat
assert "CashApi" in compat and "trySpend" in compat and "credit" in compat
assert "ClientCashState" in cash and '"balance"' in cash
assert '"CASH: "+CashDisplay.format()' in med and '"CASH: "+CashDisplay.format()' in trade
assert "healButton.active=menu.quote()>0 && (CashDisplay.balance()<0 || CashDisplay.balance()>=menu.quote())" in med
print("v0.4.0 healing and CASH UI contract: OK")

# Salvage bench is native Hideout block, Loot remains optional.
bench=read("src/main/java/dev/dmzhideout/block/SalvageWorkbenchBlock.java")
assert "ModList.get().isLoaded(\"dmzloot\")" in bench
salvage=read("src/main/java/dev/dmzhideout/compat/SalvageCompat.java")
assert "SalvageCompat.use" in bench
assert "LootApi" in salvage and "useWorkbench" in salvage
assert "FacilityServiceLevels.allowsRepair" in salvage
assert "salvage_workbench" in read("src/main/java/dev/dmzhideout/block/HideoutBlocks.java")
assert js("src/main/resources/assets/dmzhideout/blockstates/salvage_workbench.json")
assert js("src/main/resources/data/dmzhideout/loot_tables/blocks/salvage_workbench.json")
assert js("src/main/resources/data/dmzhideout/recipes/salvage_workbench.json")
print("Hideout salvage workbench optional Loot bridge: OK")

# Hideout's independent creative tab contains all five facility blocks.
blocks=read("src/main/java/dev/dmzhideout/block/HideoutBlocks.java")
assert "Registries.CREATIVE_MODE_TAB" in blocks
assert 'TABS.register("hideout"' in blocks and "TABS.register(bus)" in blocks
for entry in ("HIDEOUT_CORE_ITEM","STASH_ITEM","MED_ITEM","TRADING_ITEM","SALVAGE_WORKBENCH_ITEM"):
    assert "output.accept("+entry+".get())" in blocks
for locale in ("en_us","ja_jp"):
    assert js(f"src/main/resources/assets/dmzhideout/lang/{locale}.json")["itemGroup.dmzhideout"]
print("Hideout v0.4.0 independent Creative Mode tab: OK")

# PR #12 compatibility must coexist with the v0.8.x basket limit.
assert "canBuyback" in trade and "previewItem" in trade and "menu.basketLimit()" in trade


# v1.0.1: native power infrastructure is additive, with vanilla-only recipes.
for name in ("solid_fuel_generator","battery_bank"):
    assert '"'+name+'"' in registry
    for prefix in ("blockstates","models/block","models/item"):
        assert js(f"src/main/resources/assets/dmzhideout/{prefix}/{name}.json")
    loot=js(f"src/main/resources/data/dmzhideout/loot_tables/blocks/{name}.json")
    entry=loot["pools"][0]["entries"][0]
    assert entry=={"type":"minecraft:item","name":"dmzhideout:"+name}
    # No BlockEntityTag/energy/fuel copy on drop.
    assert "functions" not in entry and "functions" not in loot["pools"][0]
    recipe=js(f"src/main/resources/data/dmzhideout/recipes/{name}.json")
    assert recipe["result"]=={"item":"dmzhideout:"+name,"count":1}
    assert all(v["item"].startswith("minecraft:") for v in recipe["key"].values())
    assert "dmzhideout:"+name in js("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json")["values"]
    for locale in ("en_us","ja_jp"):
        assert js(f"src/main/resources/assets/dmzhideout/lang/{locale}.json")["block.dmzhideout."+name]
power=read("src/main/java/dev/dmzhideout/block/PowerBlockEntity.java")
assert "ForgeCapabilities.ENERGY" in power and "serverThread()" in power
assert "hasChunkAt(neighbor)" in power and "setChanged()" in power
assert 'tag.putInt("Energy"' in power and 'tag.putInt("FuelTicks"' in power
assert "refundOutput(sent-accepted" in power and "invalidateCaps()" in power
block=read("src/main/java/dev/dmzhideout/block/PowerBlock.java")
assert "HideoutApi.canModify" in block and "ForgeHooks.getBurnTime" in block and "held.shrink(1)" in block
assert 'output.accept(GENERATOR_ITEM.get())' in registry and 'output.accept(BATTERY_ITEM.get())' in registry
print("Native generator/battery registration, assets, recipes, persistent FE and fuel contracts: OK")

# v1.0.2: medical/salvage FE demand remains optional, persisted and server-side.
sink=read("src/main/java/dev/dmzhideout/block/PoweredFacilityBlockEntity.java")
gate=read("src/main/java/dev/dmzhideout/power/FacilityPower.java")
config=read("src/main/java/dev/dmzhideout/config/HideoutConfig.java")
assert 'tag.putInt("FacilityEnergy"' in sink and 'tag.getInt("FacilityEnergy")' in sink
assert "ForgeCapabilities.ENERGY" in sink and "serverThread()" in sink
assert "hasChunkAt(adjacent)" in sink and "invalidateCaps()" in sink
assert 'define("requireFacilityPower",false)' in config
assert "HideoutApi.canModify" in gate and "FacilityOperation.canOperate" in gate
assert "MedicalResources.reserve" in medical and "resources.refund()" in medical
assert "MedicalResources.reserve" in compat and "healAt" in compat
assert "FacilityWorkResources.reserve" in salvage and "ItemStack.matches" in salvage
for recipe,mod in (("solid_fuel_generator_ie","immersiveengineering"),("battery_bank_create","create")):
    entry=js(f"src/main/resources/data/dmzhideout/recipes/{recipe}.json")
    assert entry["type"]=="forge:conditional"
    r=entry["recipes"][0]
    assert {"type":"forge:mod_loaded","modid":mod} in r["conditions"]
    for ingredient in r["recipe"]["key"].values():
        if not ingredient["item"].startswith("minecraft:"):
            assert {"type":"forge:item_exists","item":ingredient["item"]} in r["conditions"]
print("Facility FE input, optional power gating, transaction and optional recipe contracts: OK")

# v1.0.3: autonomous-free water storage with a finite, water-only Forge fluid port.
assert '"water_tank"' in registry and 'output.accept(WATER_TANK_ITEM.get())' in registry
for prefix in ("blockstates","models/block","models/item"):
    assert js(f"src/main/resources/assets/dmzhideout/{prefix}/water_tank.json")
entry=js("src/main/resources/data/dmzhideout/loot_tables/blocks/water_tank.json")["pools"][0]["entries"][0]
assert entry=={"type":"minecraft:item","name":"dmzhideout:water_tank"}
assert js("src/main/resources/data/dmzhideout/recipes/water_tank.json")["result"]["item"]=="dmzhideout:water_tank"
assert "dmzhideout:water_tank" in js("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json")["values"]
for locale in ("en_us","ja_jp"):
    assert js(f"src/main/resources/assets/dmzhideout/lang/{locale}.json")["block.dmzhideout.water_tank"]
tank=read("src/main/java/dev/dmzhideout/block/WaterTankBlockEntity.java")
tankblock=read("src/main/java/dev/dmzhideout/block/WaterTankBlock.java")
assert "ForgeCapabilities.FLUID_HANDLER" in tank and "Fluids.WATER" in tank
assert 'tag.putInt("StoredWater"' in tank and 'tag.getInt("StoredWater")' in tank
assert "serverThread()" in tank and "action.simulate()" in tank and "invalidateCaps()" in tank
assert "HideoutApi.canModify" in tankblock and "ItemUtils.createFilledResult" in tankblock
print("Water tank registration, finite storage, sided ports and bucket contracts: OK")


# v1.0.4: no raw-water conversion, no hard Survival class dependency.
medical_water=read("src/main/java/dev/dmzhideout/water/MedicalWater.java")
medical_resources=read("src/main/java/dev/dmzhideout/water/MedicalResources.java")
med_entity=read("src/main/java/dev/dmzhideout/block/FacilityBlockEntity.java")
assert 'new ResourceLocation("dmzsurvival","purified_water")' in medical_water
assert 'ModList.get().isLoaded("dmzsurvival")' in medical_water and "Fluids.EMPTY" in medical_water
assert 'define("requireFacilityWater",false)' in config
assert "FacilityWorkResources.reserve" in medical_resources and "energy.refund()" in medical_resources and "water.refund()" in medical_resources
assert "ForgeCapabilities.FLUID_HANDLER" in med_entity and "hasChunkAt(neighbor)" in med_entity
assert 'tag.putInt("MedicalVanillaWater"' in med_entity and 'tag.putInt("MedicalPurifiedWater"' in med_entity
assert 'tag.getInt("MedicalVanillaWater"' in med_entity and 'tag.getInt("MedicalPurifiedWater"' in med_entity
assert "REQUIRE_FACILITY_WATER" in compat
print("Medical water optional gating, registry-only Survival compatibility and NBT isolation: OK")

# v1.0.5: independently configurable supply and wear, persistent on each station.
service=read("src/main/java/dev/dmzhideout/maintenance/FacilityService.java")
work=read("src/main/java/dev/dmzhideout/maintenance/FacilityWorkResources.java")
assert 'define("requireFacilitySupplies",false)' in config and 'define("requireFacilityMaintenance",false)' in config
assert "FacilityPower.reserve" in work and "FacilityService.reserve" in work and "energy.refund()" in work
assert "FacilityService.required()" in compat
assert "HideoutApi.canModify" in service and "FacilityOperation.canOperate" in service and "held.shrink(1)" in service
assert 'tag.putInt("FacilitySupplies"' in sink and 'tag.getInt("FacilitySupplies"' in sink
assert 'tag.putInt("FacilityCondition"' in sink and 'tag.getInt("FacilityCondition"' in sink
for name in ("medical_supply_pack","workshop_supply_pack","facility_maintenance_kit"):
    assert '"'+name+'"' in registry
    assert js(f"src/main/resources/assets/dmzhideout/models/item/{name}.json")
    assert js(f"src/main/resources/data/dmzhideout/recipes/{name}.json")["result"]["item"]=="dmzhideout:"+name
    alt=js(f"src/main/resources/data/dmzhideout/recipes/{name}_loot.json")["recipes"][0]
    assert {"type":"forge:mod_loaded","modid":"dmzloot"} in alt["conditions"]
    for ing in alt["recipe"]["ingredients"]:
        if ing["item"].startswith("dmzloot:"):
            assert {"type":"forge:item_exists","item":ing["item"]} in alt["conditions"]
    for locale in ("en_us","ja_jp"):
        assert js(f"src/main/resources/assets/dmzhideout/lang/{locale}.json")["item.dmzhideout."+name]
print("Facility supplies, maintenance persistence, optional Loot recipes and resource transactions: OK")

# v1.1.0: the qualification workflow must actually run the infrastructure checkpoints.
infra=read("src/main/java/dev/dmzhideout/qa/HideoutInfrastructureSmoke.java")
server_driver=read("tools/server_smoke.py")
workflow=read(".github/workflows/hideout-ci.yml")
assert "HideoutInfrastructureSmoke.seed" in read("src/main/java/dev/dmzhideout/qa/HideoutServerDataSmoke.java")
assert "HIDEOUT_INFRASTRUCTURE_RELOAD_PASS" in infra and "HIDEOUT_INFRASTRUCTURE_RELOAD_PASS" in server_driver
assert "dmzhideout_ci_infrastructure_reload" in server_driver and 'reader.seek(0, 2)' in server_driver
assert "feature/hideout-v1.1.0-infrastructure" in workflow and "survival-water-integration-smoke:" in workflow
assert "HIDEOUT_INTEGRATION_INFRASTRUCTURE_PASS" in read("src/main/java/dev/dmzhideout/client/HideoutIntegrationSmoke.java")
assert "HIDEOUT_INTEGRATION_INFRASTRUCTURE_PASS" in read("tools/verify_integration.py")
pin=js("tools/survival-integration-lock.json")[0]
assert pin["mod_id"]=="dmzsurvival" and pin["version"]=="1.13.8" and pin["run"]>0 and len(pin["sha"])==40
print("Infrastructure qualification: required server restart, Survival pin and live transactions: OK")
