# Hideout v0.7.1 — data-driven construction
- Server datapack files: data/dmzhideout/construction_blueprints/<facility>.json. Four built-in facility IDs. Override same resource ID and /reload; disabled or invalid definitions deny opt-in construction, with log diagnostics for invalid data.
- Fields: enabled (default true), minimum_core_tier (1..5, default 1), foundation (1..64 exact registered block IDs at unique integer offsets; x/z -8..8, y -8..-1, requires 0,-1,0). No rotation or block state predicates yet.
- All default tiers 1, iron block center; cardinal supports: stash stone bricks, med smooth stone, trade bricks, salvage cobblestone. These are provisional placed materials, not extra inventory charges.
- Preview: hammer main hand, desired facility offhand; without facility offhand, report all four in chat. To build, switch hands and place normally. Inspect actual facility block with hammer where normal interaction permits.
- Legacy placement without hammer unchanged; no persistent formation state, no operating restrictions or migration. v0.7.0 hammer recipe correction retained (4 iron, 1 stick).
- Runtime tests: correct/wrong support for each facility, override and reload, malformed/disabled file, core tier, world border, chunk/ownership boundary, normal placement and old saves, item restoration when canceled. Not performed by asset smoke tests.
