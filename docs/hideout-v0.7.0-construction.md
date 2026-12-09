# Hideout v0.7.0 — construction foundation
Baseline: feature/hideout-v0.6.2-stash-bulk (0d8b6d8e911efefd6a70b942e07d62bc3c76d535).

- Craft construction hammer with 3 iron ingots + 2 sticks. Temporary vanilla iron axe model; no durability cost.
- Build a horizontal cross: iron block center; four cardinal stone bricks. Facility cell is one block above center.
- Right-click the top of the center with hammer to preview. To place in construction mode, put hammer in offhand, facility in main hand, place on center as usual. Server checks the whole footprint, owned active safe zone and loaded chunks. Supports Stash, Med Station, Trading Center, Salvage Workbench.
- Uses normal Forge placement transaction and cancellation; no extra resource deduction, no automated block placement or replacement, no chunk forcing.
- Old facilities and ordinary placement without offhand hammer remain unchanged. Foundation validation does not persist or gate facility operation; no teardown mechanics, new facility tiers, data-driven blueprints or new save fields yet. Layout/materials provisional.
- Runtime acceptance (not CI): preview correct/missing foundation; place each supported facility with hammer offhand; verify denied outside/foreign zone, across claim boundary, missing support, blocked placement and unchanged item count on rejection; confirm normal placement without hammer and old saves; verify multiplayer and modded cancellation.
