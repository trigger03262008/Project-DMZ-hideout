# DMZ-HID-0001 / M1-02 — Hideout v0.5.0

Baseline: v0.4.1 / 1ea5eb61bcbdaf325021fff74c77a9cc69fc2cb8. Issue #4.

## Changes
- Preflight normal core placement on the server before block mutation and item use.
- Forge placement event rechecks foreign overlap and rejects with normal event cancellation.
- Core registration moved out of setPlacedBy into LOWEST-priority placement handler; canceled events at earlier priorities do not change the active claim.
- Preserve registry IDs, SavedData name, Zones NBT, public API, global config, same-owner relocation and one active core per owner across dimensions.
- Add EN/JA messages and pure geometry/ownership-policy assertions.

## Known limitations / decisions
- No new core recipe until cost is approved. Existing acquisition paths remain unchanged; command-free acquisition is still outstanding.
- Team membership is a live scoreboard lookup. Solo/team claims are not automatically transferred or merged; deleting/recreating a team name can regrant access. Migration policy requires approval.
- Another mod canceling placement after the LOWEST handler is an unresolved compatibility edge; integration testing is required. Arbitrary mod block mutations, fluid/bucket and automation coverage require runtime tests.
- Existing radius config and particle visuals are unchanged. Changing global radius on a populated world can cause overlapping existing claims.
- Proposal (not implemented): per-core expansion tier stored with zone, default legacy radius, recheck all foreign zones before expansion; reject without consuming materials; use a datapack recipe with vanilla fallback materials. Agree costs and team transfer policy first.

## Acceptance checklist (runtime, not performed by CI)
Use backup of v0.4.1 world, default horizontal/vertical radius 12, two players A/B with separate teams. Check inventory before and after.
1. A places core in survival: one consumed, active zone shown in /hideout status.
2. B tries core 24 blocks away (outside A's protected interior but overlap), then inside A's zone: no placement, no item loss or dropped duplicate. Repeat with offhand and creative. At 25 blocks on same axis, placement succeeds.
3. B with an existing core attempts rejected relocation: original home remains active; no item consumed.
4. Same team relocates successfully: old physical core remains inert, old protection removed. Recover old core with correct pickaxe; new zone stays active. Break new core as owner: zone removed, one drop.
5. Outsider cannot break/modify protected terrain or core. Test explosion, piston across boundary, fluid interactions, damage in/out, and friendly/foreign particles; record any gaps.
6. Restart dedicated server; check active claims and old saves without migration. Test death/relogin, dimension change, join/leave scoreboard team (no automatic transfer).
7. With another mod canceling core placement at normal priority, check original active claim remains; test same-priority cancellation separately. Test normal and modded server.
8. Verify existing Stash, Med, Trade, Salvage and API integration after update.

CI: existing pure tests + Forge build; actual success and artifact availability must be verified for this commit. Do not treat tests above as passed without running them.
