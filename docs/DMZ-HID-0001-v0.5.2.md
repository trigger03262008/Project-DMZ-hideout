# DMZ-HID-0001 / M1-02 — v0.5.2

Base: v0.5.1 / 19b6e59f844346a120b05b69eea193c069d63e82 (PR #5, CI passed, runtime not reported). Stacked PR; do not merge before its dependency.

- On actual core block replacement, invalidate pending reservations at that exact dimension and position before unregistering the active claim. A subsequent replacement must acquire its own reservation. Other pending coordinates/dimensions remain intact.
- Empty main hand right-click shows inactive, own active (radius), or foreign active status in JA/EN. Exact coordinate lookup is used rather than zone containment. Existing foreign-interaction guard remains in force, so outsiders may be denied even the inspection. Held items retain PASS behavior.
- No changes to claim costs, team ownership policy, radius, NBT schema or public integration API. No new dependencies.
- Pure queue regression: removed reservation cannot finalize, replacement gets its own entry, other positions/dimensions preserved. Existing tests and Forge build required.

Runtime acceptance (not performed by CI):
1. Confirm v0.5.1 acceptance checks, including cancellation by a late handler.
2. With a test harness, remove a newly placed core before server tick END, then replace it at the same position. Ensure the removed reservation cannot register the replacement and unrelated reservations survive. Verify normal placement and relocation still work.
3. Empty-hand right-click an active owned core, then a deactivated physical core inside/outside its current zone. Only the exact registered core is active. Test EN/JA and nonempty hand.
4. Outsider protection still blocks access by default. With foreign interaction protection disabled, inspection is read-only and displays no private owner key.
5. Save/restart, break an active core, and verify existing Stash/Med/Trade integration.

Limitations: actual Forge onRemove and snapshot rollback ordering needs runtime validation. The v0.5.1 one-tick activation delay and unresolved team transfer/recipe/expansion policy remain. No claim recovery for command-created inert cores.
