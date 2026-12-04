# Hideout v0.6.0 — Stash upgrade and lock protection

Base v0.5.4 c2d34732450866fe94414c75de9406785b24ca67; stacked on PR #8.

- Retain 270/540/810/1080/1350 storage slots and existing NBT. Configure iron base cost (default 16 x current level, 0 disables). Owner-only; creative bypasses materials but not tier/permission. GUI receives authoritative owner, cost and allowed flags.
- Reject locked/unmapped/out-of-capacity cells on direct slot operations, shift-click deposit, and StashApi insertion; rollback refuses to change locked stacks. Simulation uses Forge per-slot simulate rather than serializing the full handler.
- Server menu operations recheck live ownership, physical block entity identity, distance, spectator state. Track changes made through vanilla slots and updates of capacity/sharing.
- Facility network protocol 3 due to extra Stash container fields. Both endpoints must update. No external API signature or item ID changes.
- Tests are pure policy assertions and existing build smoke tests, not proof of in-game transaction safety.

Runtime: back up save; old stacks and locks survive upgrade. Test 16/32/48/64 iron, insufficient materials, max tier and disabled config, creative and teammate. Lock a partially filled stack and attempt ordinary click/drag, double-click, hotbar swap, shift deposit and extraction, trade/medical/API insert; locked stack should be unchanged. Verify blank filtered cells cannot accept items, full stash shift-click preserves remainder, owner toggles sharing while teammate has GUI open, block replacement and distance close access, two simultaneous players with different filters, restart. Test rig controls and Inventory/Traders/Health interoperability.

Remaining: dynamic sorted-view mapping and same-tick concurrent client clicks need actual multiplayer testing; no multi-cell placement rewrite or new stash upgrade materials yet.
