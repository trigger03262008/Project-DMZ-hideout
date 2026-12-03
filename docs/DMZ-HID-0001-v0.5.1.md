# DMZ-HID-0001 / M1-02 — Hideout v0.5.1

Base: v0.5.0 / 9f728193076c2c85da93c583f2dc8a67231f9778 (main). Issue #4.

## Changes
- Queue accepted core placement at LOWEST priority instead of writing SavedData during the cancellable event.
- Reserve pending claims against other owners in the same tick; canceled events immediately cease to reserve space.
- At server tick END, discard canceled events and check the loaded block is still a Hideout Core before committing. Preserve the old active claim until a new placement is accepted. Revalidate committed claims and never mutate item stacks or remove a placed core during finalization.
- Preserve placement owner at event time, registry IDs, NBT, global radius, APIs and same-owner relocation. No new mandatory dependencies, recipes or team policy changes.
- Localized message if a claim cannot be finalized because live claims changed. The physical core stays inert and can be recovered normally.

## Tests
- Pure queue assertions for same-tick conflicts, exact boundary, dimensions, same-owner relocation, late cancellation, FIFO and drain.
- Forge compilation and original regression workflow.
- Runtime pending: install matching client/server JAR on a backed-up world, test accepted placement (claim active by tick end), foreign overlap at 24 blocks / valid at 25, late LOWEST cancellation by a companion test mod (no item loss, original home remains), multiple players placing during one tick, break/replace before tick end, relocation, restart, team changes, unchanged Stash/Med/Trade APIs.
- This is not a real Forge event-dispatch test. CI passing does not prove snapshot rollback behavior in the game.

## Limitations
Protection activation is deferred until server tick END. If the core is missing or its chunk unloaded before finalization the claim is not created. Same-tick reservations are deliberately conservative for same-owner moves. Team ownership, radius config changes, recipe/cost and expansion tiers remain unresolved and require a policy decision. No automatic migration of old claims. 
